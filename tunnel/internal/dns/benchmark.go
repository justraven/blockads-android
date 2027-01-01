package dns

import (
	"context"
	"crypto/tls"
	"errors"
	"net"
	"net/http"
	"net/url"
	"slices"
	"strings"
	"syscall"
	"time"

	"github.com/apernet/quic-go"
	"github.com/apernet/quic-go/http3"
	miekgdns "github.com/miekg/dns"
)

const (
	benchmarkFailed  = -1
	benchmarkTimeout = -2
	benchmarkRefused = -3
)

// Benchmark measures three lookups on an isolated resolver. Require all three
// answers so a single lucky reply from an unreliable server cannot win.
func Benchmark(protocol, primary, endpoint, relay string, timeout time.Duration) int64 {
	p := ParseProtocol(protocol)
	switch p {
	case ProtocolPlain:
		if protocol != "PLAIN" || primary == "" || primary == "0.0.0.0" {
			return benchmarkFailed
		}
	case ProtocolDoT:
		if primary == "" {
			return benchmarkFailed
		}
	case ProtocolDoH, ProtocolDoH3, ProtocolODoH:
		if p == ProtocolDoH3 && strings.HasPrefix(strings.ToLower(endpoint), "h3://") {
			endpoint = "https://" + endpoint[5:]
		}
		if !secureURL(endpoint) || (p == ProtocolODoH && !secureURL(relay)) {
			return benchmarkFailed
		}
	case ProtocolDoQ:
		if endpoint == "" {
			return benchmarkFailed
		}
	}

	ctx, cancel := context.WithTimeout(context.Background(), timeout)
	defer cancel()
	// Some tunnel transports have separate connect and read timeouts. Bound
	// the whole run, leaving any in-flight exchange to clean up its own socket.
	result := make(chan int64, 1)
	go func() { result <- measure(ctx, p, primary, endpoint, relay) }()
	select {
	case <-ctx.Done():
		return benchmarkTimeout
	case ms := <-result:
		return ms
	}
}

func measure(ctx context.Context, p DNSProtocol, primary, endpoint, relay string) int64 {
	r := NewResolver(nil)
	defer r.Shutdown()
	r.Configure(p, primary, "none", endpoint)
	r.SetODoHRelay(relay)
	noRedirect := func(*http.Request, []*http.Request) error { return http.ErrUseLastResponse }
	r.httpClient.CheckRedirect = noRedirect
	r.h3Client.CheckRedirect = noRedirect
	if p == ProtocolDoH3 {
		// DialAddr owns and closes the UDP socket when this short-lived session ends.
		r.h3Client.Transport.(*http3.Transport).Dial = func(ctx context.Context, addr string, tc *tls.Config, qc *quic.Config) (*quic.Conn, error) {
			host, port, err := net.SplitHostPort(addr)
			if err != nil {
				return nil, err
			}
			return benchmarkDial(ctx, resolveBootstrapIPs(host, r), host, func(ctx context.Context, ip string) (*quic.Conn, error) {
				return quic.DialAddr(ctx, net.JoinHostPort(ip, port), tc, qc)
			})
		}
	}
	var dotIP string
	var samples [3]time.Duration
	for i := range samples {
		if ctx.Err() != nil {
			return benchmarkTimeout
		}
		q := new(miekgdns.Msg).SetQuestion("example.com.", miekgdns.TypeA)
		raw, err := q.Pack()
		if err != nil {
			return benchmarkFailed
		}
		var answer []byte
		start := time.Now()
		switch p {
		case ProtocolDoH3:
			answer, err = r.exchangeDoH3(ctx, raw, endpoint, false)
		case ProtocolDoT:
			host, port, splitErr := net.SplitHostPort(primary)
			if splitErr != nil {
				host, port = primary, "853"
			}
			ips := resolveBootstrapIPs(host, r)
			if dotIP != "" {
				// Keep subsequent samples on the route that connected.
				ips = []string{dotIP}
			}
			conn, dialErr := benchmarkDial(ctx, ips, host, func(ctx context.Context, ip string) (net.Conn, error) {
				return new(net.Dialer).DialContext(ctx, "tcp", net.JoinHostPort(ip, port))
			})
			err = dialErr
			if err == nil {
				dotIP, _, _ = net.SplitHostPort(conn.RemoteAddr().String())
				answer, err = exchangeDoT(conn, host, raw)
			}
		default:
			answer, err = r.Resolve(raw)
		}
		samples[i] = time.Since(start)
		if ctx.Err() != nil || isTimeoutErr(err) {
			return benchmarkTimeout
		}
		if errors.Is(err, syscall.ECONNREFUSED) {
			return benchmarkRefused
		}
		if err != nil || !validBenchmarkAnswer(q, answer) {
			return benchmarkFailed
		}
	}
	slices.Sort(samples[:])
	return max(1, samples[1].Milliseconds())
}

// Retry only addresses for the same hostname. Keep the first error so an
// unavailable IPv6 route doesn't mask the original IPv4 refusal or timeout.
func benchmarkDial[T any](ctx context.Context, ips []string, host string, dial func(context.Context, string) (T, error)) (T, error) {
	if len(ips) == 0 || net.ParseIP(host) != nil {
		return dial(ctx, host)
	}
	if len(ips) == 1 {
		return dial(ctx, ips[0])
	}
	var firstErr error
	for i, ip := range ips {
		attempt, cancel := context.WithTimeout(ctx, time.Second)
		conn, err := dial(attempt, ip)
		cancel()
		if err == nil || ctx.Err() != nil {
			return conn, err
		}
		if i == 0 {
			firstErr = err
		}
	}
	var zero T
	return zero, firstErr
}

func secureURL(s string) bool {
	u, err := url.Parse(s)
	return err == nil && u.Scheme == "https" && u.Hostname() != ""
}

func validBenchmarkAnswer(q *miekgdns.Msg, raw []byte) bool {
	var m miekgdns.Msg
	if m.Unpack(raw) != nil || !m.Response || m.Id != q.Id || m.Truncated ||
		m.Rcode != miekgdns.RcodeSuccess || len(m.Question) != 1 || m.Question[0] != q.Question[0] {
		return false
	}
	name := q.Question[0].Name
	for _, rr := range m.Answer {
		if rr.Header().Class != miekgdns.ClassINET || !strings.EqualFold(rr.Header().Name, name) {
			continue
		}
		switch record := rr.(type) {
		case *miekgdns.CNAME:
			name = record.Target
		case *miekgdns.A:
			return record.A.To4() != nil && !record.A.IsUnspecified() && !record.A.IsLoopback()
		}
	}
	return false
}

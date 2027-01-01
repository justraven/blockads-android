package app.pwhs.blockads.ui.dnsprovider.speed

import android.content.Context
import app.pwhs.blockads.data.datastore.AppPreferences
import app.pwhs.blockads.data.entities.DnsProviders
import app.pwhs.blockads.service.vpn.UpstreamDnsResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tunnel.Tunnel

internal class DnsSpeedProbe(private val context: Context, prefs: AppPreferences) {
    private val resolver = UpstreamDnsResolver(context, prefs)

    suspend fun measure(target: DnsSpeedTarget): Long = withContext(Dispatchers.IO) {
        val primary = if (target.id == DnsProviders.SYSTEM.id) {
            val servers = resolver.getSystemDnsServers(context)
            // Never attribute the service's emergency public fallback to System Default.
            if (servers.isEmpty()) return@withContext -1L
            resolver.resolveSystemDnsPair(servers, "").first
        } else {
            target.primary
        }
        method?.invoke(null, target.protocol.name, primary, target.endpoint, target.relay) as? Long ?: -1L
    }

    companion object {
        // The published tunnel is pinned independently of the source build (see docs/TUNNEL.md).
        private val method = try {
            val text = String::class.java
            Tunnel::class.java.getMethod("testDNSLatency", text, text, text, text)
        } catch (_: NoSuchMethodException) {
            null
        }
        val available get() = method != null
    }
}

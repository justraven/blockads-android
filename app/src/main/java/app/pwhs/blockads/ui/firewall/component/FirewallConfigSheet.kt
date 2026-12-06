package app.pwhs.blockads.ui.firewall.component

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pwhs.blockads.R
import app.pwhs.blockads.data.entities.FirewallRule
import app.pwhs.blockads.ui.common.AppInfoData
import app.pwhs.blockads.ui.component.LiquidGlassSwitch
import app.pwhs.blockads.ui.firewall.initialFirewallNetworkFlags
import app.pwhs.blockads.ui.theme.TextSecondary
import com.google.accompanist.drawablepainter.rememberDrawablePainter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirewallConfigSheet(
    app: AppInfoData,
    existingRule: FirewallRule?,
    onSave: (FirewallRule) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = modifier
    ) {
        FirewallConfigContent(
            app = app,
            existingRule = existingRule,
            onSave = onSave,
            onDelete = onDelete,
            modifier = Modifier.navigationBarsPadding()
        )
    }
}

@Composable
fun FirewallConfigContent(
    app: AppInfoData,
    existingRule: FirewallRule?,
    onSave: (FirewallRule) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val draft = remember(app.packageName) { FirewallRuleDraft(app.packageName) }
    val rule = draft.current(existingRule)
    SideEffect { draft.acknowledge(existingRule) }

    fun persist(change: (FirewallRule) -> FirewallRule) {
        onSave(draft.edit(existingRule, change))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        // App Header + App Info action
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = rememberDrawablePainter(drawable = app.icon),
                contentDescription = app.label,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalIconButton(
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", app.packageName, null)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = stringResource(R.string.firewall_app_info),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Network Block Controls
        Text(
            text = stringResource(R.string.firewall_configure),
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(8.dp))

        ConfigToggleRow(
            icon = Icons.Default.Wifi,
            title = stringResource(R.string.firewall_block_wifi),
            checked = rule.blockWifi,
            onCheckedChange = { checked -> persist { it.copy(blockWifi = checked) } }
        )

        Spacer(modifier = Modifier.height(8.dp))

        ConfigToggleRow(
            icon = Icons.Default.SignalCellularAlt,
            title = stringResource(R.string.firewall_block_mobile),
            checked = rule.blockMobileData,
            onCheckedChange = { checked -> persist { it.copy(blockMobileData = checked) } }
        )

        Spacer(modifier = Modifier.height(16.dp))

        FirewallScheduleEditor(
            rule = rule,
            onEnabledChange = { enabled -> persist { it.copy(scheduleEnabled = enabled) } },
            onDayChange = { mask, checked ->
                persist {
                    val days = if (checked) it.scheduleDays or mask else it.scheduleDays and mask.inv()
                    it.copy(scheduleDays = days)
                }
            },
            onTimeChange = { day, isStart, hour, minute ->
                persist { it.withTime(day, isStart, hour, minute) }
            }
        )

        if (existingRule != null) {
            Spacer(modifier = Modifier.height(24.dp))

            OutlinedButton(
                onClick = {
                    draft.reset()
                    onDelete()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text(
                    text = stringResource(R.string.firewall_reset_rule),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ConfigToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) MaterialTheme.colorScheme.error else TextSecondary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            LiquidGlassSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                checkedTrackColor = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** Keep optimistic edits until Room echoes the whole latest save, not merely an earlier edit. */
internal class FirewallRuleDraft(private val packageName: String) {
    private var pending by mutableStateOf<FirewallRule?>(null)
    private var lastSnapshot: FirewallRule? = null

    fun current(snapshot: FirewallRule?): FirewallRule {
        pending?.let { return it.copy(id = snapshot?.id ?: it.id) }
        val (wifi, mobile) = initialFirewallNetworkFlags(snapshot)
        return (snapshot ?: FirewallRule(packageName = packageName)).copy(blockWifi = wifi, blockMobileData = mobile)
    }

    fun edit(snapshot: FirewallRule?, change: (FirewallRule) -> FirewallRule): FirewallRule =
        change(current(snapshot)).copy(isEnabled = true).also { pending = it }

    fun acknowledge(snapshot: FirewallRule?) {
        if (snapshot == lastSnapshot) return
        lastSnapshot = snapshot
        if (snapshot != null && pending?.copy(id = snapshot.id) == snapshot) reset()
    }

    fun reset() {
        pending = null
    }
}

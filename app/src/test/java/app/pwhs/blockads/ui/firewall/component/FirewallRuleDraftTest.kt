package app.pwhs.blockads.ui.firewall.component

import app.pwhs.blockads.data.entities.FirewallRule
import app.pwhs.blockads.utils.FirewallScheduleTimes
import app.pwhs.blockads.utils.ScheduleTimeRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.Calendar

class FirewallRuleDraftTest {
    @Test
    fun `rapid time edits and wifi toggle survive delayed database snapshots`() {
        val original = FirewallRule(packageName = "app", scheduleEnabled = true)
        val draft = FirewallRuleDraft(original.packageName)
        val monday = draft.edit(original) { it.withTime(Calendar.MONDAY, true, 8, 15) }
        val tuesday = draft.edit(original) { it.withTime(Calendar.TUESDAY, false, 19, 30) }

        // Room has assigned an id, but only the first edit has reached the UI.
        val behind = monday.copy(id = 42)
        draft.acknowledge(behind)
        assertEquals(tuesday.copy(id = 42), draft.current(behind))
        val saved = draft.edit(behind) { it.copy(blockWifi = false) }
        assertFalse(saved.blockWifi)
        assertEquals(42, saved.id)
        assertEquals(ScheduleTimeRange(8, 15, 6, 0), FirewallScheduleTimes.getForDay(saved, Calendar.MONDAY))
        assertEquals(ScheduleTimeRange(22, 0, 19, 30), FirewallScheduleTimes.getForDay(saved, Calendar.TUESDAY))
    }

    @Test
    fun `recomposition with unchanged snapshot does not acknowledge a rapid undo`() {
        val original = FirewallRule(packageName = "app")
        val draft = FirewallRuleDraft(original.packageName)
        draft.acknowledge(original)
        val off = draft.edit(original) { it.copy(blockWifi = false) }
        draft.edit(original) { it.copy(blockWifi = true) }
        draft.acknowledge(original) // Recomposition before either write reaches the UI.
        draft.acknowledge(off)
        assertEquals(original, draft.current(off))
    }

    @Test
    fun `after latest save is observed external changes are visible again`() {
        val draft = FirewallRuleDraft("app")
        val saved = draft.edit(null) { it.copy(blockWifi = true) }.copy(id = 42)
        draft.acknowledge(saved)
        assertEquals(saved.copy(blockMobileData = true), draft.current(saved.copy(blockMobileData = true)))
        assertFalse(draft.current(null).blockWifi)
    }
}

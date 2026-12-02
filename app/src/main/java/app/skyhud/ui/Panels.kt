package app.skyhud.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.skyhud.data.LinkStats
import app.skyhud.data.Telemetry
import app.skyhud.link.UdpDroneLink

/** Side panel shell: title bar with a close button, scrollable grouped content. */
@Composable
fun SidePanel(title: String, onClose: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(modifier.width(300.dp).fillMaxHeight(), radius = 22.dp) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = Hud.title, modifier = Modifier.weight(1f))
                GlassButton(Icons.Rounded.Close, "Close", size = 30.dp, onClick = onClose)
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 14.dp)) { content() }
        }
    }
}

@Composable
private fun Group(content: @Composable () -> Unit) {
    Card(Modifier.padding(horizontal = 10.dp).fillMaxWidth(), radius = 12.dp) { Column { content() } }
}

@Composable
private fun KV(k: String, v: String, last: Boolean = false) {
    ListRow(k) { Text(v, style = Hud.code.copy(color = Hud.Secondary)) }
    if (!last) RowDivider()
}

/** Everything technical, live: link, video, telemetry, raw fields. */
@Composable
fun DiagnosticsPanel(stats: LinkStats, tel: Telemetry, d: Derived, s: Settings, source: Source, onClose: () -> Unit, modifier: Modifier = Modifier) {
    SidePanel("Diagnostics", onClose, modifier) {
        SectionHeader("Link")
        Group {
            KV("State", stats.state.name.lowercase().replaceFirstChar { it.uppercase() })
            KV("Source", if (source == Source.DRONE) "UDP · ${UdpDroneLink.DRONE_IP}" else "Demo")
            KV("Video port", if (source == Source.DRONE) "${UdpDroneLink.VIDEO_PORT} ← drone" else "—")
            KV("Control port", if (source == Source.DRONE) "${UdpDroneLink.CMD_PORT} / ${UdpDroneLink.FC_PORT}" else "—", last = true)
        }
        SectionHeader("Video")
        Group {
            KV("Codec", stats.codec.ifEmpty { "—" })
            KV("Resolution", if (stats.width > 0) "${stats.width} × ${stats.height}" else "—")
            KV("Frame rate", "%.1f fps".format(stats.fps))
            KV("Bitrate", "%.2f Mb/s".format(stats.kbps / 1000f))
            KV("Avg frame", "%.1f KB".format(stats.avgFrameKb))
            KV("Keyframe every", if (stats.gop > 0) "${stats.gop} frames" else "—")
            KV("Jitter", "%.1f ms".format(stats.jitterMs))
            KV("Loss", "%.1f %%".format(stats.loss * 100))
            KV("Frames", "${stats.framesTotal}  (${stats.framesDropped} lost)")
            KV("Packets", "${stats.packets}")
            KV("Key requests", "${stats.keyRequests}", last = true)
        }
        Spacer(Modifier.height(8.dp))
        Card(Modifier.padding(horizontal = 10.dp).fillMaxWidth().height(70.dp), radius = 12.dp) {
            Column(Modifier.padding(10.dp)) {
                Text("BITRATE · 60 S", style = Hud.caption)
                Sparkline(d.kbpsHistory, Hud.Blue, Modifier.fillMaxWidth().height(38.dp).padding(top = 4.dp), minRange = 500f)
            }
        }
        SectionHeader("Telemetry")
        Group {
            KV("Rate", "%.0f Hz".format(stats.telemetryHz))
            KV("Altitude", d.altitudeM?.let { "%.2f m".format(it) } ?: "—")
            KV("Raw unit", s.altUnit.label)
            KV("Climb", "%+.2f m/s".format(d.climbMps))
            KV("Drone battery", tel.batteryPct?.let { "$it %" } ?: "—")
            KV("Remote battery", tel.remoteBatteryPct?.let { "$it %" } ?: "—")
            KV("Armed", if (tel.armed) "yes" else "no")
            KV("Fly mode", "${tel.flyMode}", last = true)
        }
        if (tel.rawFields.isNotEmpty()) {
            SectionHeader("Raw · cmd 0x3F")
            Group {
                val e = tel.rawFields.entries.toList()
                e.forEachIndexed { i, (k, v) -> KV(k, "$v", last = i == e.lastIndex) }
            }
        }
    }
}

@Composable
fun SettingsPanel(vm: FlightViewModel, s: Settings, onTour: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    SidePanel("Settings", onClose, modifier) {
        SectionHeader("Flight")
        Group {
            ListRow("Altitude limit") {
                Segmented(listOf(10f, 15f, 20f, 30f), s.altLimitM, { "${it.toInt()} m" }) { v -> vm.edit { it.copy(altLimitM = v) } }
            }
            RowDivider()
            ListRow("Units") {
                Segmented(listOf(false, true), s.feet, { if (it) "ft" else "m" }) { v -> vm.edit { it.copy(feet = v) } }
            }
            RowDivider()
            ListRow("Voice alerts") { Toggle(s.voice) { v -> vm.edit { it.copy(voice = v) } } }
        }
        SectionHeader("Altitude sensor")
        Group {
            ListRow("Raw unit") {
                Segmented(AltUnit.entries.toList(), s.altUnit, { it.label }) { v -> vm.edit { it.copy(altUnit = v) } }
            }
            RowDivider()
            ListRow("Set current height as 0") {
                Text("Zero", style = Hud.body.copy(color = Hud.Blue), modifier = Modifier.padding(4.dp).clickableNoRipple { vm.zeroAltitude() })
            }
        }
        Text(
            "Hover at a height you know (e.g. 2 m), then pick the unit that makes the readout match.",
            style = Hud.footnote.copy(color = Hud.Tertiary), modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        SectionHeader("Camera")
        Group {
            ListRow("Cinematic mode") { Toggle(s.cinematic) { v -> vm.edit { it.copy(cinematic = v) } } }
            RowDivider()
            ListRow("Enhance image") { Toggle(s.enhance) { v -> vm.edit { it.copy(enhance = v) } } }
            RowDivider()
            ListRow("Grid") { Toggle(s.grid) { v -> vm.edit { it.copy(grid = v) } } }
        }
        Text(
            "Cinematic mode: 2.39:1 widescreen with a film grade. Every recording also gets a graded widescreen copy.",
            style = Hud.footnote.copy(color = Hud.Tertiary), modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        SectionHeader("About")
        Group {
            ListRow("Welcome tour") {
                Text("Replay", style = Hud.body.copy(color = Hud.Blue), modifier = Modifier.padding(4.dp).clickableNoRipple(onTour))
            }
            RowDivider()
            ListRow("Mach") { Text("v0.5 · TEAM HR", style = Hud.footnote) }
        }
    }
}

@Composable
fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier {
    val src = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    return this.clickable(interactionSource = src, indication = null, onClick = onClick)
}

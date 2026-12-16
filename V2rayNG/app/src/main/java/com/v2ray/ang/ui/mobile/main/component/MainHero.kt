package com.v2ray.ang.ui.mobile.main.component

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Process
import android.telephony.TelephonyManager
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.compose.SdlPalettes
import com.v2ray.ang.ui.mobile.compose.ThemeManager
import com.v2ray.ang.ui.mobile.main.MainAction
import androidx.compose.runtime.collectAsState

private fun dayKey(offsetDays: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -offsetDays)
    return "sdl_usage_" + SimpleDateFormat("yyyyMMdd", Locale.US).format(cal.time)
}

private fun addUsage(bytes: Long) {
    if (bytes <= 0L) return
    val key = dayKey(0)
    MmkvManager.encodeSettings(key, MmkvManager.decodeSettingsLong(key, 0L) + bytes)
}

private fun usageDays(days: Int): Long {
    var total = 0L
    for (i in 0 until days) total += MmkvManager.decodeSettingsLong(dayKey(i), 0L)
    return total
}

private fun usageMonth(): Long {
    val day = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
    return usageDays(day)
}

/** Session start and byte counters, kept while the app process lives. */
private object HeroSession {
    var startMs: Long
        get() = MmkvManager.decodeSettingsLong("sdl_session_start", 0L)
        set(v) { MmkvManager.encodeSettings("sdl_session_start", v) }
    var baseTx: Long
        get() = MmkvManager.decodeSettingsLong("sdl_session_tx", 0L)
        set(v) { MmkvManager.encodeSettings("sdl_session_tx", v) }
    var baseRx: Long
        get() = MmkvManager.decodeSettingsLong("sdl_session_rx", 0L)
        set(v) { MmkvManager.encodeSettings("sdl_session_rx", v) }
}

private fun formatBytes(bytes: Long): String {
    val kb = bytes / 1024.0
    return when {
        kb >= 1024.0 * 1024.0 -> fmt(kb / (1024.0 * 1024.0)) + " Go"
        kb >= 1024.0 -> fmt(kb / 1024.0) + " Mo"
        else -> fmt(kb) + " Ko"
    }
}

private fun formatRate(bytesPerSec: Long): String = fmt(bytesPerSec / 1024.0) + " Ko/s"

private fun fmt(v: Double): String = String.format(Locale.US, "%.1f", v).replace('.', ',')

private fun formatDuration(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

private fun networkType(context: Context): String = try {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    var result = "Aucun"
    for (n in cm.allNetworks) {
        val caps = cm.getNetworkCapabilities(n) ?: continue
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            result = "Wi-Fi"
            break
        }
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
            result = "Données mobiles"
            break
        }
    }
    result
} catch (e: Exception) {
    "Inconnu"
}

private fun operatorName(context: Context): String = try {
    val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    tm.networkOperatorName.let { n -> if (n.isBlank()) "Inconnu" else if (n.contains("telecel", ignoreCase = true)) "ORANGE" else n }
} catch (e: Exception) {
    "Inconnu"
}

private fun countryCode(context: Context): String = try {
    val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    tm.networkCountryIso.uppercase().ifBlank { "--" }
} catch (e: Exception) {
    "--"
}

/**
 * Big round connect button with status, duration, sent / received data and network info.
 */
@Composable
fun MainHero(
    isRunning: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onAction: (MainAction) -> Unit = {},
    selectedGuid: String? = null,
    onSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var upRate by remember { mutableLongStateOf(0L) }
    var downRate by remember { mutableLongStateOf(0L) }
    var sentTotal by remember { mutableLongStateOf(0L) }
    var recvTotal by remember { mutableLongStateOf(0L) }
    var netType by remember { mutableStateOf("") }
    var showManual by remember { mutableStateOf(false) }
    var usageToday by remember { mutableLongStateOf(usageDays(1)) }
    var usageWeek by remember { mutableLongStateOf(usageDays(7)) }
    var usageMonthTotal by remember { mutableLongStateOf(usageMonth()) }
    val hist = remember { androidx.compose.runtime.mutableStateListOf<Long>() }
    val paletteIndex by ThemeManager.palette.collectAsState()

    LaunchedEffect(isRunning) {
        netType = networkType(context)
        if (!isRunning) {
            // Right after the screen is re-opened the state can read "stopped" for a moment:
            // wait before clearing, the effect is cancelled if the state turns "running".
            delay(2500)
            HeroSession.startMs = 0L
            upRate = 0L
            downRate = 0L
            sentTotal = 0L
            recvTotal = 0L
            now = System.currentTimeMillis()
            return@LaunchedEffect
        }
        val uid = Process.myUid()
        var lastTx = TrafficStats.getUidTxBytes(uid).coerceAtLeast(0L)
        var lastRx = TrafficStats.getUidRxBytes(uid).coerceAtLeast(0L)
        if (HeroSession.startMs == 0L) {
            HeroSession.startMs = System.currentTimeMillis()
            HeroSession.baseTx = lastTx
            HeroSession.baseRx = lastRx
        }
        while (true) {
            delay(1000)
            val tx = TrafficStats.getUidTxBytes(uid).coerceAtLeast(0L)
            val rx = TrafficStats.getUidRxBytes(uid).coerceAtLeast(0L)
            upRate = (tx - lastTx).coerceAtLeast(0L)
            downRate = (rx - lastRx).coerceAtLeast(0L)
            hist.add(downRate)
            if (hist.size > 30) hist.removeAt(0)
            addUsage(upRate + downRate)
            usageToday = usageDays(1)
            usageWeek = usageDays(7)
            usageMonthTotal = usageMonth()
            lastTx = tx
            lastRx = rx
            sentTotal = (tx - HeroSession.baseTx).coerceAtLeast(0L)
            recvTotal = (rx - HeroSession.baseRx).coerceAtLeast(0L)
            now = System.currentTimeMillis()
        }
    }

    val scheme = MaterialTheme.colorScheme
    val accent = if (isRunning) scheme.tertiary else scheme.error
    val sessionStart = HeroSession.startMs
    val duration = if (isRunning && sessionStart > 0L) now - sessionStart else 0L

    val pulse = rememberInfiniteTransition(label = "pulse")
    val ringScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (isRunning) 1.08f else 1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "ring"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showManual) {
            ManualAddDialog(onAction = onAction, onDismiss = { showManual = false })
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary))),
                contentAlignment = Alignment.Center
            ) { Text("SDL", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) }
            Spacer(Modifier.width(10.dp))
            Text(
                "SDL TUNEL",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable(onClick = onSettings),
                contentAlignment = Alignment.Center
            ) { Text("⚙", color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp) }
        }
        Box(
            modifier = Modifier.size(176.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(176.dp)
                    .scale(ringScale)
                    .border(3.dp, accent.copy(alpha = 0.55f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(142.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            if (isRunning) listOf(scheme.tertiary, scheme.primary)
                            else listOf(scheme.primary, scheme.primaryContainer)
                        )
                    )
                    .border(4.dp, accent, CircleShape)
                    .clickable(onClick = onToggle),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    androidx.compose.foundation.Canvas(Modifier.size(46.dp)) {
                        val s = size.minDimension
                        val stroke = s * 0.11f
                        drawArc(
                            color = Color.White,
                            startAngle = -55f,
                            sweepAngle = 290f,
                            useCenter = false,
                            topLeft = Offset(stroke / 2, stroke / 2),
                            size = Size(s - stroke, s - stroke),
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        drawLine(
                            color = Color.White,
                            start = Offset(s / 2, stroke / 2),
                            end = Offset(s / 2, s * 0.45f),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isRunning) "DÉCONNECTER" else "CONNECTER",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = if (isRunning) "Connected ✅ 🎉 Serg.🥳" else "● Déconnecté",
            color = accent,
            fontSize = if (isRunning) 34.sp else 22.sp,
            lineHeight = if (isRunning) 40.sp else 28.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HeroStat("Durée", formatDuration(duration), if (isRunning) "en ligne" else "—", Modifier.weight(1f))
            HeroStat("↑ Envoyé", formatBytes(sentTotal), formatRate(upRate), Modifier.weight(1f))
            HeroStat("↓ Reçu", formatBytes(recvTotal), formatRate(downRate), Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        SdlSpark(hist, accent)

        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(scheme.surfaceContainer)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text("Informations réseau", color = scheme.secondary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Spacer(Modifier.height(4.dp))
            HeroInfoRow("Réseau", operatorName(context))
            HeroInfoRow("Type", netType)
            HeroInfoRow("Pays", countryCode(context))
        }

        Spacer(Modifier.height(8.dp))
        ServerStatusCard(selectedGuid)
        Spacer(Modifier.height(8.dp))
        ExpiryCard(selectedGuid)
        Spacer(Modifier.height(8.dp))
        MessageCard()

        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(scheme.surfaceContainer)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text("Consommation", color = scheme.secondary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Spacer(Modifier.height(4.dp))
            HeroInfoRow("Aujourd'hui", formatBytes(usageToday))
            HeroInfoRow("7 derniers jours", formatBytes(usageWeek))
            HeroInfoRow("Ce mois", formatBytes(usageMonthTotal))
        }
        Spacer(Modifier.height(8.dp))
        SdlBars()


        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun HeroButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.primary)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun HeroStat(title: String, value: String, sub: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceContainer)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(title, color = scheme.onSurfaceVariant, fontSize = 11.sp)
        Text(value, color = scheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(sub, color = scheme.tertiary, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun HeroInfoRow(label: String, value: String) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text("$label :", color = scheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(end = 8.dp))
        Text(value, color = scheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}


@Composable
private fun SdlSpark(values: List<Long>, color: Color) {
    val bg = MaterialTheme.colorScheme.surfaceContainer
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
    ) {
        if (values.size < 2) return@Canvas
        val max = (values.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
        val stepX = size.width / (values.size - 1)
        val path = androidx.compose.ui.graphics.Path()
        values.forEachIndexed { i, v ->
            val x = i * stepX
            val y = size.height - 6f - (v / max) * (size.height - 12f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 4f, cap = StrokeCap.Round))
    }
}

@Composable
private fun SdlBars() {
    val scheme = MaterialTheme.colorScheme
    val vals = (6 downTo 0).map { MmkvManager.decodeSettingsLong(dayKey(it), 0L) }
    val max = (vals.maxOrNull() ?: 1L).coerceAtLeast(1L)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceContainer)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text("7 derniers jours", color = scheme.secondary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().height(90.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            vals.forEachIndexed { i, v ->
                val frac = (v.toFloat() / max.toFloat()).coerceIn(0.05f, 1f)
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(frac)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (i == 6) scheme.tertiary else scheme.primary.copy(alpha = 0.55f))
                )
            }
        }
    }
}

package com.v2ray.ang.ui.mobile.main.component

import android.content.ClipboardManager
import android.content.Context
import android.os.SystemClock
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.main.MainAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URLEncoder

private suspend fun tcpLatency(host: String, port: Int): Long = withContext(Dispatchers.IO) {
    try {
        val socket = Socket()
        val start = SystemClock.elapsedRealtime()
        socket.connect(InetSocketAddress(host, port), 3000)
        val elapsed = SystemClock.elapsedRealtime() - start
        socket.close()
        elapsed
    } catch (e: Exception) {
        -1L
    }
}

/** True when the selected server answers on its TCP port (checked twice). */
suspend fun serverReachable(guid: String?): Boolean {
    val p = guid?.let { MmkvManager.decodeServerConfig(it) } ?: return true
    val host = p.server
    val port = p.serverPort?.toIntOrNull()
    if (host.isNullOrBlank() || port == null) return true
    if (tcpLatency(host, port) >= 0L) return true
    return tcpLatency(host, port) >= 0L
}

@Composable
private fun CardBox(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) { content() }
}

/** Selected account: name, protocol, address and the delay measured to the server. */
@Composable
fun ServerStatusCard(selectedGuid: String?, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val profile = remember(selectedGuid) { selectedGuid?.let { MmkvManager.decodeServerConfig(it) } }
    var latency by remember { mutableLongStateOf(-2L) }

    LaunchedEffect(selectedGuid) {
        val host = profile?.server
        val port = profile?.serverPort?.toIntOrNull()
        if (host.isNullOrBlank() || port == null) {
            latency = -2L
            return@LaunchedEffect
        }
        while (true) {
            latency = tcpLatency(host, port)
            delay(10000)
        }
    }

    Column(modifier = modifier) {
        CardBox {
            Text("SERVEUR ACTIF", color = scheme.onSurfaceVariant, fontSize = 11.sp)
            Text(
                profile?.remarks?.ifBlank { "(sans nom)" } ?: "Aucun compte sélectionné",
                color = scheme.onSurface,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            if (profile != null) {
                Text(
                    if (SdlGuard.isHidden(profile)) profile.configType.name else "${profile.configType.name} · ${profile.server}:${profile.serverPort}",
                    color = scheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(4.dp))
                val latencyText = when {
                    latency >= 0 -> "$latency ms"
                    latency == -1L -> "injoignable"
                    else -> "—"
                }
                Text(
                    "Latence : $latencyText",
                    color = if (latency >= 0) scheme.tertiary else scheme.error,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/** A note shown on the home screen; tap it to change the text. */
@Composable
fun MessageCard(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    var message by remember { mutableStateOf(MmkvManager.decodeSettingsString("sdl_msg", "SDL TUNEL") ?: "SDL TUNEL") }
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }

    if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Message") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    message = draft
                    MmkvManager.encodeSettings("sdl_msg", draft)
                    editing = false
                }) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Annuler") } }
        )
    }

    Column(modifier = modifier.clickable { draft = message; editing = true }) {
        CardBox {
            Text("MESSAGE", color = scheme.onSurfaceVariant, fontSize = 11.sp)
            Text(message, color = scheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Text box to paste an account link, with a clipboard button and an import button. */
@Composable
fun PasteImportBox(onAction: (MainAction) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Colle ici le lien (vmess://, vless://, trojan://…)") },
            minLines = 3,
            maxLines = 5
        )
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    try {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        text = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                    } catch (e: Exception) {
                    }
                },
                modifier = Modifier.weight(1f)
            ) { Text("Coller", fontSize = 12.sp) }
            Button(
                onClick = {
                    if (text.isNotBlank()) {
                        onAction(MainAction.ImportBatchConfig(text.trim()))
                        text = ""
                    }
                },
                modifier = Modifier.weight(1f)
            ) { Text("Importer", fontSize = 12.sp) }
        }
    }
}

private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

private fun buildLink(
    proto: String, name: String, host: String, port: String, id: String,
    net: String, tls: Boolean, sni: String, hostHeader: String, path: String,
): String {
    if (proto == "vmess") {
        val json = JSONObject()
        json.put("v", "2")
        json.put("ps", name)
        json.put("add", host)
        json.put("port", port)
        json.put("id", id)
        json.put("aid", "0")
        json.put("scy", "auto")
        json.put("net", net)
        json.put("type", "none")
        json.put("host", hostHeader)
        json.put("path", path)
        json.put("tls", if (tls) "tls" else "")
        json.put("sni", sni)
        json.put("alpn", "")
        json.put("fp", "")
        return "vmess://" + Base64.encodeToString(json.toString().toByteArray(), Base64.NO_WRAP)
    }
    val sb = StringBuilder()
    sb.append(proto).append("://").append(enc(id)).append("@").append(host).append(":").append(port)
    sb.append("?type=").append(net)
    if (proto == "vless") sb.append("&encryption=none")
    sb.append("&security=").append(if (tls) "tls" else "none")
    if (hostHeader.isNotBlank()) sb.append("&host=").append(enc(hostHeader))
    if (path.isNotBlank()) sb.append("&path=").append(enc(path))
    if (sni.isNotBlank()) sb.append("&sni=").append(enc(sni))
    sb.append("#").append(enc(name))
    return sb.toString()
}

/** Form to add an account by hand (VMess, VLESS or Trojan). */
@Composable
fun ManualAddDialog(onAction: (MainAction) -> Unit, onDismiss: () -> Unit) {
    var proto by remember { mutableStateOf("vmess") }
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("80") }
    var id by remember { mutableStateOf("") }
    var net by remember { mutableStateOf("ws") }
    var tls by remember { mutableStateOf(false) }
    var sni by remember { mutableStateOf("") }
    var hostHeader by remember { mutableStateOf("") }
    var path by remember { mutableStateOf("/") }
    var ignoreCert by remember { mutableStateOf(MmkvManager.decodeSettingsBool("sdl_auto_vcn", true)) }
    var error by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    val ctx = androidx.compose.ui.platform.LocalContext.current

    fun fillFrom(text: String) {
        val r = parseAccountLink(text.trim())
        if (r == null) {
            error = "Lien non reconnu (vmess://, vless:// ou trojan://)."
            return
        }
        error = ""
        proto = r["proto"] ?: proto
        name = r["name"] ?: ""
        host = r["host"] ?: ""
        port = r["port"] ?: "80"
        id = r["id"] ?: ""
        net = r["net"] ?: "ws"
        tls = r["tls"] == "1"
        sni = r["sni"] ?: ""
        hostHeader = r["hostHeader"] ?: ""
        path = r["path"] ?: "/"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajouter manuellement") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    link, { link = it; if (it.contains("://")) fillFrom(it) },
                    label = { Text("Colle le lien ici (remplissage auto)") },
                    modifier = Modifier.fillMaxWidth(), maxLines = 3
                )
                Button(
                    onClick = {
                        try {
                            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            val t = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                            link = t
                            fillFrom(t)
                        } catch (e: Exception) {
                            error = "Impossible de lire le presse-papiers."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Coller et remplir automatiquement", fontSize = 12.sp) }
                Spacer(Modifier.height(8.dp))
                Text("Protocole", fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("vmess" to "VMess", "vless" to "VLESS", "trojan" to "Trojan").forEach { (key, label) ->
                        if (proto == key) Button(onClick = { proto = key }) { Text(label, fontSize = 12.sp) }
                        else OutlinedButton(onClick = { proto = key }) { Text(label, fontSize = 12.sp) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(name, { name = it }, label = { Text("Nom") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(host, { host = it }, label = { Text("Adresse / host") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(port, { port = it }, label = { Text("Port") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    id, { id = it },
                    label = { Text(if (proto == "trojan") "Mot de passe" else "UUID") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Text("Type de réseau", fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ws", "tcp").forEach { key ->
                        if (net == key) Button(onClick = { net = key }) { Text(key, fontSize = 12.sp) }
                        else OutlinedButton(onClick = { net = key }) { Text(key, fontSize = 12.sp) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = tls, onCheckedChange = { tls = it })
                    Text("Sécurité TLS")
                }
                if (tls) {
                    OutlinedTextField(sni, { sni = it }, label = { Text("SNI") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(hostHeader, { hostHeader = it }, label = { Text("Host (en-tête)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(path, { path = it }, label = { Text("Chemin (path)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (tls) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = ignoreCert, onCheckedChange = { ignoreCert = it })
                        Text("Ignorer les erreurs de certificat (SNI détourné)", fontSize = 12.sp)
                    }
                }
                if (error.isNotEmpty()) {
                    Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (host.isBlank() || port.toIntOrNull() == null || id.isBlank()) {
                    error = "Adresse, port et UUID / mot de passe sont obligatoires."
                } else {
                    MmkvManager.encodeSettings("sdl_auto_vcn", ignoreCert)
                    val label = name.ifBlank { host }
                    onAction(
                        MainAction.ImportBatchConfig(
                            buildLink(proto, label, host.trim(), port.trim(), id.trim(), net, tls, sni.trim(), hostHeader.trim(), path.trim())
                        )
                    )
                    onDismiss()
                }
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}


/** Reads a vmess:// vless:// or trojan:// link into form fields (null if unknown). */
fun parseAccountLink(text: String): Map<String, String>? {
    return try {
        val t = text.lines().firstOrNull { it.contains("://") }?.trim() ?: return null
        val scheme = t.substringBefore("://").lowercase()
        val out = HashMap<String, String>()
        if (scheme == "vmess") {
            val raw = t.substringAfter("://").substringBefore("#").trim()
            val bytes = try {
                Base64.decode(raw, Base64.DEFAULT)
            } catch (e: Exception) {
                Base64.decode(raw, Base64.URL_SAFE or Base64.NO_PADDING)
            }
            val j = org.json.JSONObject(String(bytes))
            out["proto"] = "vmess"
            out["name"] = j.optString("ps")
            out["host"] = j.optString("add")
            out["port"] = j.optString("port", "80")
            out["id"] = j.optString("id")
            out["net"] = j.optString("net", "tcp").ifBlank { "tcp" }
            out["tls"] = if (j.optString("tls").equals("tls", true)) "1" else "0"
            out["sni"] = j.optString("sni")
            out["hostHeader"] = j.optString("host")
            out["path"] = j.optString("path", "/").ifBlank { "/" }
            out
        } else if (scheme == "vless" || scheme == "trojan") {
            val u = android.net.Uri.parse(t)
            out["proto"] = scheme
            out["name"] = u.fragment.orEmpty()
            out["host"] = u.host.orEmpty()
            out["port"] = (if (u.port > 0) u.port else 443).toString()
            out["id"] = u.userInfo.orEmpty()
            out["net"] = u.getQueryParameter("type") ?: "tcp"
            val sec = u.getQueryParameter("security") ?: "none"
            out["tls"] = if (sec == "tls" || sec == "reality") "1" else "0"
            out["sni"] = u.getQueryParameter("sni") ?: ""
            out["hostHeader"] = u.getQueryParameter("host") ?: ""
            out["path"] = (u.getQueryParameter("path") ?: "/").ifBlank { "/" }
            out
        } else null
    } catch (e: Exception) {
        null
    }
}

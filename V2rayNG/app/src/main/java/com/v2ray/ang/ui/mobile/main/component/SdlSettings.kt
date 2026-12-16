package com.v2ray.ang.ui.mobile.main.component

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.core.CoreNativeManager
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.AboutActivity
import com.v2ray.ang.ui.mobile.CheckUpdateActivity
import com.v2ray.ang.ui.mobile.compose.SdlPalettes
import com.v2ray.ang.ui.mobile.compose.ThemeManager
import com.v2ray.ang.ui.mobile.main.MainAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Owner's contact number shown in the settings. */
private const val SDL_CONTACT = "+22658965519"
private const val SDL_CONTACT_SHOWN = "+226 58 96 55 19"

/** Device id, signed export packages, and the list of accounts whose details are hidden. */
object SdlGuard {
    private const val SECRET = "sdl-9f3a1c7e5b2d48a6c01e77b3"
    private const val HIDDEN_KEY = "sdl_hidden_hosts"

    /** Random id, different on every install, kept in the app settings. */
    fun deviceId(): String {
        var id = MmkvManager.decodeSettingsString("sdl_device_id", "") ?: ""
        if (id.length != 17) {
            val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            val r = SecureRandom()
            val raw = (1..15).map { chars[r.nextInt(chars.length)] }.joinToString("")
            id = raw.substring(0, 5) + "-" + raw.substring(5, 10) + "-" + raw.substring(10, 15)
            MmkvManager.encodeSettings("sdl_device_id", id)
        }
        return id
    }

    private fun hosts(): Set<String> =
        (MmkvManager.decodeSettingsString(HIDDEN_KEY, "") ?: "").split(",").filter { it.isNotBlank() }.toSet()

    fun addHidden(host: String) {
        if (host.isBlank()) return
        MmkvManager.encodeSettings(HIDDEN_KEY, (hosts() + host).joinToString(","))
    }

    fun isHidden(profile: ProfileItem?): Boolean {
        val h = profile?.server ?: return false
        return h.isNotBlank() && hosts().contains(h)
    }

    fun anyHidden(): Boolean = hosts().isNotEmpty()

    fun isHiddenGuid(guid: String?): Boolean =
        guid != null && isHidden(MmkvManager.decodeServerConfig(guid))

    private fun devKey(dev: String): SecretKeySpec {
        val k = MessageDigest.getInstance("SHA-256").digest(("$SECRET:$dev").toByteArray())
        return SecretKeySpec(k, "AES")
    }

    private fun encFor(dev: String, text: String): String {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, devKey(dev), GCMParameterSpec(128, iv))
        val out = c.doFinal(text.toByteArray())
        return Base64.encodeToString(iv + out, Base64.NO_WRAP)
    }

    private fun decFor(dev: String, b64: String): String? = try {
        val all = Base64.decode(b64, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, devKey(dev), GCMParameterSpec(128, all.copyOfRange(0, 12)))
        String(c.doFinal(all.copyOfRange(12, all.size)))
    } catch (e: Exception) {
        null
    }

    private fun mac(data: String): String {
        val m = Mac.getInstance("HmacSHA256")
        m.init(SecretKeySpec(SECRET.toByteArray(), "HmacSHA256"))
        return m.doFinal(data.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    /** Server host of an account link (vless / trojan / ss / vmess). */
    fun hostOf(link: String): String = try {
        if (link.startsWith("vmess://")) {
            val raw = Base64.decode(link.removePrefix("vmess://").trim(), Base64.DEFAULT)
            JSONObject(String(raw)).optString("add")
        } else {
            URI(link.trim()).host ?: ""
        }
    } catch (e: Exception) {
        ""
    }

    fun makePackage(name: String, link: String, endMs: Long, dev: String, hide: Boolean): String {
        val j = JSONObject()
        j.put("n", name)
        j.put("e", endMs)
        j.put("h", if (hide) 1 else 0)
        if (dev.isNotBlank()) {
            j.put("d", dev)
            j.put("x", encFor(dev, link))
        } else {
            j.put("l", link)
        }
        val body = Base64.encodeToString(j.toString().toByteArray(), Base64.NO_WRAP)
        return "SDL1:" + body + "." + mac(body)
    }

    class Parsed(val link: String, val endMs: Long, val hide: Boolean)

    /** Returns the package content, or a string error message in [err]. */
    fun parsePackage(text: String, err: (String) -> Unit): Parsed? {
        try {
            val t = text.trim().removePrefix("SDL1:")
            val i = t.lastIndexOf('.')
            if (i < 0) { err("Fichier invalide"); return null }
            val body = t.substring(0, i)
            if (mac(body) != t.substring(i + 1)) { err("Fichier modifié ou invalide"); return null }
            val j = JSONObject(String(Base64.decode(body, Base64.NO_WRAP)))
            val dev = j.optString("d", "")
            val link: String
            if (dev.isNotBlank()) {
                if (dev != deviceId()) { err("Ce fichier est réservé à un autre téléphone"); return null }
                link = decFor(dev, j.optString("x")) ?: run { err("Fichier illisible"); return null }
            } else {
                link = j.optString("l")
            }
            if (link.isBlank()) { err("Fichier vide"); return null }
            return Parsed(link, j.optLong("e", 0L), j.optInt("h", 0) == 1)
        } catch (e: Exception) {
            err("Fichier invalide")
            return null
        }
    }

    fun pinHash(pin: String): String =
        MessageDigest.getInstance("SHA-256").digest((pin + SECRET).toByteArray()).joinToString("") { "%02x".format(it) }
}

private fun copyToClipboard(c: Context, text: String) {
    try {
        val cm = c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("sdl", text))
        Toast.makeText(c, "Copié", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
    }
}

/** Rewrites a pasted "SDL1:" package into a normal account import. Returns true if handled. */
fun sdlHandleImport(c: Context, text: String, doImport: (String) -> Unit): Boolean {
    if (!text.trim().startsWith("SDL1:")) return false
    val p = SdlGuard.parsePackage(text) { m -> Toast.makeText(c, m, Toast.LENGTH_LONG).show() } ?: return true
    doImport(p.link)
    if (p.hide) SdlGuard.addHidden(SdlGuard.hostOf(p.link))
    if (p.endMs > 0L) MmkvManager.encodeSettings("sdl_exp_all", p.endMs)
    return true
}

// ---------------------------------------------------------------- UI pieces

@Composable
private fun SecTitle(t: String) {
    Text(
        t, color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp,
        fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 6.dp)
    )
}

@Composable
private fun CardCol(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) { content() }
}

@Composable
private fun RowItem(title: String, sub: String? = null, subColor: Color? = null, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = scheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (sub != null) Text(sub, color = subColor ?: scheme.onSurfaceVariant, fontSize = 12.sp)
        }
        trailing()
    }
}

@Composable
private fun SwitchItem(title: String, sub: String?, key: String, default: Boolean, onChanged: (Boolean) -> Unit = {}) {
    var v by remember { mutableStateOf(MmkvManager.decodeSettingsBool(key, default)) }
    RowItem(title, sub) {
        Switch(checked = v, onCheckedChange = { v = it; MmkvManager.encodeSettings(key, it); onChanged(it) })
    }
}

// ---------------------------------------------------------------- Settings screen

@Composable
fun SdlSettingsDialog(
    groups: List<GroupMapItem>,
    selectedGuid: String?,
    onAction: (MainAction) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val paletteIndex by ThemeManager.palette.collectAsState()
    var showNetwork by remember { mutableStateOf(false) }
    var showDiag by remember { mutableStateOf(false) }
    var showOwner by remember { mutableStateOf(false) }
    var updating by remember { mutableStateOf(false) }

    if (showNetwork) SdlNetworkDialog(groups, selectedGuid, onAction) { showNetwork = false }
    if (showDiag) SdlDiagDialog(selectedGuid) { showDiag = false }
    if (showOwner) SdlOwnerDialog(groups, selectedGuid) { showOwner = false }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(scheme.surfaceContainer).clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Text("←", color = scheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.size(12.dp))
                Column {
                    Text("Paramètres", color = scheme.onBackground, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("SDL TUNEL · version ${BuildConfig.VERSION_NAME}", color = scheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }

            SecTitle("CONTACT")
            CardCol {
                RowItem("Support SDL", SDL_CONTACT_SHOWN)
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            try {
                                c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + SDL_CONTACT.removePrefix("+"))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (e: Exception) {
                                Toast.makeText(c, "WhatsApp introuvable", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("WhatsApp", fontSize = 13.sp) }
                    OutlinedButton(
                        onClick = {
                            try {
                                c.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$SDL_CONTACT")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (e: Exception) {
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Appeler", fontSize = 13.sp) }
                }
            }

            SecTitle("THÈME")
            CardCol {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SdlPalettes.forEachIndexed { index, p ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(p.primary)
                                .border(if (index == paletteIndex) 3.dp else 0.dp, Color.White, CircleShape)
                                .clickable { ThemeManager.setPalette(index) }
                        )
                    }
                    Text(SdlPalettes.getOrNull(paletteIndex)?.name ?: "", color = scheme.onSurfaceVariant, fontSize = 13.sp)
                }
            }

            SecTitle("CONNEXION")
            CardCol {
                RowItem("Réseau", "Orange · Moov · Telecel", onClick = { showNetwork = true }) { Text("›", color = scheme.onSurfaceVariant, fontSize = 20.sp) }
                SwitchItem("Mode rapide (DNS local)", "Réponses DNS plus rapides", AppConfig.PREF_LOCAL_DNS_ENABLED, false)
                RowItem(
                    if (updating) "Mise à jour en cours…" else "Mettre à jour les serveurs",
                    "Recharge les comptes depuis l'abonnement",
                    onClick = {
                        if (!updating) {
                            updating = true
                            scope.launch {
                                val r = withContext(Dispatchers.IO) { AngConfigManager.updateConfigViaSubAll() }
                                updating = false
                                onAction(MainAction.RefreshGroups)
                                Toast.makeText(c, "Serveurs mis à jour : ${r.configCount}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                ) { Text("›", color = scheme.onSurfaceVariant, fontSize = 20.sp) }
            }

            SecTitle("COMPTE")
            CardCol {
                val id = remember { SdlGuard.deviceId() }
                RowItem("Mon ID appareil", "$id · touche pour copier", onClick = { copyToClipboard(c, id) })
                RowItem("Abonnement", "Date de fin sur l'écran d'accueil")
            }

            SecTitle("OUTILS")
            CardCol {
                RowItem("Rechercher une mise à jour", null, onClick = {
                    c.startActivity(Intent(c, CheckUpdateActivity::class.java))
                }) { Text("›", color = scheme.onSurfaceVariant, fontSize = 20.sp) }
                RowItem("Diagnostic moteur", "Version, serveur, certificat", onClick = { showDiag = true }) { Text("›", color = scheme.onSurfaceVariant, fontSize = 20.sp) }
                RowItem("Vie privée et licences", null, onClick = {
                    c.startActivity(Intent(c, AboutActivity::class.java))
                }) { Text("›", color = scheme.onSurfaceVariant, fontSize = 20.sp) }
            }

            SecTitle("PROPRIÉTAIRE")
            CardCol {
                RowItem("👑 Coin du propriétaire", "Export verrouillé par appareil", onClick = { showOwner = true }) { Text("›", color = scheme.onSurfaceVariant, fontSize = 20.sp) }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ---------------------------------------------------------------- Network picker

@Composable
private fun SdlNetworkDialog(
    groups: List<GroupMapItem>,
    selectedGuid: String?,
    onAction: (MainAction) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalContext.current
    val items: List<Pair<String, ProfileItem>> = remember(groups) {
        groups.flatMap { g ->
            MmkvManager.decodeServerList(g.id).mapNotNull { guid ->
                MmkvManager.decodeServerConfig(guid)?.let { guid to it }
            }
        }.distinctBy { it.first }
    }
    val nets = listOf("Orange", "Moov", "Telecel")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choisir le réseau") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                nets.forEach { n ->
                    val match = items.firstOrNull { (it.second.remarks).contains(n, ignoreCase = true) }
                    val active = match != null && match.first == selectedGuid
                    OutlinedButton(
                        onClick = {
                            if (match == null) {
                                Toast.makeText(c, "Non inclus dans votre abonnement", Toast.LENGTH_SHORT).show()
                            } else {
                                onAction(MainAction.SelectServer(match.first))
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            n + if (active) "  ✓" else if (match == null) "  · non inclus" else "",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } }
    )
}

// ---------------------------------------------------------------- Diagnostic

@Composable
private fun SdlDiagDialog(selectedGuid: String?, onDismiss: () -> Unit) {
    val c = LocalContext.current
    val p = selectedGuid?.let { MmkvManager.decodeServerConfig(it) }
    val hidden = SdlGuard.isHidden(p)
    val engine = try { CoreNativeManager.getLibVersion() } catch (e: Throwable) { "?" }
    val report = buildString {
        appendLine("Application : SDL TUNEL ${BuildConfig.VERSION_NAME}")
        appendLine("Moteur : $engine")
        appendLine("Android : ${Build.VERSION.RELEASE}")
        appendLine("Compte : ${p?.remarks ?: "aucun"}")
        appendLine("Type : ${p?.configType?.name ?: "-"}")
        appendLine("Serveur : " + (if (hidden) "masqué" else "${p?.server}:${p?.serverPort}"))
        appendLine("Transport : ${p?.network ?: "-"}")
        appendLine("Certificat : " + if (p?.pinnedCA256.isNullOrBlank()) "non épinglé" else "épinglé")
        appendLine("DNS local : " + MmkvManager.decodeSettingsBool(AppConfig.PREF_LOCAL_DNS_ENABLED, false))
        appendLine("ID appareil : ${SdlGuard.deviceId()}")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Diagnostic moteur") },
        text = { Text(report, fontSize = 13.sp, modifier = Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } },
        dismissButton = { TextButton(onClick = { copyToClipboard(c, report) }) { Text("Copier le rapport") } }
    )
}

// ---------------------------------------------------------------- Owner corner

@Composable
private fun SdlOwnerDialog(groups: List<GroupMapItem>, selectedGuid: String?, onDismiss: () -> Unit) {
    val c = LocalContext.current
    val stored = MmkvManager.decodeSettingsString("sdl_owner_pin", "") ?: ""
    var unlocked by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var devId by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("30") }
    var hide by remember { mutableStateOf(true) }
    var pick by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf("") }
    val items: List<Pair<String, ProfileItem>> = remember(groups) {
        groups.flatMap { g ->
            MmkvManager.decodeServerList(g.id).mapNotNull { guid ->
                MmkvManager.decodeServerConfig(guid)?.let { guid to it }
            }
        }.distinctBy { it.first }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (unlocked) "Coin du propriétaire" else if (stored.isBlank()) "Crée ton code (4 chiffres ou plus)" else "Code du propriétaire") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!unlocked) {
                    OutlinedTextField(value = pin, onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(12) }, label = { Text("Code") }, singleLine = true)
                } else if (items.isEmpty()) {
                    Text("Aucun compte à exporter.")
                } else {
                    val cur = items[pick.coerceIn(0, items.lastIndex)]
                    Text("Compte : ${cur.second.remarks.ifBlank { "(sans nom)" }}", fontWeight = FontWeight.Bold)
                    if (items.size > 1) {
                        TextButton(onClick = { pick = (pick + 1) % items.size; result = "" }) { Text("Compte suivant ›") }
                    }
                    OutlinedTextField(
                        value = devId, onValueChange = { devId = it.uppercase().take(17); result = "" },
                        label = { Text("ID appareil du client (facultatif)") }, singleLine = true
                    )
                    OutlinedTextField(
                        value = days, onValueChange = { days = it.filter { ch -> ch.isDigit() }.take(4); result = "" },
                        label = { Text("Durée en jours (0 = illimité)") }, singleLine = true
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Masquer les détails du serveur", fontWeight = FontWeight.SemiBold)
                            Text("Adresse, ID, SNI cachés chez le client", fontSize = 12.sp)
                        }
                        Switch(checked = hide, onCheckedChange = { hide = it; result = "" })
                    }
                    Button(
                        onClick = {
                            val link = AngConfigManager.shareConfig(cur.first)
                            if (link.isBlank()) {
                                Toast.makeText(c, "Export impossible", Toast.LENGTH_SHORT).show()
                            } else if (devId.isNotBlank() && devId.length != 17) {
                                Toast.makeText(c, "ID appareil : 17 caractères (XXXXX-XXXXX-XXXXX)", Toast.LENGTH_LONG).show()
                            } else {
                                val d = days.toIntOrNull() ?: 0
                                val end = if (d > 0) System.currentTimeMillis() + d * 86400000L else 0L
                                result = SdlGuard.makePackage(cur.second.remarks, link, end, devId.trim(), hide)
                                copyToClipboard(c, result)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Créer et copier le fichier") }
                    if (result.isNotBlank()) {
                        Text("Copié. Colle-le dans WhatsApp et envoie-le au client." + if (devId.isNotBlank()) " 🔒 Réservé à son téléphone." else "", fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            if (!unlocked) {
                TextButton(onClick = {
                    if (stored.isBlank()) {
                        if (pin.length >= 4) { MmkvManager.encodeSettings("sdl_owner_pin", SdlGuard.pinHash(pin)); unlocked = true }
                        else Toast.makeText(c, "4 chiffres minimum", Toast.LENGTH_SHORT).show()
                    } else if (SdlGuard.pinHash(pin) == stored) {
                        unlocked = true
                    } else {
                        Toast.makeText(c, "Code incorrect", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Valider") }
            } else {
                TextButton(onClick = onDismiss) { Text("Fermer") }
            }
        },
        dismissButton = { if (!unlocked) TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

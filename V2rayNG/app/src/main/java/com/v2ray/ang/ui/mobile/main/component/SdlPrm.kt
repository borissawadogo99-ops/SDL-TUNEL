package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.v2ray.ang.R
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.main.MainAction
import kotlinx.coroutines.delay

object SdlSplashState { var shown = false }

/** Poster shown once when the app opens. */
@Composable
fun SdlSplash() {
    var visible by remember { mutableStateOf(!SdlSplashState.shown) }
    LaunchedEffect(visible) {
        if (visible) {
            SdlSplashState.shown = true
            delay(2800)
            visible = false
        }
    }
    if (!visible) return
    Dialog(
        onDismissRequest = { visible = false },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            Modifier.fillMaxSize().background(Color(0xFF050B1A)).clickable { visible = false },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.sdl_poster),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }
    }
}

@Composable
private fun RoundIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(scheme.surfaceContainer)
            .border(2.dp, scheme.primary, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** Bottom bar: "+" (add manually) and gear (SDL prm). */
@Composable
fun SdlBottomBar(onAdd: () -> Unit, onPrm: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RoundIconButton(onAdd) {
            Text("+", color = MaterialTheme.colorScheme.onSurface, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(27.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(27.dp))
                .clickable(onClick = onPrm)
                .padding(horizontal = 22.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("⚙", color = MaterialTheme.colorScheme.primary, fontSize = 22.sp)
            Text("  SDL prm", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PrmButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
}

/** SDL prm: import (paste / file / QR / manual) and the list of imported accounts. */
@Composable
fun SdlPrmDialog(
    groups: List<GroupMapItem>,
    selectedGuid: String?,
    onAction: (MainAction) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var refresh by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    val items: List<Pair<String, ProfileItem>> = remember(groups, refresh) {
        groups.flatMap { g ->
            MmkvManager.decodeServerList(g.id).mapNotNull { guid ->
                MmkvManager.decodeServerConfig(guid)?.let { guid to it }
            }
        }.distinctBy { it.first }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(22.dp))
                .background(scheme.background)
                .border(1.dp, scheme.primary.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("⚙ SDL prm", color = scheme.onBackground, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Fermer") }
            }
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(scheme.surfaceContainer)
                    .padding(12.dp)
            ) {
                Text("Mes comptes (${items.size})", color = scheme.secondary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                if (items.isEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Aucun compte importé.", color = scheme.onSurfaceVariant, fontSize = 13.sp)
                }
                items.forEach { (guid, profile) ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = guid == selectedGuid,
                                onCheckedChange = { onAction(MainAction.SelectServer(guid)); onDismiss() }
                            )
                            Text(
                                profile.remarks.ifBlank { "(sans nom)" },
                                fontWeight = FontWeight.Bold, fontSize = 15.sp, color = scheme.onSurface
                            )
                        }
                        Text(
                            "${profile.configType.name} · ${profile.server}:${profile.serverPort}",
                            fontSize = 12.sp, color = scheme.onSurfaceVariant
                        )
                        Row {
                            TextButton(onClick = { onAction(MainAction.SelectServer(guid)); onDismiss() }) { Text("Choisir") }
                            TextButton(onClick = { onDismiss(); onAction(MainAction.EditServer(guid, profile)) }) { Text("Modifier") }
                            TextButton(onClick = { onAction(MainAction.RemoveServer(guid)); refresh++ }) {
                                Text("Supprimer", color = scheme.error)
                            }
                        }
                    }
                }
                if (items.isNotEmpty()) {
                    Row {
                        TextButton(onClick = { onAction(MainAction.ExportAll) }) { Text("Exporter") }
                        TextButton(onClick = {
                            if (confirmClear) {
                                onAction(MainAction.RemoveAllServers); confirmClear = false; refresh++
                            } else confirmClear = true
                        }) { Text(if (confirmClear) "Confirmer ?" else "Tout effacer", color = scheme.error) }
                    }
                }
            }
        }
    }
}

/** "+" : import an account (paste, file, QR code, manual). */
@Composable
fun SdlAddDialog(onAction: (MainAction) -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var showManual by remember { mutableStateOf(false) }
    if (showManual) ManualAddDialog(onAction = onAction, onDismiss = { showManual = false; onDismiss() })
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .clip(RoundedCornerShape(22.dp))
                .background(scheme.background)
                .border(1.dp, scheme.primary.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("+ Ajouter", color = scheme.onBackground, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Fermer") }
            }
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(scheme.surfaceContainer)
                    .padding(12.dp)
            ) {
                Text("Importer un compte", color = scheme.secondary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrmButton("Coller", Modifier.weight(1f)) { onAction(MainAction.ImportClipboard); onDismiss() }
                    PrmButton("Fichier", Modifier.weight(1f)) { onAction(MainAction.ImportConfigLocal); onDismiss() }
                    PrmButton("QR code", Modifier.weight(1f)) { onAction(MainAction.ImportQRcode); onDismiss() }
                }
                Spacer(Modifier.height(8.dp))
                PasteImportBox(onAction)
                Spacer(Modifier.height(6.dp))
                PrmButton("Ajouter manuellement", Modifier.fillMaxWidth()) { showManual = true }
            }
        }
    }
}

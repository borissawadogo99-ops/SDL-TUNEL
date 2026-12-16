package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.main.MainAction

/** Side-menu list of every imported account, with select / edit / delete. */
@Composable
fun MyAccountsDialog(
    groups: List<GroupMapItem>,
    selectedGuid: String?,
    onAction: (MainAction) -> Unit,
    onDismiss: () -> Unit,
) {
    var refresh by remember { mutableIntStateOf(0) }
    var confirmClear by remember { androidx.compose.runtime.mutableStateOf(false) }
    val items: List<Pair<String, ProfileItem>> = remember(groups, refresh) {
        groups.flatMap { g ->
            MmkvManager.decodeServerList(g.id).mapNotNull { guid ->
                MmkvManager.decodeServerConfig(guid)?.let { guid to it }
            }
        }.distinctBy { it.first }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mes comptes (${items.size})") },
        text = {
            if (items.isEmpty()) {
                Text("Aucun compte importé. Utilise « Coller », « Fichier » ou « QR code » sur l'écran principal.")
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    items(items, key = { it.first }) { (guid, profile) ->
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = guid == selectedGuid,
                                    onCheckedChange = {
                                        onAction(MainAction.SelectServer(guid))
                                        onDismiss()
                                    }
                                )
                                Text(
                                    profile.remarks.ifBlank { "(sans nom)" },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                if (SdlGuard.isHidden(profile)) profile.configType.name else "${profile.configType.name} · ${profile.server}:${profile.serverPort}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                                TextButton(onClick = {
                                    onAction(MainAction.SelectServer(guid))
                                    onDismiss()
                                }) { Text("Choisir") }
                                TextButton(onClick = {
                                    onDismiss()
                                    onAction(MainAction.EditServer(guid, profile))
                                }) { Text("Modifier") }
                                TextButton(onClick = {
                                    onAction(MainAction.RemoveServer(guid))
                                    refresh++
                                }) { Text("Supprimer", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } },
        dismissButton = {
            Row {
                TextButton(onClick = { onAction(MainAction.ExportAll) }) { Text("Exporter") }
                TextButton(onClick = {
                    if (confirmClear) {
                        onAction(MainAction.RemoveAllServers)
                        confirmClear = false
                        refresh++
                    } else {
                        confirmClear = true
                    }
                }) {
                    Text(
                        if (confirmClear) "Confirmer ?" else "Tout effacer",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    )
}

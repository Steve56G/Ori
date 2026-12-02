package com.ori.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ori.app.BuildConfig
import com.ori.app.data.local.entity.HouseMember
import com.ori.app.domain.member.MemberAuthorization
import com.ori.app.domain.wifi.HomeMatchStatus
import com.ori.app.domain.wifi.WifiPresenceSnapshot
import com.ori.app.ui.OriUiState
import com.ori.app.ui.components.PermissionsAndLocationBanner
import com.ori.app.ui.components.PresenceStatusBadge
import com.ori.app.ui.theme.OriHomeGreen

@Composable
fun HouseSettingsScreen(
    state: OriUiState,
    onRequestPermissions: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onSetHomeWifi: () -> Unit,
    onAddMeshBssid: () -> Unit,
    onClearHomeWifi: () -> Unit,
    onSelectCooldown: (Long) -> Unit,
    onResetCooldown: () -> Unit,
    onAssumeMember: (Long) -> Unit,
    onReturnToOwner: () -> Unit,
    onDeleteMember: (Long) -> Unit,
    onOpenAddMember: () -> Unit,
    onToggleChiefMode: () -> Unit,
    onDisableChiefMode: () -> Unit
) {
    var memberPendingDelete by remember { mutableStateOf<HouseMember?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings_permissions_banner") {
            PermissionsAndLocationBanner(
                snapshot = state.wifiSnapshot,
                onRequestPermissions = onRequestPermissions,
                onOpenLocationSettings = onOpenLocationSettings
            )
        }

        item(key = "settings_wifi_card") {
            WifiConfigurationCard(
                snapshot = state.wifiSnapshot,
                onSetHomeWifi = onSetHomeWifi,
                onAddMeshBssid = onAddMeshBssid,
                onClearHomeWifi = onClearHomeWifi,
                onSelectCooldown = onSelectCooldown,
                onResetCooldown = onResetCooldown
            )
        }

        item(key = "settings_members_card") {
            MembersConfigurationCard(
                members = state.members,
                currentUser = state.currentUser,
                deviceOwnerId = state.deviceOwnerId,
                isChiefMode = state.isChiefMode,
                onAssumeMember = onAssumeMember,
                onReturnToOwner = onReturnToOwner,
                onRequestDeleteMember = { memberPendingDelete = it },
                onOpenAddMember = onOpenAddMember,
                onDisableChiefMode = onDisableChiefMode
            )
        }

        item(key = "settings_diagnostics_card") {
            DiagnosticsCard(
                snapshot = state.wifiSnapshot,
                onDebugSecretTapTriggered = onToggleChiefMode
            )
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    val pendingDelete = memberPendingDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { memberPendingDelete = null },
            title = { Text("Elimina ${pendingDelete.nome}?") },
            text = {
                Text(
                    "Verranno eliminati anche i promemoria assegnati a ${pendingDelete.nome}. " +
                        "L'operazione non è reversibile."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMember(pendingDelete.id)
                        memberPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Elimina")
                }
            },
            dismissButton = {
                TextButton(onClick = { memberPendingDelete = null }) {
                    Text("Annulla")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WifiConfigurationCard(
    snapshot: WifiPresenceSnapshot,
    onSetHomeWifi: () -> Unit,
    onAddMeshBssid: () -> Unit,
    onClearHomeWifi: () -> Unit,
    onSelectCooldown: (Long) -> Unit,
    onResetCooldown: () -> Unit
) {
    val isAtHome = snapshot.matchStatus == HomeMatchStatus.AT_HOME_EXACT
    val isMeshMatch = snapshot.matchStatus == HomeMatchStatus.SSID_MATCH_NEW_BSSID

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (snapshot.currentWifi.isWifiConnected) {
                            Icons.Rounded.Wifi
                        } else {
                            Icons.Rounded.WifiOff
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Sensore Wi-Fi di Casa",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                PresenceStatusBadge(matchStatus = snapshot.matchStatus)
            }

            val currentSsid = snapshot.currentWifi.ssid ?: if (snapshot.currentWifi.isWifiConnected) {
                "SSID non leggibile (verifica permessi/GPS)"
            } else {
                "Nessun Wi-Fi connesso"
            }
            val currentBssid = snapshot.currentWifi.bssid ?: "n/d"

            Text(
                text = "Rete attuale: $currentSsid",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "BSSID attuale: $currentBssid",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (snapshot.homeConfig.isConfigured) {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Wi-Fi Casa: ${snapshot.homeConfig.ssid}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        val bssidCount = snapshot.homeConfig.bssids.size
                        Text(
                            text = if (bssidCount == 0) {
                                "Nessun BSSID vincolato"
                            } else {
                                "$bssidCount BSSID salvati (supporto mesh/extender)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onClearHomeWifi) {
                        Text("Rimuovi")
                    }
                }
            }

            Button(
                onClick = onSetHomeWifi,
                enabled = snapshot.currentWifi.hasReadableIdentity,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Router,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (snapshot.homeConfig.isConfigured) {
                        "Aggiorna Wi-Fi Casa"
                    } else {
                        "Imposta questo Wi-Fi come Casa"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            AnimatedVisibility(visible = isMeshMatch) {
                FilledTonalButton(
                    onClick = onAddMeshBssid,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Aggiungi questo BSSID come nodo Mesh di Casa")
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (snapshot.cooldownStatus.isActive) {
                        "Cooldown attivo: ${snapshot.cooldownStatus.remainingMinutes} min rimasti"
                    } else if (isAtHome) {
                        "In casa · Anti-rimbalzo pronto"
                    } else {
                        "Anti-rimbalzo: pronto al rientro"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (snapshot.cooldownStatus.isActive) {
                    TextButton(onClick = onResetCooldown) {
                        Text("Azzera")
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(15L, 30L, 60L).forEach { minutes ->
                    FilterChip(
                        selected = snapshot.cooldownMinutes == minutes,
                        onClick = { onSelectCooldown(minutes) },
                        label = { Text("Cooldown ${minutes}m") }
                    )
                }
            }
        }
    }
}

@Composable
private fun MembersConfigurationCard(
    members: List<HouseMember>,
    currentUser: HouseMember?,
    deviceOwnerId: Long?,
    isChiefMode: Boolean,
    onAssumeMember: (Long) -> Unit,
    onReturnToOwner: () -> Unit,
    onRequestDeleteMember: (HouseMember) -> Unit,
    onOpenAddMember: () -> Unit,
    onDisableChiefMode: () -> Unit
) {
    val memberNamesById = remember(members) { members.associate { it.id to it.nome } }
    val ownerMember = remember(members, deviceOwnerId) {
        members.firstOrNull { it.id == deviceOwnerId }
    }
    val isAssumingOther = currentUser != null && deviceOwnerId != null && currentUser.id != deviceOwnerId

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Membri della Casa",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                TextButton(onClick = onOpenAddMember) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Membro")
                }
            }

            if (BuildConfig.DEBUG && isChiefMode) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Modalità Capo (Debug): controllo completo",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        TextButton(onClick = onDisableChiefMode) {
                            Text("Esci")
                        }
                    }
                }
            }

            if (isAssumingOther && ownerMember != null) {
                FilledTonalButton(
                    onClick = onReturnToOwner,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Torna al tuo profilo (${ownerMember.nome})")
                }
            }

            Text(
                text = "Tutti possono creare membri. Puoi assumere o eliminare solo i membri che hai creato tu.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            members.forEachIndexed { index, member ->
                if (index > 0) {
                    HorizontalDivider()
                }
                val isCurrent = member.id == currentUser?.id
                val isOwner = member.id == deviceOwnerId
                val creatorName = member.createdByMemberId?.let { memberNamesById[it] }
                val subtitle = when {
                    isOwner && creatorName == null -> "Profilo titolare di questo telefono"
                    creatorName != null -> "Creato da $creatorName"
                    else -> "Membro indipendente"
                }

                val canAssume = MemberAuthorization.canAssumeMember(
                    target = member,
                    currentUser = currentUser,
                    deviceOwnerId = deviceOwnerId,
                    isChiefMode = isChiefMode
                )
                val canDelete = MemberAuthorization.canDeleteMember(
                    target = member,
                    currentUser = currentUser,
                    deviceOwnerId = deviceOwnerId,
                    totalMembersCount = members.size,
                    isChiefMode = isChiefMode
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = member.nome,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                            )
                            if (isCurrent) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = "Attivo",
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (canAssume) {
                            TextButton(onClick = { onAssumeMember(member.id) }) {
                                Text(if (isOwner) "Torna" else "Assumi")
                            }
                        }
                        if (canDelete) {
                            IconButton(onClick = { onRequestDeleteMember(member) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Elimina ${member.nome}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsCard(
    snapshot: WifiPresenceSnapshot,
    onDebugSecretTapTriggered: () -> Unit
) {
    val perms = snapshot.permissions
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMillis by remember { mutableLongStateOf(0L) }

    val titleModifier = if (BuildConfig.DEBUG) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) {
            val now = System.currentTimeMillis()
            tapCount = if (now - lastTapMillis <= 1_500L) tapCount + 1 else 1
            lastTapMillis = now
            if (tapCount >= 5) {
                tapCount = 0
                onDebugSecretTapTriggered()
            }
        }
    } else {
        Modifier
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Stato permessi e sistema",
                style = MaterialTheme.typography.titleMedium,
                modifier = titleModifier
            )
            DiagnosticRow("Permesso posizione precisa", perms.hasFineLocation)
            DiagnosticRow("Localizzazione di sistema attiva", perms.isSystemLocationEnabled)
            DiagnosticRow("Permesso notifiche", perms.hasNotificationPermission)
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircleOutline else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (ok) OriHomeGreen else MaterialTheme.colorScheme.error
        )
    }
}

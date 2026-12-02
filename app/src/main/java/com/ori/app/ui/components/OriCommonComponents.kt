package com.ori.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.ori.app.data.local.entity.HouseMember
import com.ori.app.data.local.entity.ReminderWithMember
import com.ori.app.domain.wifi.HomeMatchStatus
import com.ori.app.domain.wifi.WifiPresenceSnapshot
import com.ori.app.ui.theme.OriAwaySlate
import com.ori.app.ui.theme.OriHomeGreen

@Composable
fun PresenceStatusBadge(
    matchStatus: HomeMatchStatus,
    modifier: Modifier = Modifier
) {
    val label = when (matchStatus) {
        HomeMatchStatus.AT_HOME_EXACT -> "In casa"
        HomeMatchStatus.SSID_MATCH_NEW_BSSID -> "Nuovo nodo Mesh"
        HomeMatchStatus.AWAY -> "Fuori casa"
        HomeMatchStatus.NOT_CONFIGURED -> "Casa non configurata"
    }
    val color = when (matchStatus) {
        HomeMatchStatus.AT_HOME_EXACT -> OriHomeGreen
        HomeMatchStatus.SSID_MATCH_NEW_BSSID -> MaterialTheme.colorScheme.tertiary
        else -> OriAwaySlate
    }

    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.14f),
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun PermissionsAndLocationBanner(
    snapshot: WifiPresenceSnapshot,
    onRequestPermissions: () -> Unit,
    onOpenLocationSettings: () -> Unit
) {
    val perms = snapshot.permissions
    val missingLocationPerm = !perms.hasFineLocation
    val locationOff = !perms.isSystemLocationEnabled
    val missingNotifications = !perms.hasNotificationPermission

    if (!missingLocationPerm && !locationOff && !missingNotifications) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (locationOff) Icons.Rounded.LocationOff else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Configurazione sensore Wi-Fi incompleta",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }

            if (missingLocationPerm) {
                Text(
                    text = "• Permesso posizione precisa necessario su Android per leggere SSID e BSSID del router.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            if (locationOff) {
                Text(
                    text = "• Localizzazione di sistema disattivata: attivala dalle impostazioni per rilevare il Wi-Fi di casa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            if (missingNotifications) {
                Text(
                    text = "• Permesso notifiche disattivato: serve per il fallback se il telefono è silenzioso.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (missingLocationPerm || missingNotifications) {
                    Button(
                        onClick = onRequestPermissions,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text("Concedi permessi")
                    }
                }
                if (locationOff) {
                    OutlinedButton(onClick = onOpenLocationSettings) {
                        Text(
                            text = "Apri Posizione",
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderItemCard(
    item: ReminderWithMember,
    isForCurrentUser: Boolean,
    onToggleCompleted: (Boolean) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val reminder = item.reminder
    val creatorLabel = item.creator?.nome ?: "Sistema"
    val assigneeLabel = if (isForCurrentUser) {
        "${item.member.nome} (Tu)"
    } else {
        item.member.nome
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (reminder.isCompleted) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = reminder.isCompleted,
                onCheckedChange = onToggleCompleted
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = reminder.titolo,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (reminder.isCompleted) {
                        TextDecoration.LineThrough
                    } else {
                        TextDecoration.None
                    },
                    color = if (reminder.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "Da $creatorLabel → Per $assigneeLabel",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    if (reminder.privato) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Privato",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }

                    if (reminder.triggerOnReturnHome) {
                        Row(
                            modifier = Modifier.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Al rientro",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Elimina promemoria",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddMemberDialog(
    members: List<HouseMember>,
    currentUser: HouseMember?,
    isChiefMode: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, creatorIdOverride: Long?) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var selectedCreatorId by rememberSaveable { mutableLongStateOf(0L) }

    LaunchedEffect(members, currentUser) {
        if (members.isNotEmpty() && members.none { it.id == selectedCreatorId }) {
            selectedCreatorId = currentUser?.id ?: members.first().id
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aggiungi membro della casa") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (isChiefMode && members.isNotEmpty()) {
                    Text(
                        text = "Debug Capo · Crea come:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        members.forEach { member ->
                            FilterChip(
                                selected = member.id == selectedCreatorId,
                                onClick = { selectedCreatorId = member.id },
                                label = { Text(member.nome) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val override = if (isChiefMode && selectedCreatorId > 0L) {
                        selectedCreatorId
                    } else {
                        null
                    }
                    onConfirm(name, override)
                },
                enabled = name.isNotBlank()
            ) {
                Text("Aggiungi")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}

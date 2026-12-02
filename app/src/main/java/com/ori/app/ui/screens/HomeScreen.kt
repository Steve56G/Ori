package com.ori.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ori.app.ui.OriUiState
import com.ori.app.ui.components.PermissionsAndLocationBanner
import com.ori.app.ui.components.PresenceStatusBadge
import com.ori.app.ui.components.ReminderItemCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: OriUiState,
    onRefresh: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onSimulateReturnHome: () -> Unit,
    onStopSpeaking: () -> Unit,
    onToggleReminderCompleted: (Long, Boolean) -> Unit,
    onReturnToOwner: () -> Unit,
    onNavigateToReminders: () -> Unit,
    onNavigateToHouseSettings: () -> Unit
) {
    val activeUser = state.currentUser
    val pendingForCurrentUser = remember(state.reminders, activeUser) {
        state.reminders.filter {
            it.reminder.assignedToMemberId == activeUser?.id &&
                it.reminder.triggerOnReturnHome &&
                !it.reminder.isCompleted
        }
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "home_permissions") {
                PermissionsAndLocationBanner(
                    snapshot = state.wifiSnapshot,
                    onRequestPermissions = onRequestPermissions,
                    onOpenLocationSettings = onOpenLocationSettings
                )
            }

            item(key = "home_presence_summary") {
                HomePresenceSummaryCard(
                    state = state,
                    onReturnToOwner = onReturnToOwner,
                    onConfigureHouse = onNavigateToHouseSettings
                )
            }

            item(key = "home_voice_briefing") {
                VoiceBriefingCard(
                    memberName = activeUser?.nome ?: "Utente",
                    pendingCount = pendingForCurrentUser.size,
                    isSpeaking = state.isSpeaking,
                    lastBriefingText = state.lastBriefingText,
                    lastDeliveryStatus = state.lastDeliveryStatus,
                    onSimulateReturnHome = onSimulateReturnHome,
                    onStopSpeaking = onStopSpeaking
                )
            }

            item(key = "home_preview_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Al tuo rientro (${pendingForCurrentUser.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(onClick = onNavigateToReminders) {
                        Text("Vedi tutti")
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (pendingForCurrentUser.isEmpty()) {
                item(key = "home_preview_empty") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Nessun promemoria attivo per ${activeUser?.nome ?: "te"}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = onNavigateToReminders,
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("Gestisci i promemoria della casa")
                            }
                        }
                    }
                }
            } else {
                items(
                    items = pendingForCurrentUser.take(3),
                    key = { it.reminder.id }
                ) { item ->
                    ReminderItemCard(
                        item = item,
                        isForCurrentUser = true,
                        onToggleCompleted = { completed ->
                            onToggleReminderCompleted(item.reminder.id, completed)
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun HomePresenceSummaryCard(
    state: OriUiState,
    onReturnToOwner: () -> Unit,
    onConfigureHouse: () -> Unit
) {
    val snapshot = state.wifiSnapshot
    val ownerMember = remember(state.members, state.deviceOwnerId) {
        state.members.firstOrNull { it.id == state.deviceOwnerId }
    }
    val isAssumingOther = state.currentUser != null &&
        state.deviceOwnerId != null &&
        state.currentUser.id != state.deviceOwnerId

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
                        text = snapshot.currentWifi.ssid ?: "Wi-Fi non connesso",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                PresenceStatusBadge(matchStatus = snapshot.matchStatus)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isAssumingOther) {
                            "Stai assumendo: ${state.currentUser?.nome}"
                        } else {
                            "Profilo attivo: ${state.currentUser?.nome ?: "Nessuno"}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (isAssumingOther && ownerMember != null) {
                    TextButton(onClick = onReturnToOwner) {
                        Text("Torna a ${ownerMember.nome}")
                    }
                } else {
                    TextButton(onClick = onConfigureHouse) {
                        Text(
                            text = if (snapshot.homeConfig.isConfigured) {
                                "Dettagli"
                            } else {
                                "Configura"
                            }
                        )
                    }
                }
            }

            if (snapshot.cooldownStatus.isActive) {
                Text(
                    text = "Anti-rimbalzo attivo (${snapshot.cooldownStatus.remainingMinutes} min rimasti)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun VoiceBriefingCard(
    memberName: String,
    pendingCount: Int,
    isSpeaking: Boolean,
    lastBriefingText: String?,
    lastDeliveryStatus: String?,
    onSimulateReturnHome: () -> Unit,
    onStopSpeaking: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Briefing Vocale al Rientro",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Text(
                text = "$pendingCount promemoria attivi al rientro per $memberName.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSimulateReturnHome,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simula rientro a casa")
                }

                if (isSpeaking) {
                    FilledTonalButton(onClick = onStopSpeaking) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = "Ferma voce",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Stop")
                    }
                }
            }

            if (!lastBriefingText.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = lastDeliveryStatus ?: "Ultimo briefing",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = lastBriefingText,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

package com.ori.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ori.app.ui.OriUiState
import com.ori.app.ui.components.ReminderItemCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemindersScreen(
    state: OriUiState,
    onSelectMemberFilter: (Long?) -> Unit,
    onToggleShowCompleted: (Boolean) -> Unit,
    onToggleReminderCompleted: (Long, Boolean) -> Unit,
    onDeleteReminder: (Long) -> Unit
) {
    val filteredReminders = remember(
        state.reminders,
        state.selectedMemberFilterId,
        state.showCompletedReminders
    ) {
        state.reminders.filter { item ->
            val matchesMember = state.selectedMemberFilterId == null ||
                item.reminder.assignedToMemberId == state.selectedMemberFilterId
            val matchesCompletion = state.showCompletedReminders || !item.reminder.isCompleted
            matchesMember && matchesCompletion
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "reminders_filters") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Filtra per membro",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = state.selectedMemberFilterId == null,
                            onClick = { onSelectMemberFilter(null) },
                            label = { Text("Tutti") }
                        )
                        state.members.forEach { member ->
                            val isCurrent = member.id == state.currentUser?.id
                            FilterChip(
                                selected = state.selectedMemberFilterId == member.id,
                                onClick = { onSelectMemberFilter(member.id) },
                                label = {
                                    Text(
                                        if (isCurrent) "${member.nome} (Tu)" else member.nome
                                    )
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Mostra completati (${filteredReminders.size})",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = state.showCompletedReminders,
                            onCheckedChange = onToggleShowCompleted
                        )
                    }
                }
            }
        }

        if (filteredReminders.isEmpty()) {
            item(key = "reminders_empty") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = "Nessun promemoria corrisponde ai filtri attuali. Tocca + per crearne uno nuovo.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(
                items = filteredReminders,
                key = { it.reminder.id }
            ) { item ->
                ReminderItemCard(
                    item = item,
                    isForCurrentUser = item.reminder.assignedToMemberId == state.currentUser?.id,
                    onToggleCompleted = { completed ->
                        onToggleReminderCompleted(item.reminder.id, completed)
                    },
                    onDelete = {
                        onDeleteReminder(item.reminder.id)
                    }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

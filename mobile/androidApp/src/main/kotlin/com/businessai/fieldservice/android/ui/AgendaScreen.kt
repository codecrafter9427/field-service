package com.businessai.fieldservice.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.businessai.fieldservice.agenda.AgendaRepository
import com.businessai.fieldservice.android.ui.theme.SafetyOrange
import com.businessai.fieldservice.android.ui.theme.WarnAmber
import com.businessai.fieldservice.models.ConflictResolution
import com.businessai.fieldservice.models.ConflictView
import com.businessai.fieldservice.models.JobDetail
import com.businessai.fieldservice.models.SyncBadge
import com.businessai.fieldservice.models.WorkOrderSummary
import com.businessai.fieldservice.platformName
import com.businessai.fieldservice.sync.FileQueueStore
import com.businessai.fieldservice.sync.OfflineQueue
import java.io.File

private val STATUSES =
    listOf(
        "scheduled",
        "en_route",
        "in_progress",
        "waiting_for_parts",
        "completed",
        "cancelled",
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaScreen() {
    val context = LocalContext.current
    val repository =
        remember {
            val store =
                FileQueueStore(
                    File(context.filesDir, "offline_sync_queue.txt"),
                )
            AgendaRepository(queue = OfflineQueue(store))
        }

    var agenda by remember { mutableStateOf(repository.todayAgenda()) }
    var selectedJobId by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<JobDetail?>(null) }
    var noteDraft by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun reloadAgenda() {
        agenda = repository.todayAgenda()
    }

    fun openJob(id: String) {
        selectedJobId = id
        detail = repository.jobDetail(id)
        noteDraft = ""
        statusMessage = null
    }

    fun refreshDetail() {
        val id = selectedJobId ?: return
        detail = repository.jobDetail(id)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                title = {
                    Column {
                        Text(
                            "Field Service",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (detail == null) "Technician agenda" else "Job detail · offline sync",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
        ) {
            if (detail == null) {
                SyncBar(
                    pendingCount = repository.pendingCount(),
                    source = agenda.source,
                    message = statusMessage,
                    onSync = {
                        val result = repository.drainQueue()
                        statusMessage = result.message
                        reloadAgenda()
                    },
                    onRefresh = { reloadAgenda() },
                )
                Text(
                    text = "Platform: ${platformName()} · ${repository.healthHint()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(agenda.jobs, key = { it.id }) { job ->
                        AgendaJobCard(job) { openJob(job.id) }
                    }
                }
            } else {
                val current = detail!!
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 28.dp),
                ) {
                    TextButton(
                        onClick = {
                            selectedJobId = null
                            detail = null
                            reloadAgenda()
                        },
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text("← Back to agenda")
                    }

                    SyncBadgeChip(current.syncBadge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        current.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    StatusChip(current.status)
                    Text(
                        "Priority · ${current.priority.replace('_', ' ')}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    Text(
                        current.description ?: "No description",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    Text(
                        "Tech: ${current.technicianName ?: "—"}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    Text(
                        "Window: ${current.scheduledStartIso ?: "—"} → ${current.scheduledEndIso ?: "—"}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Base updated_at: ${current.updatedAt}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )

                    SectionTitle("Set status (queues offline)")
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        STATUSES.forEach { s ->
                            val selected = s == current.status
                            Button(
                                onClick = {
                                    detail = repository.changeStatus(current.id, s)
                                    statusMessage = "Queued status → ${formatStatus(s)}"
                                },
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor =
                                            if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                SafetyOrange
                                            },
                                    ),
                            ) {
                                Text(formatStatus(s))
                            }
                        }
                    }

                    SectionTitle("Checklist")
                    if (current.checklists.isEmpty()) {
                        Text("No checklists", style = MaterialTheme.typography.bodySmall)
                    } else {
                        current.checklists.forEach { cl ->
                            Text(
                                cl.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            cl.items.forEach { item ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                ) {
                                    Checkbox(
                                        checked = item.isCompleted,
                                        onCheckedChange = { checked ->
                                            detail =
                                                repository.toggleChecklist(
                                                    current.id,
                                                    item.id,
                                                    checked,
                                                )
                                            statusMessage = "Queued checklist ${item.label}"
                                        },
                                    )
                                    Text(
                                        buildString {
                                            append(item.label)
                                            if (item.pending) append(" · pending")
                                        },
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                }
                            }
                        }
                    }

                    SectionTitle("Notes")
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Add note (works offline)") },
                        minLines = 2,
                    )
                    Button(
                        onClick = {
                            if (noteDraft.isBlank()) return@Button
                            detail = repository.addNote(current.id, noteDraft)
                            noteDraft = ""
                            statusMessage = "Queued note"
                        },
                        modifier =
                            Modifier
                                .padding(top = 8.dp)
                                .fillMaxWidth(),
                        colors =
                            ButtonDefaults.buttonColors(containerColor = SafetyOrange),
                    ) {
                        Text("Queue note")
                    }
                    current.notes.forEach { note ->
                        Text(
                            buildString {
                                append("• ")
                                append(note.text)
                                if (note.pending) append(" · pending")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    SectionTitle("Sync queue")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val result = repository.drainQueue()
                                statusMessage = result.message
                                refreshDetail()
                            },
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                ),
                        ) { Text("Drain queue") }
                        OutlinedButton(onClick = { refreshDetail() }) { Text("Reload") }
                    }
                    statusMessage?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }

                    val conflicts = repository.conflicts(current.id)
                    if (conflicts.isNotEmpty()) {
                        SectionTitle("Conflicts — choose explicitly")
                        conflicts.forEach { c ->
                            ConflictCard(
                                conflict = c,
                                onKeepLocal = {
                                    detail =
                                        repository.resolveConflict(
                                            c.op.id,
                                            ConflictResolution.KEEP_LOCAL,
                                        )
                                    statusMessage = "Keep local — will retry with fresh base"
                                },
                                onTakeServer = {
                                    detail =
                                        repository.resolveConflict(
                                            c.op.id,
                                            ConflictResolution.TAKE_SERVER,
                                        )
                                    statusMessage = "Took server version"
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncBar(
    pendingCount: Int,
    source: String,
    message: String?,
    onSync: () -> Unit,
    onRefresh: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 1.dp,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        "Offline queue",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "$pendingCount pending · source=$source",
                        style = MaterialTheme.typography.bodyMedium,
                        color =
                            if (pendingCount > 0) {
                                WarnAmber
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onRefresh) { Text("Refresh") }
                    Button(
                        onClick = onSync,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                            ),
                    ) { Text("Sync now") }
                }
            }
            message?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun AgendaJobCard(job: WorkOrderSummary, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 1.dp,
        modifier =
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                .clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    job.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                SyncBadgeChip(job.syncBadge)
            }
            Spacer(modifier = Modifier.height(8.dp))
            StatusChip(job.status)
            Text(
                job.customerName,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                "${job.priority} · ${job.scheduledStartIso ?: "unscheduled"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun ConflictCard(
    conflict: ConflictView,
    onKeepLocal: () -> Unit,
    onTakeServer: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                "Never silent overwrite",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold,
            )
            Text(
                conflict.localSummary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                conflict.serverSummary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 10.dp),
            ) {
                Button(onClick = onKeepLocal) { Text("Keep local") }
                OutlinedButton(onClick = onTakeServer) { Text("Take server") }
            }
        }
    }
}

@Composable
private fun StatusChip(status: String) {
    val colors = statusColors(status)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(colors.second)
                .border(1.dp, colors.first.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Spacer(
            modifier =
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(colors.first),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            formatStatus(status),
            style = MaterialTheme.typography.labelLarge,
            color = colors.first,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun SyncBadgeChip(badge: SyncBadge) {
    if (badge == SyncBadge.NONE) return
    val (label, color) =
        when (badge) {
            SyncBadge.PENDING -> "Pending" to WarnAmber
            SyncBadge.SYNCING -> "Syncing" to Color(0xFF1565C0)
            SyncBadge.CONFLICT -> "Conflict" to MaterialTheme.colorScheme.error
            SyncBadge.FAILED -> "Failed" to Color(0xFF6A1B9A)
            SyncBadge.NONE -> return
        }
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        fontWeight = FontWeight.Bold,
    )
}

private fun formatStatus(status: String): String =
    status.replace('_', ' ').replaceFirstChar { it.uppercase() }

private fun statusColors(status: String): Pair<Color, Color> =
    when (status.lowercase()) {
        "draft" -> Color(0xFF4A5560) to Color(0xFFEEF1F4)
        "scheduled" -> Color(0xFF0B4F8A) to Color(0xFFE7F2FB)
        "en_route" -> Color(0xFF8A5200) to Color(0xFFFFF4E0)
        "in_progress" -> Color(0xFF0A5C6B) to Color(0xFFE4F6F8)
        "waiting_for_parts" -> Color(0xFF6B3A12) to Color(0xFFF7EBE3)
        "completed" -> Color(0xFF0B6E4F) to Color(0xFFE5F6EF)
        "cancelled" -> Color(0xFF6B727A) to Color(0xFFECEFF1)
        else -> Color(0xFF3D5A6C) to Color(0xFFE7EEF2)
    }

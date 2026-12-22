package com.nhom4.offlinefirst.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nhom4.offlinefirst.domain.model.SyncStatus
import com.nhom4.offlinefirst.domain.model.Task
import com.nhom4.offlinefirst.ui.theme.BlueprintColors

@Composable
fun TaskItemCard(
    task: Task,
    onToggleCompleted: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onResolveConflict: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (task.syncStatus == SyncStatus.CONFLICT) {
        BlueprintColors.ConflictRed
    } else {
        BlueprintColors.Border
    }

    Surface(
        modifier = modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(18.dp),
        color = BlueprintColors.Surface,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(
                    checked = task.isCompleted,
                    onCheckedChange = { onToggleCompleted() },
                    modifier = Modifier.size(24.dp).padding(top = 2.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (task.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = BlueprintColors.Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Chỉnh sửa",
                        tint = BlueprintColors.Muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Xóa",
                        tint = BlueprintColors.ConflictRed,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SyncStatusBadge(status = task.syncStatus)
                Spacer(Modifier.weight(1f))
                MetaPill(
                    text = "v${task.version}",
                    bg = Color(0xFFF1F5F9),
                    fg = BlueprintColors.Ink,
                    isMono = true,
                )
                MetaPill(
                    text = "Ưu tiên " + task.priority.labelVi.lowercase(),
                    bg = Color(0xFFF1F5F9),
                    fg = BlueprintColors.Muted,
                )
            }

            if (task.syncStatus == SyncStatus.CONFLICT && task.conflict != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = BlueprintColors.ConflictRedSoft,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Phát hiện xung đột phiên bản (Server v${task.conflict.serverVersion})",
                            style = MaterialTheme.typography.labelMedium,
                            color = BlueprintColors.ConflictRed,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = onResolveConflict,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BlueprintColors.ConflictRed,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text("Giải quyết xung đột")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncStatusBadge(status: SyncStatus) {
    val (bg, fg, icon) = when (status) {
        SyncStatus.SYNCED -> Triple(BlueprintColors.SyncedGreenSoft, BlueprintColors.SyncedGreen, Icons.Default.CloudDone)
        SyncStatus.PENDING_CREATE,
        SyncStatus.PENDING_UPDATE,
        SyncStatus.PENDING_DELETE -> Triple(BlueprintColors.PendingAmberSoft, BlueprintColors.PendingAmber, Icons.Default.CloudUpload)
        SyncStatus.CONFLICT,
        SyncStatus.SYNC_FAILED -> Triple(BlueprintColors.ConflictRedSoft, BlueprintColors.ConflictRed, Icons.Default.Warning)
    }
    Surface(shape = RoundedCornerShape(999.dp), color = bg) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = status.labelVi, color = fg, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun MetaPill(
    text: String,
    bg: Color,
    fg: Color,
    isMono: Boolean = false,
) {
    Surface(shape = RoundedCornerShape(999.dp), color = bg) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = if (isMono) FontFamily.Monospace else FontFamily.Default,
                fontWeight = FontWeight.Medium,
            ),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

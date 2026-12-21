package com.nhom4.offlinefirst.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nhom4.offlinefirst.domain.model.ConflictResolution
import com.nhom4.offlinefirst.domain.model.Task
import com.nhom4.offlinefirst.ui.theme.BlueprintColors

@Composable
fun ConflictResolutionDialog(
    task: Task,
    onResolve: (ConflictResolution) -> Unit,
    onDismiss: () -> Unit,
) {
    val server = task.conflict ?: return

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Giải quyết xung đột (HTTP 409)", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Dữ liệu trên thiết bị và Server đã thay đổi đồng thời. Chọn chiến lược hợp nhất:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BlueprintColors.Muted,
                )
                VersionCompareBox(
                    header = "Bản Local trên máy (base v${task.version})",
                    title = task.title,
                    description = task.description,
                    borderColor = BlueprintColors.PendingAmber,
                    bgColor = BlueprintColors.PendingAmberSoft,
                )
                VersionCompareBox(
                    header = "Bản mới nhất trên Server (v${server.serverVersion})",
                    title = server.serverTitle,
                    description = server.serverDescription,
                    borderColor = BlueprintColors.OfflineBlue,
                    bgColor = BlueprintColors.OfflineBlueSoft,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { onResolve(ConflictResolution.MERGE_BOTH) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = BlueprintColors.Teal),
                ) {
                    Text("Gộp cả hai phiên bản (Merge)")
                }
                OutlinedButton(
                    onClick = { onResolve(ConflictResolution.KEEP_LOCAL) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Giữ bản Local (Ghi đè Server)")
                }
                OutlinedButton(
                    onClick = { onResolve(ConflictResolution.KEEP_SERVER) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Lấy bản Server (Bỏ sửa Local)")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng")
            }
        },
    )
}

@Composable
private fun VersionCompareBox(
    header: String,
    title: String,
    description: String,
    borderColor: Color,
    bgColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(text = header, style = MaterialTheme.typography.labelMedium, color = borderColor)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            if (description.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = description, style = MaterialTheme.typography.bodyMedium, color = BlueprintColors.Muted)
            }
        }
    }
}

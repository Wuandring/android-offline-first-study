package com.nhom4.offlinefirst.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nhom4.offlinefirst.data.remote.ServerEndpointStore
import com.nhom4.offlinefirst.ui.theme.BlueprintColors
import kotlinx.coroutines.launch

@Composable
fun ServerSettingsDialog(
    currentUrl: String,
    onTestConnection: suspend (String) -> Result<String>,
    onSave: (String) -> Result<String>,
    onDismiss: () -> Unit,
) {
    var inputUrl by remember(currentUrl) { mutableStateOf(currentUrl) }
    var isTesting by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cấu hình Mock Server", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Đổi địa chỉ backend để demo trên điện thoại thật hoặc Emulator mà không cần build lại app:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BlueprintColors.Muted,
                )
                OutlinedTextField(
                    value = inputUrl,
                    onValueChange = {
                        inputUrl = it
                        statusMessage = null
                    },
                    label = { Text("Server URL") },
                    placeholder = { Text("http://192.168.1.10:3000/") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            inputUrl = ServerEndpointStore.USB_REVERSE_URL
                            statusMessage = null
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("USB", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            inputUrl = ServerEndpointStore.EMULATOR_URL
                            statusMessage = null
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Emulator", maxLines = 1)
                    }
                }
                Text(
                    text = "• Cắm cáp USB: chạy lệnh \"adb reverse tcp:3000 tcp:3000\" rồi chọn USB.\n• Qua Wi-Fi: nhập IP hiện trên console mock-server (cùng mạng Wi-Fi).",
                    style = MaterialTheme.typography.labelMedium,
                    color = BlueprintColors.Muted,
                )
                OutlinedButton(
                    onClick = {
                        isTesting = true
                        statusMessage = null
                        scope.launch {
                            val result = onTestConnection(inputUrl)
                            isTesting = false
                            result.onSuccess {
                                isError = false
                                statusMessage = it
                            }.onFailure { err ->
                                isError = true
                                statusMessage = "Lỗi: ${err.message ?: "Không thể kết nối"}"
                            }
                        }
                    },
                    enabled = !isTesting,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Text("Kiểm tra kết nối (/api/health)")
                    }
                }
                statusMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isError) BlueprintColors.ConflictRed else BlueprintColors.SyncedGreen,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = onSave(inputUrl)
                    result.onSuccess {
                        onDismiss()
                    }.onFailure { err ->
                        isError = true
                        statusMessage = err.message ?: "URL không hợp lệ"
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BlueprintColors.Indigo),
            ) {
                Text("Lưu & Đồng bộ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng")
            }
        },
    )
}

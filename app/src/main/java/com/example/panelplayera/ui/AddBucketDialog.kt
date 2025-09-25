package com.example.panelplayera.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.panelplayera.data.BucketInfo
import com.example.panelplayera.data.StorageProvider
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem

@Composable
fun AddBucketDialog(
    onDismiss: () -> Unit,
    onAddBucket: (BucketInfo) -> Unit,
    initialBucket: BucketInfo? = null
) {
    var bucketName by remember { mutableStateOf(initialBucket?.name ?: "") }
    var bucketId by remember { mutableStateOf(initialBucket?.bucketId ?: "") }
    var bucketNameB2 by remember { mutableStateOf(initialBucket?.bucketName ?: "") }
    var endpoint by remember { mutableStateOf(initialBucket?.endpoint ?: "f004.backblazeb2.com") }
    var applicationKeyId by remember { mutableStateOf(initialBucket?.applicationKeyId ?: "") }
    var applicationKey by remember { mutableStateOf(initialBucket?.applicationKey ?: "") }
    var provider by remember { mutableStateOf(initialBucket?.provider ?: StorageProvider.B2) }
    var nasHost by remember { mutableStateOf(initialBucket?.nasHost?.ifEmpty { "192.168.100.78" } ?: "192.168.100.78") }
    var nasPort by remember { mutableStateOf((initialBucket?.nasPort ?: 22).toString()) }
    var nasUser by remember { mutableStateOf(initialBucket?.nasUsername?.ifEmpty { "EstampadosSC" } ?: "EstampadosSC") }
    var nasPass by remember { mutableStateOf(initialBucket?.nasPassword?.ifEmpty { "NAS_Txt!2025" } ?: "NAS_Txt!2025") }
    var nasQC by remember { mutableStateOf(initialBucket?.nasQuickConnectId?.ifEmpty { "EstampadosSC" } ?: "EstampadosSC") }
    var nasBaseFolder by remember { mutableStateOf(initialBucket?.nasBaseFolder ?: "PlayeraCap/linea_1") }
    var nasRemoteDir by remember { mutableStateOf("") }
    var selectedLine by remember { mutableStateOf(nasBaseFolder.substringAfterLast('/', "linea_1")) }
    var lineMenuExpanded by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = "Agregar Fuente de Imágenes")
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Proveedor
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { provider = StorageProvider.B2 },
                        modifier = Modifier.weight(1f)
                    ) { Text((if (provider == StorageProvider.B2) "✓ " else "") + "Backblaze B2") }
                    Button(
                        onClick = { provider = StorageProvider.NAS },
                        modifier = Modifier.weight(1f)
                    ) { Text((if (provider == StorageProvider.NAS) "✓ " else "") + "Synology NAS") }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = bucketName,
                    onValueChange = { bucketName = it },
                    label = { Text("Nombre para mostrar") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                if (provider == StorageProvider.B2) {
                    OutlinedTextField(
                    value = bucketNameB2,
                    onValueChange = { bucketNameB2 = it },
                    label = { Text("Nombre del Bucket en B2") },
                    modifier = Modifier.fillMaxWidth()
                    )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                    OutlinedTextField(
                    value = bucketId,
                    onValueChange = { bucketId = it },
                    label = { Text("ID del Bucket") },
                    modifier = Modifier.fillMaxWidth()
                    )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                    OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text("Endpoint (ej: f004.backblazeb2.com)") },
                    modifier = Modifier.fillMaxWidth()
                    )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                    OutlinedTextField(
                    value = applicationKeyId,
                    onValueChange = { applicationKeyId = it },
                    label = { Text("Application Key ID") },
                    modifier = Modifier.fillMaxWidth()
                    )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                    OutlinedTextField(
                    value = applicationKey,
                    onValueChange = { applicationKey = it },
                    label = { Text("Application Key") },
                    modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = nasHost,
                        onValueChange = { nasHost = it },
                        label = { Text("NAS Host/IP (ej: 192.168.100.78)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = nasPort,
                        onValueChange = { nasPort = it.filter { c -> c.isDigit() }.ifEmpty { "22" } },
                        label = { Text("Puerto SFTP (22)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = nasUser,
                        onValueChange = { nasUser = it },
                        label = { Text("Usuario NAS") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = nasPass,
                        onValueChange = { nasPass = it },
                        label = { Text("Contraseña NAS") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = nasQC,
                        onValueChange = { nasQC = it },
                        label = { Text("QuickConnect ID (opcional)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Selector de línea de producción (linea_1 .. linea_10)
                    Box {
                        Button(onClick = { lineMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Línea de producción: $selectedLine")
                        }
                        DropdownMenu(expanded = lineMenuExpanded, onDismissRequest = { lineMenuExpanded = false }) {
                            (1..10).forEach { n ->
                                val label = "linea_" + n
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        selectedLine = label
                                        nasBaseFolder = "PlayeraCap/$label"
                                        lineMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Button(
                    onClick = {
                        val valid = if (provider == StorageProvider.B2) {
                            bucketName.isNotEmpty() && bucketId.isNotEmpty() && bucketNameB2.isNotEmpty() && applicationKeyId.isNotEmpty() && applicationKey.isNotEmpty()
                        } else {
                            bucketName.isNotEmpty() && nasHost.isNotEmpty() && nasUser.isNotEmpty() && nasPass.isNotEmpty() && nasBaseFolder.isNotEmpty()
                        }
                        
                        if (valid) {
                            val info = if (provider == StorageProvider.B2) {
                                BucketInfo(
                                    name = bucketName,
                                    bucketId = bucketId,
                                    bucketName = bucketNameB2,
                                    endpoint = endpoint,
                                    applicationKeyId = applicationKeyId,
                                    applicationKey = applicationKey,
                                    provider = StorageProvider.B2
                                )
                            } else {
                                BucketInfo(
                                    name = bucketName,
                                    bucketId = "nas",
                                    bucketName = "nas",
                                    endpoint = "sftp",
                                    provider = StorageProvider.NAS,
                                    nasHost = nasHost,
                                    nasPort = nasPort.toIntOrNull() ?: 22,
                                    nasUsername = nasUser,
                                    nasPassword = nasPass,
                                    nasQuickConnectId = nasQC,
                                    nasBaseFolder = nasBaseFolder,
                                    nasRemoteDir = ""
                                )
                            }
                            onAddBucket(info)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = true
                ) {
                    Text("Guardar")
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancelar")
                }
            }
        }
    }
} 
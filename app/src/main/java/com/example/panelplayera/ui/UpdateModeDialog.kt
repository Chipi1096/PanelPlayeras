package com.example.panelplayera.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.panelplayera.ui.UpdateMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateModeDialog(
    onDismiss: () -> Unit,
    currentMode: UpdateMode = UpdateMode.MANUAL,
    currentInterval: Long = 30000L,
    onModeSelected: (UpdateMode, Long) -> Unit
) {
    var selectedMode by remember { mutableStateOf(currentMode) }
    var intervalText by remember { mutableStateOf((currentInterval / 1000).toString()) }
    var showError by remember { mutableStateOf(false) }
    
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = "Configurar Actualización",
                    style = MaterialTheme.typography.headlineSmall
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Opciones de modo de actualización
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                ) {
                    // Opción Manual
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .selectable(
                                selected = selectedMode == UpdateMode.MANUAL,
                                onClick = { selectedMode = UpdateMode.MANUAL },
                                role = Role.RadioButton
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedMode == UpdateMode.MANUAL,
                            onClick = null // null porque la fila ya es seleccionable
                        )
                        Text(
                            text = "Manual (usar botón de recarga)",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                    }
                    
                    // Opción Automática
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .selectable(
                                selected = selectedMode == UpdateMode.AUTO,
                                onClick = { selectedMode = UpdateMode.AUTO },
                                role = Role.RadioButton
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedMode == UpdateMode.AUTO,
                            onClick = null
                        )
                        Text(
                            text = "Automático (actualizar periódicamente)",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                    }
                }
                
                // Campo para el intervalo (si está en modo automático)
                if (selectedMode == UpdateMode.AUTO) {
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Campo para el intervalo en segundos
                    OutlinedTextField(
                        value = intervalText,
                        onValueChange = { 
                            intervalText = it
                            // Validar que sea un número
                            showError = it.toIntOrNull() == null
                        },
                        label = { Text("Intervalo (segundos)") },
                        keyboardOptions = KeyboardOptions.Default.copy(
                            keyboardType = KeyboardType.Number
                        ),
                        isError = showError,
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    if (showError) {
                        Text(
                            text = "Por favor ingresa un número válido",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                    }
                    
                    Text(
                        text = "El intervalo mínimo recomendado es de 10 segundos",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp, start = 16.dp)
                    )
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Botones de acción
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss
                    ) {
                        Text("Cancelar")
                    }
                    
                    Spacer(modifier = Modifier.width(8.dp))
                    
                    Button(
                        onClick = {
                            val interval = if (selectedMode == UpdateMode.AUTO) {
                                (intervalText.toIntOrNull() ?: 30) * 1000L
                            } else {
                                30000L // Valor por defecto si está en modo manual
                            }
                            
                            onModeSelected(selectedMode, interval)
                            onDismiss()
                        },
                        enabled = !showError && (selectedMode == UpdateMode.MANUAL || intervalText.toIntOrNull() != null)
                    ) {
                        Text("Aceptar")
                    }
                }
            }
        }
    }
} 
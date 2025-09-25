package com.example.panelplayera.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

@Composable
fun ConfigScreen(
    initialBucketName: String,
    initialBucketId: String,
    initialEndpoint: String,
    onSaveConfig: (bucketName: String, bucketId: String, endpoint: String) -> Unit,
    onRestartApp: () -> Unit = {}
) {
    var bucketName by remember { mutableStateOf(initialBucketName) }
    var bucketId by remember { mutableStateOf(initialBucketId) }
    var endpoint by remember { mutableStateOf(initialEndpoint) }
    
    val configuration = LocalConfiguration.current
    val scrollState = rememberScrollState()
    
    if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        // Layout horizontal para orientación landscape
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(scrollState),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = "Configuración del Bucket B2")
                
                Spacer(modifier = Modifier.height(16.dp))
                
                OutlinedTextField(
                    value = bucketName,
                    onValueChange = { bucketName = it },
                    label = { Text("Nombre del Bucket") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                OutlinedTextField(
                    value = bucketId,
                    onValueChange = { bucketId = it },
                    label = { Text("ID del Bucket") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text("Endpoint (ej: f004.backblazeb2.com)") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Button(
                    onClick = { onSaveConfig(bucketName, bucketId, endpoint) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Guardar Configuración")
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Button(
                    onClick = onRestartApp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Reiniciar Aplicación")
                }
            }
        }
    } else {
        // Layout vertical para orientación portrait
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "Configuración del Bucket B2")
            
            Spacer(modifier = Modifier.height(16.dp))
            
            OutlinedTextField(
                value = bucketName,
                onValueChange = { bucketName = it },
                label = { Text("Nombre del Bucket") },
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
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Button(
                onClick = { onSaveConfig(bucketName, bucketId, endpoint) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Guardar Configuración")
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Button(
                onClick = onRestartApp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Reiniciar Aplicación")
            }
        }
    }
} 
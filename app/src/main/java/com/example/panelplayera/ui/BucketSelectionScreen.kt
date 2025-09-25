package com.example.panelplayera.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.panelplayera.data.BucketInfo
import com.example.panelplayera.data.StorageProvider

@Composable
fun BucketSelectionScreen(
    bucketList: List<BucketInfo>,
    onBucketSelected: (Int) -> Unit,
    onAddNewBucket: () -> Unit,
    onAddCustomBucket: (BucketInfo) -> Unit = {},
    onEditBucket: (Int, BucketInfo) -> Unit = { _, _ -> },
    onDeleteBucket: (Int) -> Unit = {}
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editIndex by remember { mutableStateOf(-1) }
    var showEditDialog by remember { mutableStateOf(false) }
    val configuration = LocalConfiguration.current
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
                Text(
                    text = "Selecciona una fuente",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                textAlign = TextAlign.Center
            )
            
            if (bucketList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay buckets configurados.\nAgrega uno nuevo para comenzar.",
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    itemsIndexed(bucketList) { index, bucket ->
                        BucketItem(
                            bucket = bucket,
                            onClick = { onBucketSelected(index) },
                            onEdit = {
                                editIndex = index
                                showEditDialog = true
                            },
                            onDelete = { onDeleteBucket(index) }
                        )
                    }
                }
            }
            
            // Fila con los botones de acción
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                // Botón para agregar bucket 
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Agregar Bucket",
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text("Agregar Bucket")
                }
            }
        }
    }
    
    // Diálogo para agregar un nuevo bucket
    if (showAddDialog) {
        AddBucketDialog(
            onDismiss = { showAddDialog = false },
            onAddBucket = { newBucket ->
                // Aquí manejamos la creación del nuevo bucket
                onAddCustomBucket(newBucket)
            }
        )
    }
    // Diálogo para editar bucket
    if (showEditDialog && editIndex in bucketList.indices) {
        AddBucketDialog(
            onDismiss = { showEditDialog = false },
            onAddBucket = { editedBucket ->
                onEditBucket(editIndex, editedBucket)
                showEditDialog = false
            },
            initialBucket = bucketList[editIndex]
        )
    }
}

@Composable
fun BucketItem(
    bucket: BucketInfo,
    onClick: () -> Unit,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clickable { onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFE6F7FF) // Color de fondo azul claro para las tarjetas
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = bucket.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color(0xFF0066CC) // Color de texto azul para el nombre
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = if (bucket.provider == StorageProvider.B2) "Proveedor: Backblaze B2 (Bucket: ${bucket.bucketName})" else "Proveedor: NAS (${bucket.nasBaseFolder})",
                    fontSize = 14.sp
                )
                
                Text(
                    text = if (bucket.provider == StorageProvider.B2) "Endpoint: ${bucket.endpoint}" else "Host: ${bucket.nasHost}:${bucket.nasPort}",
                    fontSize = 12.sp
                )
            }
            
            // Botón editar
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Editar bucket",
                    tint = Color(0xFF0066CC)
                )
            }
            // Botón eliminar
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Eliminar bucket",
                    tint = Color.Red
                )
            }
            Icon(
                imageVector = Icons.Default.ArrowForward,
                contentDescription = "Seleccionar",
                tint = Color(0xFF0066CC) // Color azul para el icono
            )
        }
    }
} 
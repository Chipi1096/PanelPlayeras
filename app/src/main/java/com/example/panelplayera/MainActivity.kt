package com.example.panelplayera

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.panelplayera.data.BucketInfo
import com.example.panelplayera.ui.B2ViewModel
import com.example.panelplayera.ui.BucketSelectionScreen
import com.example.panelplayera.ui.ConfigScreen
import com.example.panelplayera.ui.UpdateModeDialog
import com.example.panelplayera.ui.UpdateMode
import com.example.panelplayera.ui.theme.PANELPLAYERATheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.io.File

private const val TAG = "MainActivity"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        Log.d(TAG, "Iniciando MainActivity")
        
        setContent {
            PANELPLAYERATheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen()
                }
            }
        }
    }
    
    fun restartApp() {
        // Reiniciar la actividad
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        intent?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        finish()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val viewModel: B2ViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsState()
    var showConfig by remember { mutableStateOf(false) }
    var currentImageIndex by remember { mutableStateOf(0) }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(IntOffset.Zero) }
    val context = LocalContext.current
    
    // Estado para el diálogo de configuración de modo de actualización
    var showUpdateModeDialog by remember { mutableStateOf(false) }
    
    val scope = rememberCoroutineScope()
    
    // Forzar una carga inicial
    LaunchedEffect(key1 = Unit) {
        Log.d(TAG, "Lanzando carga inicial de imágenes")
        viewModel.loadLatestImagesManually()
    }
    
    // Efecto para rotación automática - DESACTIVADO
    // LaunchedEffect(Unit) {
    //     while (true) {
    //         delay(5000) // 5 segundos entre cada rotación
    //         if (uiState.images.isNotEmpty()) {
    //             currentImageIndex = (currentImageIndex + 1) % uiState.images.size
    //             // Reiniciar transformaciones
    //             scale = 1f
    //             offset = IntOffset.Zero
    //         }
    //     }
    // }
    
    Column(modifier = Modifier.fillMaxSize()) {
        // TopAppBar solo se muestra cuando se está visualizando imágenes
        if (!uiState.showBucketSelection && uiState.isConfigured) {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = uiState.selectedBucketName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Modo: ${if (uiState.updateMode == UpdateMode.MANUAL) "Manual" else "Auto (${uiState.autoUpdateInterval / 1000}s)"}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.showBucketSelectionScreen() }) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Volver a selección de buckets"
                        )
                    }
                },
                actions = {
                    // Botón para configurar el modo de actualización
                    IconButton(onClick = { showUpdateModeDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Configurar modo de actualización"
                        )
                    }
                    
                    // Botón para navegar a la imagen anterior (solo en modo manual)
                    IconButton(
                        onClick = { 
                            if (currentImageIndex > 0) {
                                currentImageIndex--
                                // Reiniciar transformaciones
                                scale = 1f
                                offset = IntOffset.Zero
                            }
                        },
                        enabled = currentImageIndex > 0 && uiState.updateMode == UpdateMode.MANUAL
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Imagen anterior",
                            tint = if (currentImageIndex > 0 && uiState.updateMode == UpdateMode.MANUAL) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        )
                    }
                    
                    // Botón para navegar a la siguiente imagen (solo en modo manual)
                    IconButton(
                        onClick = { 
                            if (currentImageIndex < uiState.images.size - 1) {
                                currentImageIndex++
                                // Reiniciar transformaciones
                                scale = 1f
                                offset = IntOffset.Zero
                            }
                        },
                        enabled = currentImageIndex < uiState.images.size - 1 && uiState.updateMode == UpdateMode.MANUAL
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowForward,
                            contentDescription = "Siguiente imagen",
                            tint = if (currentImageIndex < uiState.images.size - 1 && uiState.updateMode == UpdateMode.MANUAL) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        )
                    }
                    
                    // Botón para recargar imágenes
                    IconButton(onClick = { 
                        scope.launch {
                            // Primero reiniciamos el índice antes de solicitar nuevas imágenes
                            currentImageIndex = 0
                            scale = 1f
                            offset = IntOffset.Zero
                            
                            // Mostramos un mensaje de debug
                            Log.d(TAG, "Iniciando recarga manual de imágenes. Se reiniciará el caché para obtener nuevas imágenes")
                            
                            // Recargar imágenes - se fuerza la descarga de imágenes nuevas sin usar caché
                            // Esto incluye una re-autenticación que limpia completamente la caché
                            viewModel.loadLatestImagesManually()
                            
                            Log.d(TAG, "Botón de recarga presionado: índice actual = $currentImageIndex")
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Recargar imágenes"
                        )
                    }
                }
            )
        }
        
        // Contenido principal
        Box(modifier = Modifier.weight(1f)) {
            when {
                uiState.showBucketSelection -> {
                    BucketSelectionScreen(
                        bucketList = uiState.bucketList,
                        onBucketSelected = { index -> viewModel.selectBucket(index) },
                        onAddNewBucket = { showConfig = true },
                        onAddCustomBucket = { bucket -> viewModel.addNewBucket(bucket) },
                        onEditBucket = { index, editedBucket -> viewModel.editBucket(index, editedBucket) },
                        onDeleteBucket = { index -> viewModel.deleteBucket(index) }
                    )
                }
                showConfig || !uiState.isConfigured -> {
                    ConfigScreen(
                        initialBucketName = uiState.bucketName,
                        initialBucketId = uiState.bucketId,
                        initialEndpoint = uiState.endpoint,
                        onSaveConfig = { bucketName, bucketId, endpoint ->
                            viewModel.saveConfiguration(bucketName, bucketId, endpoint)
                            showConfig = false
                        },
                        onRestartApp = { (context as MainActivity).restartApp() }
                    )
                }
                else -> {
                    // Añadir un LaunchedEffect para detectar cambios en las imágenes y reiniciar el índice
                    LaunchedEffect(uiState.images) {
                        if (uiState.images.isNotEmpty()) {
                            Log.d(TAG, "Nuevas imágenes cargadas, reiniciando índice")
                            currentImageIndex = 0
                            scale = 1f
                            offset = IntOffset.Zero
                        }
                    }
                    
                    // Determinar el índice de la imagen a mostrar
                    val imageIndexToShow = if (uiState.updateMode == UpdateMode.AUTO) {
                        // En modo automático, mostrar la primera imagen (más reciente)
                        0
                    } else {
                        currentImageIndex
                    }
                    
                    BackblazeImageViewer(
                        viewModel = viewModel,
                        currentIndex = imageIndexToShow,
                        onIndexChange = { newIndex -> 
                            currentImageIndex = newIndex
                            // Reiniciar transformaciones
                            scale = 1f
                            offset = IntOffset.Zero
                        }
                    )
                }
            }
        }
    }
    
    // Diálogo de configuración del modo de actualización
    if (showUpdateModeDialog) {
        UpdateModeDialog(
            onDismiss = { showUpdateModeDialog = false },
            currentMode = uiState.updateMode,
            currentInterval = uiState.autoUpdateInterval,
            onModeSelected = { mode, interval ->
                viewModel.setUpdateMode(mode, interval)
                Log.d(TAG, "Modo de actualización cambiado a: $mode, intervalo: $interval")
            }
        )
    }
}

@Composable
fun BackblazeImageViewer(
    modifier: Modifier = Modifier,
    viewModel: B2ViewModel,
    currentIndex: Int,
    onIndexChange: (Int) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(IntOffset.Zero) }
    var lastTapTime by remember { mutableStateOf(0L) }
    var showReloadMessage by remember { mutableStateOf(false) }
    
    // Registrar cuando cambia el índice para depuración
    LaunchedEffect(currentIndex) {
        Log.d(TAG, "BackblazeImageViewer: Índice cambiado a $currentIndex")
    }
    
    // Efecto para mostrar el mensaje de recarga completada
    LaunchedEffect(uiState.images) {
        if (uiState.images.isNotEmpty()) {
            showReloadMessage = true
            delay(3000) // Mostrar el mensaje por 3 segundos
            showReloadMessage = false
        }
    }
    
    // Determinar el contentScale basado en la orientación
    val contentScale = when (configuration.orientation) {
        Configuration.ORIENTATION_LANDSCAPE -> ContentScale.Fit
        else -> ContentScale.Inside
    }
    
    // Efecto para rotación automática - DESACTIVADO
    // LaunchedEffect(Unit) {
    //     while (true) {
    //         delay(5000) // 5 segundos entre cada rotación
    //         if (uiState.images.isNotEmpty()) {
    //             currentImageIndex = (currentImageIndex + 1) % uiState.images.size
    //             // Reiniciar transformaciones
    //             scale = 1f
    //             offset = IntOffset.Zero
    //         }
    //     }
    // }
    
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        when {
            uiState.isLoading -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Cargando imágenes...",
                        color = Color.White
                    )
                }
            }
            uiState.error != null -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = uiState.error!!,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    Button(onClick = { viewModel.loadLatestImagesManually() }) {
                        Text("Reintentar")
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Bucket: ${uiState.bucketName}\nEndpoint: ${uiState.endpoint}",
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }
            uiState.images.isEmpty() -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "No hay imágenes disponibles",
                        modifier = Modifier.padding(bottom = 16.dp),
                        color = Color.White
                    )
                    Button(onClick = { viewModel.loadLatestImagesManually() }) {
                        Text("Recargar")
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Asegúrate de que haya imágenes en el bucket\n" +
                               "Bucket: ${uiState.bucketName}\n" +
                               "Endpoint: ${uiState.endpoint}",
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
            }
            else -> {
                val currentImage = uiState.images[currentIndex]
                val isLocalImage = currentImage.imageUrl.startsWith("file://")
                
                Log.d(TAG, "Mostrando imagen: ${currentImage.fileName}, URL: ${currentImage.imageUrl}, ¿Es local? $isLocalImage")
                
                // Para imágenes locales, usar un URI de archivo
                val imageUri = if (isLocalImage) {
                    val filePath = currentImage.imageUrl.substring("file://".length)
                    Log.d(TAG, "Ruta del archivo local: $filePath")
                    android.net.Uri.parse("file://$filePath")
                } else {
                    null
                }
                
                // Función para calcular los límites de desplazamiento basados en la escala actual
                fun calculateOffsetBounds(scale: Float, size: IntSize): Pair<IntOffset, IntOffset> {
                    val maxOffsetX = ((scale - 1) * size.width / 2).toInt()
                    val maxOffsetY = ((scale - 1) * size.height / 2).toInt()
                    return Pair(
                        IntOffset(x = -maxOffsetX, y = -maxOffsetY),
                        IntOffset(x = maxOffsetX, y = maxOffsetY)
                    )
                }
                
                SubcomposeAsyncImage(
                    model = if (isLocalImage && imageUri != null) {
                        ImageRequest.Builder(context)
                            .data(imageUri)
                            .crossfade(true)
                            .allowHardware(true)
                            .memoryCachePolicy(coil.request.CachePolicy.ENABLED)
                            .diskCachePolicy(coil.request.CachePolicy.ENABLED)
                            .build()
                    } else {
                        ImageRequest.Builder(context)
                            .data(currentImage.imageUrl)
                            .crossfade(true)
                            .allowHardware(true)
                            .memoryCachePolicy(coil.request.CachePolicy.ENABLED)
                            .diskCachePolicy(coil.request.CachePolicy.ENABLED)
                            .size(coil.size.Size.ORIGINAL)
                            .build()
                    },
                    contentDescription = "Imagen ${currentIndex + 1}",
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x.toFloat(),
                            translationY = offset.y.toFloat()
                        )
                        .pointerInput(Unit) {
                            detectTransformGestures { centroid, pan, zoom, gestureRotation ->
                                // Solo permitir zoom, no rotación
                                val newScale = (scale * zoom).coerceIn(1f, 3f)
                                
                                // Si la escala cambia, ajustar el offset para mantener el punto de zoom centrado
                                if (newScale != scale) {
                                    val focusX = centroid.x - size.width / 2
                                    val focusY = centroid.y - size.height / 2
                                    
                                    // Calcular el nuevo offset basado en el punto de enfoque
                                    val newOffsetX = offset.x + (focusX * (1 - zoom)).toInt()
                                    val newOffsetY = offset.y + (focusY * (1 - zoom)).toInt()
                                    
                                    // Calcular los límites de desplazamiento
                                    val (minOffset, maxOffset) = calculateOffsetBounds(newScale, size)
                                    
                                    // Aplicar los límites
                                    offset = IntOffset(
                                        x = newOffsetX.coerceIn(minOffset.x, maxOffset.x),
                                        y = newOffsetY.coerceIn(minOffset.y, maxOffset.y)
                                    )
                                    
                                    scale = newScale
                                } else {
                                    // Si solo hay desplazamiento, aplicar los límites
                                    val (minOffset, maxOffset) = calculateOffsetBounds(scale, size)
                                    val newOffsetX = offset.x + pan.x.roundToInt()
                                    val newOffsetY = offset.y + pan.y.roundToInt()
                                    
                                    offset = IntOffset(
                                        x = newOffsetX.coerceIn(minOffset.x, maxOffset.x),
                                        y = newOffsetY.coerceIn(minOffset.y, maxOffset.y)
                                    )
                                }
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = { tapOffset ->
                                    // Doble toque: alternar entre zoom normal y zoom completo
                                    if (scale > 1.1f) {
                                        // Si está ampliado, volver a la escala normal
                                        scale = 1f
                                        offset = IntOffset.Zero
                                    } else {
                                        // Si está en escala normal, ampliar al punto tocado
                                        val focusX = tapOffset.x - size.width / 2
                                        val focusY = tapOffset.y - size.height / 2
                                        
                                        scale = 2f
                                        
                                        // Calcular el nuevo offset para centrar en el punto tocado
                                        val newOffsetX = (-focusX * 2f).roundToInt()
                                        val newOffsetY = (-focusY * 2f).roundToInt()
                                        
                                        // Calcular los límites de desplazamiento
                                        val (minOffset, maxOffset) = calculateOffsetBounds(scale, size)
                                        
                                        // Aplicar los límites
                                        offset = IntOffset(
                                            x = newOffsetX.coerceIn(minOffset.x, maxOffset.x),
                                            y = newOffsetY.coerceIn(minOffset.y, maxOffset.y)
                                        )
                                    }
                                },
                                onTap = { tapOffset ->
                                    // Detectar doble toque manualmente
                                    val currentTime = System.currentTimeMillis()
                                    if (currentTime - lastTapTime < 300) {
                                        // Es un doble toque
                                        if (scale > 1.1f) {
                                            // Si está ampliado, volver a la escala normal
                                            scale = 1f
                                            offset = IntOffset.Zero
                                        } else {
                                            // Si está en escala normal, ampliar al punto tocado
                                            val focusX = tapOffset.x - size.width / 2
                                            val focusY = tapOffset.y - size.height / 2
                                            
                                            scale = 2f
                                            
                                            // Calcular el nuevo offset para centrar en el punto tocado
                                            val newOffsetX = (-focusX * 2f).roundToInt()
                                            val newOffsetY = (-focusY * 2f).roundToInt()
                                            
                                            // Calcular los límites de desplazamiento
                                            val (minOffset, maxOffset) = calculateOffsetBounds(scale, size)
                                            
                                            // Aplicar los límites
                                            offset = IntOffset(
                                                x = newOffsetX.coerceIn(minOffset.x, maxOffset.x),
                                                y = newOffsetY.coerceIn(minOffset.y, maxOffset.y)
                                            )
                                        }
                                    }
                                    lastTapTime = currentTime
                                }
                            )
                        },
                    contentScale = contentScale,
                    loading = {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    },
                    error = {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = "Error al cargar la imagen",
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "URL: ${currentImage.imageUrl}",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 12.sp
                            )
                        }
                    }
                )
                
                // Indicador de navegación
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "${currentIndex + 1}/${uiState.images.size} imágenes",
                        color = Color.White,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.5f), shape = MaterialTheme.shapes.small)
                            .padding(8.dp)
                    )
                }
                
                // Mensaje de recarga completada
                AnimatedVisibility(
                    visible = showReloadMessage,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 16.dp)
                            .background(
                                color = Color.Black.copy(alpha = 0.7f),
                                shape = MaterialTheme.shapes.small
                            )
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Imágenes actualizadas",
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
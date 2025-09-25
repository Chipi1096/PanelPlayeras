package com.example.panelplayera.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.panelplayera.PanelPlayeraApp
import com.example.panelplayera.data.AppPreferences
import com.example.panelplayera.data.B2File
import com.example.panelplayera.data.B2Repository
import com.example.panelplayera.data.BucketInfo
import com.example.panelplayera.data.LocalBucketRepository
import com.example.panelplayera.data.B2NativeHelper
import com.example.panelplayera.data.StorageProvider
import com.example.panelplayera.data.SynologyNasHelper
import com.example.panelplayera.ui.UpdateMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineExceptionHandler
import com.example.panelplayera.data.AppConfig

class B2ViewModel(application: Application) : AndroidViewModel(application) {
    
    private val TAG = "B2ViewModel"
    private val app = application as PanelPlayeraApp
    private val preferences = app.appPreferences
    private val bucketManager = app.bucketManager
    private var repository = B2Repository(preferences)
    private var localRepository = LocalBucketRepository(application)
    private val b2Helper = B2NativeHelper()
    private val nasHelper = SynologyNasHelper()
    
    // Mutex para prevenir múltiples conexiones SFTP/B2 simultáneas
    private val loadImagesMutex = Mutex()
    
    // Handler para manejar excepciones no capturadas
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "Excepción no capturada en corrutina: ${throwable.message}")
        if (throwable !is CancellationException) {
            _uiState.update { it.copy(
                isLoading = false,
                errorMessage = "Error interno: ${throwable.message}"
            )}
        }
    }
    
    // Supervisor job para manejar errores de corrutinas
    private val supervisorJob = SupervisorJob()
    
    private val _uiState = MutableStateFlow(B2ViewState())
    val uiState: StateFlow<B2ViewState> = _uiState
    
    private var currentIndex = 0
    private var isPolling = false
    private var isShowingSlideshow = false
    private var imageList = mutableListOf<B2File>()
    
    // Variables para controlar el modo de actualización
    private var updateMode = UpdateMode.MANUAL // Por defecto es manual
    private var autoUpdateInterval = 30000L // 30 segundos por defecto
    
    private var pollingJob: Job? = null
    private var slideshowJob: Job? = null
    private var autoUpdateJob: Job? = null
    
    // Contador de reintentos para operaciones fallidas
    private var retryCount = 0
    private val maxRetries = AppConfig.MAX_RETRY_ATTEMPTS
    
    // Control de memoria
    private val maxImagesInMemory = AppConfig.MAX_IMAGES_IN_MEMORY
    
    init {
        Log.d(TAG, "Inicializando ViewModel")
        // Leer modo de actualización y el intervalo desde preferencias
        updateMode = when (preferences.updateMode) {
            "AUTO" -> UpdateMode.AUTO
            else -> UpdateMode.MANUAL
        }
        autoUpdateInterval = preferences.autoUpdateInterval
        _uiState.update { it.copy(updateMode = updateMode, autoUpdateInterval = autoUpdateInterval) }
        loadBucketList()
        
        // Si ya hay un bucket seleccionado, cargarlo
        if (bucketManager.hasSelectedBucket) {
            Log.d(TAG, "Hay un bucket seleccionado: ${bucketManager.selectedBucketIndex}")
            selectBucket(bucketManager.selectedBucketIndex)
        } else if (bucketManager.bucketList.isNotEmpty()) {
            // Si hay buckets disponibles pero ninguno seleccionado, seleccionar el primero
            Log.d(TAG, "Seleccionando el primer bucket automáticamente")
            selectBucket(0)
        } else {
            // No hay bucket seleccionado, mostrar pantalla de selección
            Log.d(TAG, "No hay buckets, mostrando pantalla de selección")
            _uiState.update { it.copy(
                showBucketSelection = true,
                bucketList = bucketManager.bucketList
            )}
        }
    }
    
    fun loadBucketList() {
        Log.d(TAG, "Cargando lista de buckets. Total: ${bucketManager.bucketList.size}")
        _uiState.update { it.copy(
            bucketList = bucketManager.bucketList,
            showBucketSelection = bucketManager.bucketList.isEmpty() || !bucketManager.hasSelectedBucket
        )}
    }
    
    /**
     * Método para forzar la recarga de la lista de buckets
     * y actualizar la interfaz de usuario
     */
    fun refreshBucketList() {
        Log.d(TAG, "Refrescando lista de buckets")
        
        // Obtener de nuevo la lista de buckets desde el gestor
        val buckets = bucketManager.bucketList
        
        // Actualizar el estado
        _uiState.update { it.copy(
            bucketList = buckets,
            isLoading = false
        )}
        
        Log.d(TAG, "Lista de buckets actualizada: ${buckets.size} buckets disponibles")
        
        // Si hay un bucket seleccionado actualmente, actualizar sus datos
        if (bucketManager.hasSelectedBucket) {
            val selectedBucket = bucketManager.selectedBucket
            Log.d(TAG, "Bucket seleccionado actualizado: ${selectedBucket?.name}")
        }
    }
    
    fun selectBucket(index: Int) {
        Log.d(TAG, "Seleccionando bucket en índice $index")
        if (index < 0 || index >= bucketManager.bucketList.size) {
            Log.e(TAG, "Índice de bucket inválido: $index")
            return
        }
        
        // Cancelar cualquier trabajo anterior de forma segura
        try {
            stopPolling()
            stopAutoUpdate()
            // Cancelar también cualquier operación de carga de imágenes en curso
            loadImagesMutex.tryLock()?.let { 
                loadImagesMutex.unlock() 
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error deteniendo trabajos anteriores: ${e.message}")
        }
        
        // Guardar la selección
        bucketManager.selectedBucketIndex = index
        val selectedBucket = bucketManager.bucketList[index]
        Log.d(TAG, "Bucket seleccionado: ${selectedBucket.name}, Provider: ${selectedBucket.provider}")
        
        try {
            // Actualizar las preferencias con la información del bucket
            preferences.bucketName = selectedBucket.bucketName
            preferences.bucketId = selectedBucket.bucketId
            preferences.endpoint = selectedBucket.endpoint
            
            // Actualizar credenciales si existen (solo para B2)
            if (selectedBucket.provider == StorageProvider.B2) {
                if (selectedBucket.applicationKeyId.isNotEmpty()) {
                    preferences.applicationKeyId = selectedBucket.applicationKeyId
                }
                if (selectedBucket.applicationKey.isNotEmpty()) {
                    preferences.applicationKey = selectedBucket.applicationKey
                }
            }
            
            // Limpiar lista de imágenes anterior para evitar inconsistencias
            imageList.clear()
            currentIndex = 0
            
            // Actualizar el estado de forma atómica
            _uiState.update { currentState ->
                currentState.copy(
                    isConfigured = true,
                    showBucketSelection = false,
                    bucketName = selectedBucket.bucketName,
                    bucketId = selectedBucket.bucketId,
                    endpoint = selectedBucket.endpoint,
                    selectedBucketName = selectedBucket.name,
                    images = emptyList(),
                    currentImage = null,
                    isLoading = true,
                    errorMessage = "" // Limpiar errores anteriores
                )
            }
            
            // Delay pequeño para evitar race conditions
            viewModelScope.launch(exceptionHandler) {
                kotlinx.coroutines.delay(100)
                
                // Iniciar carga de imágenes de forma controlada
                startImagesPolling()
                
                // Si el modo de actualización es automático, iniciar la actualización automática
                if (updateMode == UpdateMode.AUTO) {
                    startAutoUpdate()
                }
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Error al seleccionar bucket: ${e.message}")
            _uiState.update { it.copy(
                isLoading = false,
                errorMessage = "Error al cambiar línea: ${e.message}"
            )}
        }
    }
    
    fun showBucketSelectionScreen() {
        Log.d(TAG, "Mostrando pantalla de selección de buckets")
        
        // Detener actualización automática mientras se muestra la selección de buckets
        stopAutoUpdate()
        
        _uiState.update { it.copy(
            showBucketSelection = true
        )}
    }
    
    fun addNewBucket(bucket: BucketInfo) {
        Log.d(TAG, "Añadiendo nuevo bucket: ${bucket.name}")
        bucketManager.addOrUpdateBucket(bucket)
        loadBucketList()
        
        // Seleccionar automáticamente el bucket recién agregado
        val newIndex = bucketManager.bucketList.indexOfFirst { 
            it.bucketId == bucket.bucketId && it.bucketName == bucket.bucketName 
        }
        if (newIndex >= 0) {
            Log.d(TAG, "Seleccionando el nuevo bucket en índice $newIndex")
            selectBucket(newIndex)
        }
    }
    
    fun startImagesPolling() {
        // ELIMINAMOS EL POLLING AUTOMÁTICO COMPLETAMENTE
        // Solo cargaremos imágenes manualmente para minimizar transacciones
        
        Log.d(TAG, "Polling automático desactivado para minimizar transacciones")
        
        // En lugar de polling, cargamos las imágenes una sola vez
        viewModelScope.launch(exceptionHandler) {
            loadLatestImagesManually()
        }
    }
    
    private fun stopPolling() {
        if (isPolling) {
            Log.d(TAG, "Deteniendo polling")
        }
        isPolling = false
        isShowingSlideshow = false
        pollingJob?.cancel()
        slideshowJob?.cancel()
    }
    
    private fun startImageSlideshow() {
        if (isShowingSlideshow) {
            Log.d(TAG, "El slideshow ya está activo")
            return
        }
        isShowingSlideshow = true
        Log.d(TAG, "Iniciando slideshow de imágenes")
        
        // Cancelar el trabajo anterior si existe
        slideshowJob?.cancel()
        
        slideshowJob = viewModelScope.launch(exceptionHandler) {
            while (isShowingSlideshow) {
                updateCurrentImage()
                delay(preferences.displayDuration)
            }
        }
    }
    
    fun saveConfiguration(bucketName: String, bucketId: String, endpoint: String) {
        Log.d(TAG, "Guardando configuración: Bucket: $bucketName, ID: $bucketId, Endpoint: $endpoint")
        preferences.bucketName = bucketName
        preferences.bucketId = bucketId
        preferences.endpoint = endpoint
        
        _uiState.update { it.copy(
            isConfigured = true,
            bucketName = bucketName,
            bucketId = bucketId,
            endpoint = endpoint
        ) }
        
        // Crear y guardar un nuevo bucket
        val newBucket = BucketInfo(
            name = "Bucket Personalizado",
            bucketId = bucketId,
            bucketName = bucketName,
            endpoint = endpoint
        )
        addNewBucket(newBucket)
    }
    
    // Método para recargar imágenes manualmente
    fun loadLatestImagesManually() {
        viewModelScope.launch(exceptionHandler) {
            // Usar mutex para evitar múltiples conexiones simultáneas
            if (!loadImagesMutex.tryLock()) {
                Log.d(TAG, "Operación de carga ya en progreso, saltando...")
                return@launch
            }
            
            try {
                _uiState.update { it.copy(isLoading = true, errorMessage = "") }
                
                // Verificar las credenciales primero
                val bucketName = preferences.bucketName.trim()
                val bucketId = preferences.bucketId.trim()
                val endpoint = preferences.endpoint.trim()
                val applicationKeyId = preferences.applicationKeyId.trim()
                val applicationKey = preferences.applicationKey.trim()
                
                // Loguear la configuración para depuración
                Log.d(TAG, "Configuración actual: ")
                Log.d(TAG, "- Bucket Name: $bucketName")
                Log.d(TAG, "- Bucket ID: $bucketId")
                Log.d(TAG, "- Endpoint: $endpoint")
                Log.d(TAG, "- Application Key ID: ${applicationKeyId.take(minOf(8, applicationKeyId.length))}...")
                
                // Verificar credenciales según el proveedor
                val selected = app.bucketManager.selectedBucket
                if (selected?.provider == StorageProvider.NAS) {
                    // Para NAS, validar credenciales NAS
                    if (selected.nasHost.isBlank() || selected.nasUsername.isBlank() || selected.nasPassword.isBlank()) {
                        _uiState.update { it.copy(
                            isLoading = false,
                            errorMessage = "Error: Credenciales NAS incompletas (host, usuario, contraseña)"
                        )}
                        return@launch
                    }
                } else {
                    // Para B2, validar credenciales B2
                    if (bucketName.isBlank() || bucketId.isBlank()) {
                        _uiState.update { it.copy(
                            isLoading = false,
                            errorMessage = "Error: El nombre o ID del bucket está vacío"
                        )}
                        return@launch
                    }
                    
                    if (applicationKeyId.isBlank() || applicationKey.isBlank()) {
                        _uiState.update { it.copy(
                            isLoading = false,
                            errorMessage = "Error: Las credenciales de aplicación están vacías"
                        )}
                        return@launch
                    }
                }
                
                // Verificar bucket local (usado también como caché para NAS)
                val localBucketDir = File(getApplication<Application>().getExternalFilesDir(null), bucketName)
                if (!localBucketDir.exists()) {
                    Log.d(TAG, "Creando directorio para bucket: ${localBucketDir.absolutePath}")
                    localBucketDir.mkdirs()
                }
                
                // Resetear índice y limpiar lista de imágenes
                currentIndex = 0
                imageList.clear()
                
                // Generar un ID de solicitud único para evitar problemas de caché
                val requestId = System.currentTimeMillis().toString()
                
                withContext(Dispatchers.IO) {
                    val finalImages = if (selected?.provider == StorageProvider.NAS) {
                        Log.d(TAG, "=== ACTUALIZANDO IMÁGENES NAS ===")
                        Log.d(TAG, "Hora actual: ${java.util.Date()}")
                        
                        // Usar la ruta raíz para búsqueda recursiva
                        val effectiveRemoteDir = "/home/homes/${selected.nasUsername}/${selected.nasBaseFolder}"
                        Log.d(TAG, "Buscando recursivamente desde: $effectiveRemoteDir")
                        
                        // Limpiar caché local antes de buscar nuevas imágenes
                        if (localBucketDir.exists()) {
                            Log.d(TAG, "Limpiando caché local para forzar actualización...")
                            localBucketDir.listFiles()?.forEach { file ->
                                if (file.isFile) {
                                    file.delete()
                                    Log.d(TAG, "Archivo de caché eliminado: ${file.name}")
                                }
                            }
                        }
                        
                        // TEMPORAL: Deshabilitar búsqueda optimizada para debug
                        Log.d(TAG, "Usando búsqueda completa para debug (no optimizada)")
                        val images = nasHelper.listImages(
                            host = selected.nasHost.ifBlank { preferences.endpoint },
                            port = selected.nasPort,
                            username = selected.nasUsername,
                            password = selected.nasPassword,
                            remoteDir = effectiveRemoteDir,
                            maxImages = 10,
                            localCacheDir = localBucketDir,
                            useOptimizedSearch = false // TEMPORAL: Deshabilitar optimización para debug
                        )
                        
                        Log.d(TAG, "=== IMÁGENES OBTENIDAS DE NAS ===")
                        Log.d(TAG, "Total de imágenes: ${images.size}")
                        images.forEachIndexed { index, img ->
                            val date = java.util.Date(img.uploadTimestamp)
                            Log.d(TAG, "Imagen #${index + 1}: ${img.fileName} - Fecha: $date")
                        }
                        Log.d(TAG, "=== FIN IMÁGENES NAS ===")
                        
                        images
                    } else {
                        // Forzar re-autenticación primero para limpiar cualquier caché o token expirado
                        Log.d(TAG, "Forzando re-autenticación antes de obtener imágenes B2")
                        b2Helper.forceReauthenticate(applicationKeyId, applicationKey)
                        // Intentar obtener imágenes con método principal - SIEMPRE forzar refresco
                        Log.d(TAG, "Obteniendo imágenes B2 con forceRefresh=true para asegurar contenido actualizado")
                        // Para B2, filtrar por prefijo de carpeta si aplica (ejemplo ProduccionPlayeras/images/)
                        val images = b2Helper.getImagesFromBucket(
                            bucketId = bucketId,
                            applicationKeyId = applicationKeyId,
                            applicationKey = applicationKey,
                            maxImages = 10,
                            forceRefresh = true,
                            bucketName = bucketName
                        )
                        if (images.isEmpty()) {
                            Log.d(TAG, "No se encontraron imágenes con el método principal, intentando con fallback")
                            b2Helper.getImagesUsingFallback(
                                bucketId = bucketId,
                                applicationKeyId = applicationKeyId,
                                applicationKey = applicationKey,
                                bucketName = bucketName,
                                maxImages = 10
                            )
                        } else images
                    }
                    
                    // Registrar información de las imágenes encontradas
                    if (finalImages.isNotEmpty()) {
                        Log.d(TAG, "Imágenes recuperadas correctamente: ${finalImages.size}")
                        
                        // Mostrar información detallada de las imágenes encontradas
                        for (i in finalImages.indices) {
                            val img = finalImages[i]
                            Log.d(TAG, "Imagen #${i+1}: ${img.fileName}, Subida: ${Date(img.uploadTimestamp)}")
                        }
                        
                        // Actualizar la lista y la UI con límite de memoria optimizado
                        withContext(Dispatchers.Main) {
                            // Limpiar lista anterior para liberar memoria
                            imageList.clear()
                            System.gc() // Sugerir garbage collection
                            
                            // Limitar a máximo 15 imágenes para evitar problemas de memoria
                            val limitedImages = finalImages.take(maxImagesInMemory)
                            imageList.addAll(limitedImages)
                            
                            if (imageList.isNotEmpty()) {
                                currentIndex = 0
                                _uiState.update { it.copy(
                                    isLoading = false,
                                    errorMessage = "",
                                    images = imageList,
                                    currentImage = imageList.firstOrNull(),
                                    totalImages = imageList.size,
                                    currentImageIndex = 0
                                )}
                                
                                Log.d(TAG, "UI actualizada con ${imageList.size} nuevas imágenes")
                                
                                // Log detallado de las imágenes en la UI
                                Log.d(TAG, "=== IMÁGENES EN UI ===")
                                imageList.forEachIndexed { index, img ->
                                    val date = java.util.Date(img.uploadTimestamp)
                                    Log.d(TAG, "UI #${index + 1}: ${img.fileName} - Fecha: $date")
                                }
                                Log.d(TAG, "=== FIN IMÁGENES UI ===")
                                
                                // Resetear contador de reintentos en caso de éxito
                                retryCount = 0
                            } else {
                                _uiState.update { it.copy(
                                    isLoading = false,
                                    errorMessage = "No se encontraron imágenes en este bucket"
                                )}
                            }
                        }
                    } else {
                        Log.e(TAG, "No se pudo obtener ninguna imagen después de intentar todos los métodos")
                        withContext(Dispatchers.Main) {
                            _uiState.update { it.copy(
                                isLoading = false,
                                errorMessage = "No se pudieron obtener imágenes del bucket: $bucketName"
                            )}
                        }
                    }
                }
                            } catch (e: CancellationException) {
                    Log.d(TAG, "Operación de carga cancelada")
                    // No actualizar UI si fue cancelada
                } catch (e: Exception) {
                    Log.e(TAG, "Error al cargar imágenes: ${e.message}")
                    Log.e(TAG, "Stack trace: ${e.stackTraceToString()}")
                    
                    // Incrementar contador de reintentos
                    retryCount++
                    
                    val errorMessage = if (retryCount >= maxRetries) {
                        "Error persistente al cargar imágenes después de ${maxRetries} intentos: ${e.message}"
                    } else {
                        "Error al cargar imágenes (intento ${retryCount}/${maxRetries}): ${e.message}"
                    }
                    
                    _uiState.update { it.copy(
                        isLoading = false,
                        errorMessage = errorMessage
                    )}
                    
                    // Si no hemos excedido los reintentos, intentar de nuevo después de un delay
                    if (retryCount < maxRetries) {
                        Log.d(TAG, "Reintentando en 5 segundos...")
                        delay(AppConfig.RETRY_DELAY_MS)
                        loadLatestImagesManually()
                    }
                } finally {
                    // Siempre liberar el mutex
                    try {
                        loadImagesMutex.unlock()
                    } catch (e: Exception) {
                        Log.w(TAG, "Error liberando mutex: ${e.message}")
                    }
                }
        }
    }
    
    private fun loadLatestImages() {
        // Este método no se usará para evitar transacciones extras
        Log.d(TAG, "loadLatestImages deshabilitado para reducir transacciones")
    }
    
    private fun updateCurrentImage() {
        val images = _uiState.value.images
        if (images.isNotEmpty()) {
            currentIndex = (currentIndex + 1) % images.size
            Log.d(TAG, "Cambiando a imagen ${currentIndex + 1} de ${images.size}")
            _uiState.update { state -> 
                state.copy(
                    currentImage = images[currentIndex],
                    currentImageIndex = currentIndex
                )
            }
        } else {
            Log.d(TAG, "No hay imágenes para mostrar")
        }
    }
    
    private fun displayCurrentImage() {
        if (imageList.isNotEmpty() && currentIndex < imageList.size) {
            _uiState.update { it.copy(
                currentImage = imageList[currentIndex],
                currentImageIndex = currentIndex
            )}
        }
    }
    
    /**
     * Configura el modo de actualización de imágenes
     * @param mode Modo de actualización (MANUAL o AUTO)
     * @param interval Intervalo en milisegundos para el modo automático
     */
    fun setUpdateMode(mode: UpdateMode, interval: Long = 30000L) {
        Log.d(TAG, "Cambiando modo de actualización a: $mode, intervalo: $interval ms")
        // Guardar en preferencias
        preferences.updateMode = mode.name
        preferences.autoUpdateInterval = interval
        
        // Detener cualquier actualización automática en curso
        stopAutoUpdate()
        
        // Actualizar modo e intervalo
        updateMode = mode
        autoUpdateInterval = interval
        
        // Actualizar estado
        _uiState.update { it.copy(
            updateMode = mode,
            autoUpdateInterval = interval
        )}
        
        // Si el modo es automático y estamos viendo imágenes, iniciar la actualización automática
        if (mode == UpdateMode.AUTO && !uiState.value.showBucketSelection && uiState.value.isConfigured) {
            startAutoUpdate()
            
            // Cargar imágenes inmediatamente al cambiar a modo automático
            viewModelScope.launch(exceptionHandler) {
                loadLatestImagesManually()
            }
        }
    }
    
    /**
     * Inicia la actualización automática de imágenes
     */
    private fun startAutoUpdate() {
        if (updateMode != UpdateMode.AUTO) return
        
        // Cancelar el trabajo anterior si existe
        autoUpdateJob?.cancel()
        
        autoUpdateJob = viewModelScope.launch(exceptionHandler) {
            while (updateMode == UpdateMode.AUTO) {
                Log.d(TAG, "Actualizando imágenes automáticamente")
                loadLatestImagesManually()
                delay(autoUpdateInterval)
            }
        }
        
        Log.d(TAG, "Actualización automática iniciada con intervalo de $autoUpdateInterval ms")
    }
    
    /**
     * Detiene la actualización automática de imágenes
     */
    private fun stopAutoUpdate() {
        Log.d(TAG, "Deteniendo actualización automática")
        autoUpdateJob?.cancel()
        autoUpdateJob = null
    }
    
    /**
     * Elimina un bucket por índice y actualiza la UI
     */
    fun deleteBucket(index: Int) {
        bucketManager.deleteBucketAt(index)
        loadBucketList()
    }

    /**
     * Edita un bucket por índice y actualiza la UI
     */
    fun editBucket(index: Int, newBucket: BucketInfo) {
        bucketManager.editBucketAt(index, newBucket)
        loadBucketList()
    }
    
    override fun onCleared() {
        super.onCleared()
        Log.d(TAG, "ViewModel destruido - Limpiando recursos")
        
        try {
            // Cancelar todos los jobs
            stopPolling()
            stopAutoUpdate()
            
            // Cancelar supervisor job
            supervisorJob.cancel()
            
            // Limpiar listas para liberar memoria
            imageList.clear()
            
            // Forzar garbage collection
            System.gc()
            
            Log.d(TAG, "Recursos del ViewModel liberados correctamente")
        } catch (e: Exception) {
            Log.e(TAG, "Error durante la limpieza del ViewModel: ${e.message}")
        }
    }
}

data class B2ViewState(
    val images: List<B2File> = emptyList(),
    val currentImage: B2File? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    val isConfigured: Boolean = false,
    val bucketName: String = "",
    val bucketId: String = "",
    val endpoint: String = "f004.backblazeb2.com",
    val showBucketSelection: Boolean = false,
    val bucketList: List<BucketInfo> = emptyList(),
    val selectedBucketName: String = "",
    val errorMessage: String = "",
    val totalImages: Int = 0,
    val currentImageIndex: Int = 0,
    val updateMode: UpdateMode = UpdateMode.MANUAL,
    val autoUpdateInterval: Long = 30000L
) 
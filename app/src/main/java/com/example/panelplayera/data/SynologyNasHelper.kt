package com.example.panelplayera.data

import android.util.Log
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import java.io.File
import java.io.FileOutputStream

/**
 * Clase de datos para almacenar información de imágenes encontradas
 */
data class ImageInfo(
    val fullPath: String,
    val fileName: String,
    val size: Long,
    val mTime: Int
)

class SynologyNasHelper {
    private val TAG = "SynologyNasHelper"

    fun listImages(
        host: String,
        port: Int,
        username: String,
        password: String,
        remoteDir: String,
        maxImages: Int = 10,
        localCacheDir: File? = null,
        useOptimizedSearch: Boolean = true
    ): List<B2File> {
        Log.d(TAG, "=== CONECTANDO A NAS ===")
        Log.d(TAG, "Host: $host:$port")
        Log.d(TAG, "Usuario: $username")
        Log.d(TAG, "Directorio remoto: $remoteDir")
        
        val jsch = JSch()
        var session: Session? = null
        var channel: ChannelSftp? = null
        try {
            Log.d(TAG, "Creando sesión SFTP...")
            session = jsch.getSession(username, host, port)
            session.setPassword(password)
            session.setConfig("StrictHostKeyChecking", "no")
            
            // Configuraciones adicionales para mejorar estabilidad
            session.setConfig("PreferredAuthentications", "password")
            session.setConfig("MaxAuthTries", "3")
            session.setConfig("ServerAliveInterval", "60")
            session.setConfig("ServerAliveCountMax", "3")
            
            Log.d(TAG, "Conectando sesión...")
            // Timeout más largo para manejar búsquedas en directorios grandes
            session.connect(AppConfig.SFTP_CONNECT_TIMEOUT_MS)
            Log.d(TAG, "Sesión conectada exitosamente")

            Log.d(TAG, "Abriendo canal SFTP...")
            channel = session.openChannel("sftp") as ChannelSftp
            channel.connect(AppConfig.SFTP_SESSION_TIMEOUT_MS)
            Log.d(TAG, "Canal SFTP conectado")
            
            Log.d(TAG, "Navegando a directorio: $remoteDir")
            channel.cd(remoteDir)
            Log.d(TAG, "Directorio cambiado exitosamente")

            Log.d(TAG, "Buscando imágenes recursivamente en directorio y subdirectorios...")
            val allImages = mutableListOf<ImageInfo>()
            
            if (useOptimizedSearch) {
                Log.d(TAG, "Usando búsqueda optimizada por fecha de modificación...")
                // Búsqueda optimizada: buscar solo las imágenes más recientes
                searchRecentImagesOptimized(channel, remoteDir, allImages, maxImages)
            } else {
                Log.d(TAG, "Usando búsqueda completa (puede ser lenta con muchas imágenes)...")
                // Búsqueda completa: buscar hasta el límite configurado
                searchImagesRecursively(channel, remoteDir, allImages, 0, AppConfig.SFTP_MAX_FILES_PER_SEARCH)
            }
            
            Log.d(TAG, "Total de imágenes encontradas recursivamente: ${allImages.size}")
            
            // Mostrar todas las imágenes encontradas con sus fechas
            if (AppConfig.ENABLE_DETAILED_LOGGING) {
                Log.d(TAG, "=== DETALLE DE TODAS LAS IMÁGENES ENCONTRADAS ===")
                allImages.forEach { img ->
                    val date = java.util.Date(img.mTime * 1000L)
                    Log.d(TAG, "Imagen: ${img.fileName} - Fecha: $date - Ruta: ${img.fullPath}")
                }
                Log.d(TAG, "=== FIN DETALLE ===")
            }
            
            val sortedImages = allImages
                .sortedByDescending { it.mTime }
                .take(maxImages)
            
            Log.d(TAG, "Imágenes más recientes seleccionadas: ${sortedImages.size}")
            
            // Mostrar las imágenes seleccionadas
            sortedImages.forEachIndexed { index, img ->
                val date = java.util.Date(img.mTime * 1000L)
                Log.d(TAG, "Imagen #${index + 1}: ${img.fileName} - Fecha: $date")
            }

            return sortedImages.map { imageInfo ->
                val fileName = imageInfo.fileName
                val size = imageInfo.size
                val tsMillis = imageInfo.mTime * 1000L
                val localPath = if (localCacheDir != null) {
                    try {
                        if (!localCacheDir.exists()) localCacheDir.mkdirs()
                        val outFile = File(localCacheDir, fileName)
                        FileOutputStream(outFile).use { fos ->
                            channel.get(imageInfo.fullPath, fos)
                        }
                        outFile.absolutePath
                    } catch (e: Exception) {
                        Log.e(TAG, "Error descargando $fileName: ${e.message}")
                        null
                    }
                } else null
                B2File(
                    fileName = fileName,
                    fileId = fileName,
                    contentType = when {
                        fileName.endsWith(".png", true) -> "image/png"
                        fileName.endsWith(".webp", true) -> "image/webp"
                        fileName.endsWith(".gif", true) -> "image/gif"
                        else -> "image/jpeg"
                    },
                    contentLength = size,
                    uploadTimestamp = tsMillis,
                    imageUrl = localPath?.let { "file://$it" } ?: "sftp://$host:$port${imageInfo.fullPath}"
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "=== ERROR CONECTANDO A NAS ===")
            Log.e(TAG, "Tipo de error: ${e.javaClass.simpleName}")
            Log.e(TAG, "Mensaje: ${e.message}")
            Log.e(TAG, "Stack trace: ${e.stackTraceToString()}")
            
            // Manejo específico de errores comunes
            val errorMessage = when {
                e.message?.contains("Connection refused", ignoreCase = true) == true -> 
                    "Conexión rechazada. Verifica que el NAS esté encendido y accesible."
                e.message?.contains("timeout", ignoreCase = true) == true -> 
                    "Timeout de conexión. Verifica la red y la configuración del NAS."
                e.message?.contains("Authentication failed", ignoreCase = true) == true -> 
                    "Autenticación fallida. Verifica usuario y contraseña."
                e.message?.contains("No such file", ignoreCase = true) == true -> 
                    "Directorio no encontrado. Verifica la ruta configurada."
                else -> "Error de conexión: ${e.message}"
            }
            
            Log.e(TAG, "Error procesado: $errorMessage")
            return emptyList()
        } finally {
            // Cleanup más robusto para evitar leaks de conexiones
            try { 
                channel?.disconnect()
                Log.d(TAG, "Canal SFTP desconectado")
            } catch (e: Exception) {
                Log.w(TAG, "Error desconectando canal SFTP: ${e.message}")
            }
            try { 
                session?.disconnect()
                Log.d(TAG, "Sesión SSH desconectada")
            } catch (e: Exception) {
                Log.w(TAG, "Error desconectando sesión SSH: ${e.message}")
            }
            
            // Forzar garbage collection para liberar recursos de JSch
            System.gc()
        }
    }
    
    /**
     * Búsqueda optimizada que encuentra las imágenes más recientes sin cargar todas
     * Esta función es mucho más eficiente para directorios con miles de imágenes
     */
    private fun searchRecentImagesOptimized(
        channel: ChannelSftp,
        remoteDir: String,
        imagesList: MutableList<ImageInfo>,
        maxImages: Int
    ) {
        Log.d(TAG, "Iniciando búsqueda optimizada para encontrar las $maxImages imágenes más recientes...")
        
        try {
            // Estrategia 1: Búsqueda inteligente por directorios más recientes
            val recentImages = searchByRecentDirectories(channel, remoteDir, maxImages)
            
            if (recentImages.size >= maxImages) {
                Log.d(TAG, "Búsqueda por directorios recientes exitosa: ${recentImages.size} imágenes")
                imagesList.addAll(recentImages.take(maxImages))
                return
            }
            
            // Estrategia 2: Si no encontramos suficientes, hacer búsqueda recursiva limitada
            Log.d(TAG, "Búsqueda por directorios insuficiente (${recentImages.size}), complementando con búsqueda recursiva...")
            val tempImages = mutableListOf<ImageInfo>()
            val searchLimit = maxOf(maxImages * 2, AppConfig.SFTP_OPTIMIZED_SEARCH_LIMIT)
            searchImagesRecursively(channel, remoteDir, tempImages, 0, searchLimit)
            
            // Combinar resultados y ordenar por fecha
            val allCandidates = (recentImages + tempImages).distinctBy { it.fullPath }
            val finalImages = allCandidates
                .sortedByDescending { it.mTime }
                .take(maxImages)
            
            Log.d(TAG, "Imágenes finales seleccionadas: ${finalImages.size}")
            imagesList.addAll(finalImages)
            
        } catch (e: Exception) {
            Log.e(TAG, "Error en búsqueda optimizada, usando método tradicional: ${e.message}")
            // Fallback al método tradicional
            val tempImages = mutableListOf<ImageInfo>()
            searchImagesRecursively(channel, remoteDir, tempImages, 0, AppConfig.SFTP_OPTIMIZED_SEARCH_LIMIT)
            val recentImages = tempImages.sortedByDescending { it.mTime }.take(maxImages)
            imagesList.addAll(recentImages)
        }
        
        // Log de las imágenes seleccionadas
        if (AppConfig.ENABLE_DETAILED_LOGGING) {
            Log.d(TAG, "=== IMÁGENES FINALES SELECCIONADAS ===")
            imagesList.forEachIndexed { index, img ->
                val date = java.util.Date(img.mTime * 1000L)
                Log.d(TAG, "Imagen #${index + 1}: ${img.fileName} - Fecha: $date - Ruta: ${img.fullPath}")
            }
            Log.d(TAG, "=== FIN IMÁGENES SELECCIONADAS ===")
        }
    }
    
    /**
     * Busca imágenes priorizando directorios más recientes
     */
    private fun searchByRecentDirectories(
        channel: ChannelSftp,
        remoteDir: String,
        maxImages: Int
    ): List<ImageInfo> {
        Log.d(TAG, "Buscando por directorios más recientes...")
        
        val allImages = mutableListOf<ImageInfo>()
        
        try {
            channel.cd(remoteDir)
            val entries = channel.ls(".").filterIsInstance<ChannelSftp.LsEntry>()
            
            // Filtrar solo directorios y ordenarlos por fecha de modificación
            val directories = entries
                .filter { it.attrs.isDir && it.filename != "." && it.filename != ".." }
                .sortedByDescending { it.attrs.mTime }
            
            Log.d(TAG, "Directorios encontrados: ${directories.size}")
            
            if (AppConfig.ENABLE_DETAILED_LOGGING) {
                Log.d(TAG, "=== DIRECTORIOS ORDENADOS POR FECHA ===")
                directories.forEachIndexed { index, dir ->
                    val date = java.util.Date(dir.attrs.mTime * 1000L)
                    Log.d(TAG, "Directorio #${index + 1}: ${dir.filename} - Fecha: $date")
                }
                Log.d(TAG, "=== FIN DIRECTORIOS ===")
            }
            
            // Buscar en los directorios más recientes primero
            for (dir in directories.take(5)) { // Limitar a 5 directorios más recientes
                if (allImages.size >= maxImages) break
                
                val subPath = "$remoteDir/${dir.filename}"
                Log.d(TAG, "Explorando directorio reciente: ${dir.filename}")
                
                // Buscar imágenes en este directorio específico
                searchImagesInDirectory(channel, subPath, allImages, maxImages - allImages.size)
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Error en búsqueda por directorios: ${e.message}")
        }
        
        return allImages.sortedByDescending { it.mTime }
    }
    
    /**
     * Busca imágenes en un directorio específico
     */
    private fun searchImagesInDirectory(
        channel: ChannelSftp,
        dirPath: String,
        imagesList: MutableList<ImageInfo>,
        maxImages: Int
    ) {
        try {
            channel.cd(dirPath)
            val entries = channel.ls(".").filterIsInstance<ChannelSftp.LsEntry>()
            
            // Filtrar solo archivos de imagen
            val imageFiles = entries
                .filter { !it.attrs.isDir }
                .filter { entry ->
                    val name = entry.filename.lowercase()
                    name.endsWith(".jpg") || name.endsWith(".jpeg") || 
                    name.endsWith(".png") || name.endsWith(".webp") || 
                    name.endsWith(".gif") || name.endsWith(".bmp")
                }
                .sortedByDescending { it.attrs.mTime }
                .take(maxImages)
            
            if (AppConfig.ENABLE_DETAILED_LOGGING && imageFiles.isNotEmpty()) {
                Log.d(TAG, "=== IMÁGENES EN DIRECTORIO $dirPath ===")
                imageFiles.forEachIndexed { index, img ->
                    val date = java.util.Date(img.attrs.mTime * 1000L)
                    Log.d(TAG, "Imagen #${index + 1}: ${img.filename} - Fecha: $date")
                }
                Log.d(TAG, "=== FIN IMÁGENES EN DIRECTORIO ===")
            }
            
            // Agregar imágenes encontradas
            for (entry in imageFiles) {
                if (imagesList.size >= maxImages) break
                
                val imageInfo = ImageInfo(
                    fullPath = "$dirPath/${entry.filename}",
                    fileName = entry.filename,
                    size = entry.attrs.size,
                    mTime = entry.attrs.mTime
                )
                imagesList.add(imageInfo)
            }
            
            Log.d(TAG, "Imágenes encontradas en $dirPath: ${imageFiles.size}")
            
        } catch (e: Exception) {
            Log.e(TAG, "Error explorando directorio $dirPath: ${e.message}")
        }
    }
    
    /**
     * Busca imágenes recursivamente en todos los subdirectorios
     */
    private fun searchImagesRecursively(
        channel: ChannelSftp, 
        currentPath: String, 
        imagesList: MutableList<ImageInfo>,
        depth: Int,
        maxImages: Int = AppConfig.SFTP_MAX_FILES_PER_SEARCH // Límite configurado para manejar más imágenes
    ) {
        // Limitar profundidad para evitar bucles infinitos
        if (depth > AppConfig.SFTP_MAX_DEPTH) {
            Log.w(TAG, "Profundidad máxima alcanzada en: $currentPath")
            return
        }
        
        // Si ya tenemos suficientes imágenes recientes, detener búsqueda
        if (imagesList.size >= maxImages) {
            Log.d(TAG, "Límite de $maxImages imágenes alcanzado, deteniendo búsqueda")
            return
        }
        
        try {
            Log.d(TAG, "Explorando directorio (nivel $depth): $currentPath")
            channel.cd(currentPath)
            
            // Usar el método más eficiente de listado SFTP
            val entries = try {
                // Intentar con ls(".") primero que generalmente es más compatible
                channel.ls(".").filterIsInstance<ChannelSftp.LsEntry>()
            } catch (e: Exception) {
                Log.w(TAG, "Error con ls(\".\"), intentando con ls(\"*\"): ${e.message}")
                try {
                    channel.ls("*").filterIsInstance<ChannelSftp.LsEntry>()
                } catch (e2: Exception) {
                    Log.e(TAG, "Error listando directorio $currentPath: ${e2.message}")
                    emptyList()
                }
            }
            
            // Filtrar archivos de sistema de forma eficiente
            val filteredEntries = entries.filter { entry ->
                entry.filename != "." && entry.filename != ".."
            }
            
            if (depth == 0) { // Solo log detallado en el directorio raíz
                Log.d(TAG, "Archivos encontrados en $currentPath: ${filteredEntries.size}")
            }
            
            // Optimización: ordenar directorios por fecha de modificación (más recientes primero)
            val (directories, files) = filteredEntries.partition { it.attrs.isDir }
            val sortedDirectories = directories.sortedByDescending { it.attrs.mTime }
            
            // Procesar archivos del directorio actual primero
            for (entry in files) {
                // Early exit si ya tenemos suficientes imágenes
                if (imagesList.size >= maxImages) break
                
                // Es un archivo, verificar si es imagen
                val name = entry.filename.lowercase()
                val isImage = name.endsWith(".jpg") || name.endsWith(".jpeg") || 
                             name.endsWith(".png") || name.endsWith(".webp") || 
                             name.endsWith(".gif") || name.endsWith(".bmp")
                
                if (isImage) {
                    // Crear información de la imagen
                    val imageInfo = ImageInfo(
                        fullPath = "$currentPath/${entry.filename}",
                        fileName = entry.filename,
                        size = entry.attrs.size,
                        mTime = entry.attrs.mTime
                    )
                    imagesList.add(imageInfo)
                    // Solo log para imágenes encontradas, no para cada archivo ignorado
                    if (imagesList.size <= 5 || imagesList.size % 10 == 0) {
                        Log.d(TAG, "✓ Imagen #${imagesList.size}: ${entry.filename}")
                    }
                }
            }
            
            // Luego procesar subdirectorios (ordenados por fecha, más recientes primero)
            for (entry in sortedDirectories) {
                // Early exit si ya tenemos suficientes imágenes
                if (imagesList.size >= maxImages) break
                
                val subPath = "$currentPath/${entry.filename}"
                if (depth < 3) { // Solo log para primeros niveles
                    Log.d(TAG, "Entrando en subdirectorio: ${entry.filename}")
                }
                searchImagesRecursively(channel, subPath, imagesList, depth + 1, maxImages)
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error explorando $currentPath: ${e.message}")
        }
    }
}


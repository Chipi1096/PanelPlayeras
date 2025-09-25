package com.example.panelplayera.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64
import okhttp3.RequestBody

/**
 * Clase para almacenar la respuesta de autenticación
 */
data class AuthResponse(
    val apiUrl: String,
    val authorizationToken: String,
    val downloadUrl: String
)

class B2NativeHelper {
    private val TAG = "B2NativeHelper"
    private val client: OkHttpClient
    private var authToken: String? = null
    private var apiUrl: String? = null
    private var downloadUrl: String? = null
    
    // Caché de imágenes por bucket
    private val imageCache = mutableMapOf<String, List<B2File>>()
    
    init {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
        
        client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
        
        Log.d(TAG, "B2NativeHelper inicializado con timeouts de 30 segundos")
    }
    
    // Método para autenticarse y obtener un token de autorización
    private suspend fun authenticate(applicationKeyId: String, applicationKey: String): Boolean = withContext(Dispatchers.IO) {
        val authUrl = "https://api.backblazeb2.com/b2api/v2/b2_authorize_account"
        Log.d(TAG, "Intentando autenticar con B2: $authUrl")
        
        val credentials = "$applicationKeyId:$applicationKey"
        val encodedCredentials = Base64.getEncoder().encodeToString(credentials.toByteArray())
        
        val request = Request.Builder()
            .url(authUrl)
            .header("Authorization", "Basic $encodedCredentials")
            .get()
            .build()
            
        var response: Response? = null
        try {
            Log.d(TAG, "Enviando solicitud de autenticación...")
            response = client.newCall(request).execute()
            
            Log.d(TAG, "Respuesta de autenticación recibida - Código: ${response.code}, Mensaje: ${response.message}")
            
            if (!response.isSuccessful) {
                val errorBody = response.body?.string() ?: "Sin detalles"
                Log.e(TAG, "Error en la autenticación: Código ${response.code}, Mensaje: ${response.message}")
                Log.e(TAG, "Cuerpo de error: $errorBody")
                Log.e(TAG, "Headers de respuesta: ${response.headers}")
                
                if (response.code == 403) {
                    Log.e(TAG, "ERROR 403: Acceso denegado. Verifica tus credenciales de aplicación.")
                    Log.e(TAG, "Application Key ID: ${applicationKeyId.take(5)}...")
                    Log.e(TAG, "Application Key: ${applicationKey.take(5)}...")
                    Log.e(TAG, "Asegúrate de que las credenciales sean correctas y tengan los permisos necesarios.")
                }
                
                return@withContext false
            }
            
            val jsonResponse = response.body?.string()
            if (jsonResponse.isNullOrEmpty()) {
                Log.e(TAG, "Respuesta de autenticación vacía")
                return@withContext false
            }
            
            Log.d(TAG, "Respuesta de autenticación recibida, procesando: ${jsonResponse.take(200)}...")
            
            val jsonObject = JSONObject(jsonResponse)
            authToken = jsonObject.optString("authorizationToken")
            apiUrl = jsonObject.optString("apiUrl")
            downloadUrl = jsonObject.optString("downloadUrl")
            
            Log.d(TAG, "Token: ${authToken?.take(10)}..., API URL: $apiUrl, Download URL: $downloadUrl")
            
            if (authToken.isNullOrEmpty() || apiUrl.isNullOrEmpty()) {
                Log.e(TAG, "No se pudo obtener el token de autorización o URL de API")
                return@withContext false
            }
            
            Log.d(TAG, "Autenticación exitosa. API URL: $apiUrl")
            return@withContext true
            
        } catch (e: Exception) {
            Log.e(TAG, "Error durante la autenticación: ${e.message}")
            Log.e(TAG, "Stack trace: ${e.stackTraceToString()}")
            return@withContext false
        } finally {
            response?.close()
        }
    }
    
    // Método para realizar llamadas a la API de B2
    private fun makeApiCall(url: String, token: String, requestBody: String): JSONObject {
        val mediaType = "application/json".toMediaType()
        val body = requestBody.toRequestBody(mediaType)
        
        val request = Request.Builder()
            .url(url)
            .post(body)
            .header("Authorization", token)
            .header("Cache-Control", "no-cache, no-store, must-revalidate")
            .header("Pragma", "no-cache")
            .header("Expires", "0")
            .build()
            
        var response: Response? = null
        try {
            response = client.newCall(request).execute()
            val responseString = response?.body?.string() ?: "{}"
            
            if (!response.isSuccessful) {
                Log.e(TAG, "Error en la llamada API: ${response.code}")
                Log.e(TAG, "Respuesta: $responseString")
                return JSONObject()
            }
            
            return JSONObject(responseString)
        } catch (e: Exception) {
            Log.e(TAG, "Error en makeApiCall: ${e.message}")
            return JSONObject()
        } finally {
            response?.close()
        }
    }
    
    fun getImagesFromBucket(
        bucketId: String,
        applicationKeyId: String,
        applicationKey: String,
        maxImages: Int = 20,
        forceRefresh: Boolean = false,
        bucketName: String = ""
    ): List<B2File> {
        Log.d(TAG, "Obteniendo imágenes del bucket: $bucketId, Bucket name: $bucketName, maxImages: $maxImages")
        
        // Usar caché solo si no se fuerza la actualización
        if (!forceRefresh && imageCache.containsKey(bucketId) && imageCache[bucketId]?.isNotEmpty() == true) {
            val cachedImages = imageCache[bucketId] ?: emptyList()
            Log.d(TAG, "Usando ${cachedImages.size} imágenes de caché")
            return cachedImages
        }
        
        try {
            // Autenticar para obtener authToken y apiUrl
            val authResult = authenticateSync(applicationKeyId, applicationKey)
            
            if (authResult.authorizationToken.isBlank() || authResult.apiUrl.isBlank()) {
                Log.e(TAG, "Error en autenticación: faltan authorizationToken o apiUrl")
                return emptyList()
            }
            
            val authToken = authResult.authorizationToken
            val apiUrl = authResult.apiUrl
            val downloadUrl = authResult.downloadUrl
            
            Log.d(TAG, "Autenticación exitosa, obteniendo imágenes del bucket $bucketId")
            
            // En lugar de usar b2_list_file_versions, usar b2_list_file_names
            // que es más rápido y muestra solo una versión de cada archivo
            val requestBody = JSONObject().apply {
                put("bucketId", bucketId)
                put("maxFileCount", 1000)  // Aumentado a 1000 para tener más archivos
                // No especificar prefix para ver todos los archivos
            }
            
            val requestBodyStr = requestBody.toString()
            val fileListResponse = makeApiCall(
                "$apiUrl/b2api/v2/b2_list_file_names",
                authToken,
                requestBodyStr
            )
            
            // Log para depuración
            if (fileListResponse.length() == 0) {
                Log.e(TAG, "Respuesta vacía al listar archivos")
                return emptyList()
            }
            
            val keys = mutableListOf<String>()
            val iter = fileListResponse.keys()
            while (iter.hasNext()) {
                keys.add(iter.next())
            }
            Log.d(TAG, "Claves en respuesta: ${keys.joinToString()}")
            
            if (!fileListResponse.has("files")) {
                Log.e(TAG, "La respuesta no contiene la clave 'files'")
                return emptyList()
            }
            
            val filesArray = fileListResponse.getJSONArray("files")
            Log.d(TAG, "Archivos totales encontrados: ${filesArray.length()}")
            
            val imagesList = mutableListOf<B2File>()
            val imageExtensions = listOf(".jpg", ".jpeg", ".png", ".gif", ".webp")
            
            for (i in 0 until filesArray.length()) {
                val fileObj = filesArray.getJSONObject(i)
                
                // Para depuración de los primeros archivos
                if (i < 3) {
                    val fileKeys = mutableListOf<String>()
                    val fileIter = fileObj.keys()
                    while (fileIter.hasNext()) {
                        fileKeys.add(fileIter.next())
                    }
                    Log.d(TAG, "Archivo $i claves: ${fileKeys.joinToString()}")
                    Log.d(TAG, "Nombre: " + (if (fileObj.has("fileName")) fileObj.getString("fileName") else "N/A"))
                }
                
                if (!fileObj.has("fileName")) {
                    Log.d(TAG, "Archivo sin nombre en índice $i")
                    continue
                }
                
                val fileName = fileObj.getString("fileName")
                
                // Verificar si es una imagen basado en la extensión
                val isImage = imageExtensions.any { ext ->
                    fileName.lowercase().endsWith(ext)
                }
                
                if (!isImage) {
                    //Log.d(TAG, "Archivo no es imagen: $fileName")
                    continue
                }
                
                if (!fileObj.has("fileId")) {
                    Log.d(TAG, "Imagen sin fileId: $fileName")
                    continue
                }
                
                val fileId = fileObj.getString("fileId")
                
                // Generar una fecha de subida, usando la actual con offset por índice si no está disponible
                val uploadTimestamp = if (fileObj.has("uploadTimestamp")) {
                    fileObj.getLong("uploadTimestamp")
                } else {
                    // Usar tiempo actual con offset para mantener orden consistente
                    System.currentTimeMillis() - (i * 10000L)
                }
                
                val contentType = if (fileObj.has("contentType")) {
                    fileObj.getString("contentType")
                } else {
                    // Inferir tipo de contenido por extensión
                    when {
                        fileName.lowercase().endsWith(".jpg") || 
                        fileName.lowercase().endsWith(".jpeg") -> "image/jpeg"
                        fileName.lowercase().endsWith(".png") -> "image/png"
                        fileName.lowercase().endsWith(".gif") -> "image/gif"
                        fileName.lowercase().endsWith(".webp") -> "image/webp"
                        else -> "image/jpeg" // Default
                    }
                }
                
                // Obtener el tamaño del archivo si está disponible
                val contentLength = if (fileObj.has("size")) {
                    fileObj.getLong("size")
                } else {
                    0L // Valor predeterminado
                }
                
                // Generar URL de descarga
                val downloadUrlForFile = "$downloadUrl/file/$bucketName/$fileName?noresize=1"
                
                val b2File = B2File(
                    fileName = fileName,
                    fileId = fileId,
                    uploadTimestamp = uploadTimestamp,
                    contentType = contentType,
                    contentLength = contentLength,
                    imageUrl = downloadUrlForFile
                )
                
                imagesList.add(b2File)
            }
            
            // Ordenar por fecha de subida (más reciente primero)
            val sortedImages = imagesList.sortedByDescending { it.uploadTimestamp }
            
            // Limitar a maxImages después de ordenar
            val resultImages = sortedImages.take(maxImages)
            
            Log.d(TAG, "Imágenes encontradas: ${imagesList.size} en total, devolviendo ${resultImages.size}")
            
            // Siempre actualizar la caché con las nuevas imágenes
            if (resultImages.isNotEmpty()) {
                imageCache[bucketId] = resultImages
                Log.d(TAG, "Caché actualizada con ${resultImages.size} nuevas imágenes")
            }
            
            return resultImages
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo imágenes: ${e.message}")
            Log.e(TAG, "Stack trace: ${e.stackTraceToString()}")
            return emptyList()
        }
    }
    
    /**
     * Método alternativo para obtener imágenes en caso de que el principal falle
     */
    fun getImagesUsingFallback(
        bucketId: String,
        applicationKeyId: String,
        applicationKey: String,
        bucketName: String,
        maxImages: Int = 20
    ): List<B2File> {
        Log.d(TAG, "Obteniendo imágenes usando método fallback para bucket: $bucketName, maxImages: $maxImages")
        
        try {
            val authResult = authenticateSync(applicationKeyId, applicationKey)
            
            if (authResult.authorizationToken.isBlank() || authResult.apiUrl.isBlank()) {
                Log.e(TAG, "Error en autenticación de fallback")
                return emptyList()
            }
            
            val authToken = authResult.authorizationToken
            val apiUrl = authResult.apiUrl
            val downloadUrl = authResult.downloadUrl
            
            // Usar b2_list_file_versions con diferentes parámetros
            Log.d(TAG, "bucketId usado en fallback: '$bucketId'")
            val requestBody = JSONObject().apply {
                put("bucketId", bucketId)
                put("maxFileCount", 2000)  // Solicitar más archivos
                // No incluir 'delimiter' si no es necesario
            }
            Log.d(TAG, "JSON enviado a la API (fallback): ${requestBody.toString()}")
            
            val fileListResponse = makeApiCall(
                "$apiUrl/b2api/v2/b2_list_file_versions",
                authToken,
                requestBody.toString()
            )
            
            if (!fileListResponse.has("files")) {
                Log.e(TAG, "Fallback: La respuesta no contiene la clave 'files'")
                return emptyList()
            }
            
            val filesArray = fileListResponse.getJSONArray("files")
            Log.d(TAG, "Fallback: Archivos totales encontrados: ${filesArray.length()}")
            
            val imagesList = mutableListOf<B2File>()
            val imageExtensionsRegex = Regex("\\.(jpg|jpeg|png|gif|webp)$", RegexOption.IGNORE_CASE)
            
            for (i in 0 until filesArray.length()) {
                val fileObj = filesArray.getJSONObject(i)
                
                // Para depuración de los primeros archivos
                if (i < 3) {
                    Log.d(TAG, "Fallback - Archivo $i: ${if (fileObj.has("fileName")) fileObj.getString("fileName") else "N/A"}")
                }
                
                if (!fileObj.has("fileName") || !fileObj.has("fileId")) {
                    continue
                }
                
                val fileName = fileObj.getString("fileName")
                
                // Verificar si es una imagen mediante regex
                if (!imageExtensionsRegex.containsMatchIn(fileName)) {
                    continue
                }
                
                val fileId = fileObj.getString("fileId")
                val uploadTimestamp = if (fileObj.has("uploadTimestamp")) {
                    fileObj.getLong("uploadTimestamp")
                } else {
                    System.currentTimeMillis() - (i * 10000L)
                }
                
                // Obtener el tamaño del archivo si está disponible
                val contentLength = if (fileObj.has("contentLength")) {
                    fileObj.getLong("contentLength")
                } else if (fileObj.has("size")) {
                    fileObj.getLong("size")
                } else {
                    0L // Valor predeterminado
                }
                
                // Generar URL personalizada de descarga
                val downloadUrlForFile = "$downloadUrl/file/$bucketName/$fileName"
                
                val b2File = B2File(
                    fileName = fileName,
                    fileId = fileId,
                    uploadTimestamp = uploadTimestamp,
                    contentType = "image/jpeg", // Valor predeterminado
                    contentLength = contentLength,
                    imageUrl = downloadUrlForFile
                )
                
                imagesList.add(b2File)
            }
            
            // Ordenar por fecha de subida (más reciente primero) y tomar maxImages
            val sortedImages = imagesList.sortedByDescending { it.uploadTimestamp }.take(maxImages)
            
            Log.d(TAG, "Fallback: Imágenes encontradas: ${imagesList.size} en total, devolviendo ${sortedImages.size}")
            
            return sortedImages
        } catch (e: Exception) {
            Log.e(TAG, "Error en método fallback: ${e.message}")
            return emptyList()
        }
    }
    
    /**
     * Versión síncrona de la autenticación con cliente personalizado
     */
    private fun authenticateSync(applicationKeyId: String, applicationKey: String, customClient: OkHttpClient? = null): AuthResponse {
        Log.d(TAG, "Iniciando autenticación síncrona con B2")
        Log.d(TAG, "Application Key ID: ${applicationKeyId.take(8)}...")
        
        val authString = "$applicationKeyId:$applicationKey"
        val encodedAuth = Base64.getEncoder().encodeToString(authString.toByteArray())
        
        // No añadir parámetros a la URL de autenticación
        val request = Request.Builder()
            .url("https://api.backblazeb2.com/b2api/v2/b2_authorize_account")
            .header("Authorization", "Basic $encodedAuth")
            .header("Cache-Control", "no-cache, no-store, must-revalidate")
            .header("Pragma", "no-cache")
            .header("Expires", "0")
            .get()
            .build()
        
        // Usar el cliente personalizado si se proporciona
        val clientToUse = customClient ?: client
        
        var response: Response? = null
        try {
            Log.d(TAG, "Enviando solicitud de autenticación...")
            response = clientToUse.newCall(request).execute()
            
            Log.d(TAG, "Respuesta de autenticación recibida - Código: ${response.code}, Mensaje: ${response.message}")
            
            if (!response.isSuccessful) {
                val errorBody = response.body?.string() ?: "Sin detalles"
                Log.e(TAG, "Error en la autenticación: Código ${response.code}, Mensaje: ${response.message}")
                Log.e(TAG, "Cuerpo de error: $errorBody")
                Log.e(TAG, "Headers de respuesta: ${response.headers}")
                
                if (response.code == 403) {
                    Log.e(TAG, "ERROR 403: Acceso denegado. Verifica tus credenciales de aplicación.")
                    Log.e(TAG, "Application Key ID: ${applicationKeyId.take(5)}...")
                    Log.e(TAG, "Application Key: ${applicationKey.take(5)}...")
                    Log.e(TAG, "Asegúrate de que las credenciales sean correctas y tengan los permisos necesarios.")
                }
                
                throw IOException("Error de autenticación: ${response.code} - $errorBody")
            }
            
            val jsonResponse = response.body?.string() ?: "{}"
            Log.d(TAG, "Respuesta de autenticación recibida, procesando: ${jsonResponse.take(200)}...")
            
            val jsonObject = JSONObject(jsonResponse)
            val apiUrl = jsonObject.getString("apiUrl")
            val authToken = jsonObject.getString("authorizationToken")
            val downloadUrl = jsonObject.getString("downloadUrl")
            
            Log.d(TAG, "Autenticación exitosa")
            Log.d(TAG, "API URL: $apiUrl")
            Log.d(TAG, "Download URL: $downloadUrl")
            
            return AuthResponse(apiUrl, authToken, downloadUrl)
        } catch (e: Exception) {
            Log.e(TAG, "Error durante la autenticación: ${e.message}")
            Log.e(TAG, "Stack trace: ${e.stackTraceToString()}")
            throw e
        } finally {
            response?.close()
        }
    }
    
    private fun getPrefixesFromResponse(jsonContent: String): List<String> {
        val prefixes = mutableListOf<String>()
        try {
            val jsonObject = JSONObject(jsonContent)
            val prefixesArray = jsonObject.optJSONArray("prefixes")
            if (prefixesArray != null) {
                for (i in 0 until prefixesArray.length()) {
                    prefixes.add(prefixesArray.getString(i))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al obtener prefijos: ${e.message}")
        }
        return prefixes
    }
    
    private fun parseJsonResponse(jsonContent: String, bucketId: String, authResponse: AuthResponse): List<B2File> {
        val images = mutableListOf<B2File>()
        
        try {
            Log.d(TAG, "Iniciando parseo de respuesta JSON...")
            val jsonObject = JSONObject(jsonContent)
            
            // Log de todas las claves en el objeto principal
            val keys = mutableListOf<String>()
            val jsonKeysIterator = jsonObject.keys()
            while (jsonKeysIterator.hasNext()) {
                keys.add(jsonKeysIterator.next())
            }
            Log.d(TAG, "Claves en el objeto JSON principal: $keys")
            
            val filesArray = jsonObject.optJSONArray("files")
            
            if (filesArray == null) {
                Log.e(TAG, "No se encontró el array 'files' en la respuesta")
                return emptyList()
            }
            
            Log.d(TAG, "Encontrados ${filesArray.length()} archivos en la respuesta")
            
            for (i in 0 until filesArray.length()) {
                val fileObject = filesArray.getJSONObject(i)
                
                val fileName = fileObject.optString("fileName", "")
                val fileId = fileObject.optString("fileId", "")
                val contentType = fileObject.optString("contentType", "")
                val contentLength = fileObject.optLong("contentLength", 0)
                val uploadTimestamp = fileObject.optLong("uploadTimestamp", 0)
                
                // Solo procesar archivos de imagen
                if (fileName.endsWith(".jpg", true) || 
                    fileName.endsWith(".jpeg", true) || 
                    fileName.endsWith(".png", true)) {
                    
                    Log.d(TAG, "Procesando imagen: $fileName")
                    
                    // Construir URL de descarga usando el downloadUrl de la autenticación
                    val downloadUrl = "${authResponse.downloadUrl}/file/ProduccionPlayeras/$fileName?noresize=1"
                    
                    images.add(
                        B2File(
                            fileName = fileName.substringAfterLast("/"),
                            fileId = fileId,
                            contentType = contentType,
                            contentLength = contentLength,
                            uploadTimestamp = uploadTimestamp
                        ).apply {
                            this.imageUrl = downloadUrl
                        }
                    )
                }
            }
            
            Log.d(TAG, "Total de imágenes procesadas: ${images.size}")
            return images
            
        } catch (e: Exception) {
            Log.e(TAG, "Error al parsear respuesta JSON: ${e.message}")
            Log.e(TAG, "Stack trace: ${e.stackTraceToString()}")
            return emptyList()
        }
    }
    
    // Método de respaldo para usar b2_list_file_names como último recurso
    private fun fallbackToListFileNames(
        authResponse: AuthResponse,
        bucketId: String,
        forceRefresh: Boolean,
        continuationToken: String?,
        maxImages: Int,
        bucketName: String = "ProduccionPlayeras",
        customClient: OkHttpClient? = null
    ): List<B2File> {
        Log.d(TAG, "Ejecutando fallback a b2_list_file_names para bucket: $bucketId (nombre: $bucketName)")
        val images = mutableListOf<B2File>()
        
        try {
            // No agregar parámetros a la URL
            val listFilesUrl = "${authResponse.apiUrl}/b2api/v2/b2_list_file_names"
            Log.d(TAG, "URL para listar archivos (fallback): $listFilesUrl")
            
            val requestBody = JSONObject().apply {
                put("bucketId", bucketId)
                put("maxFileCount", 3000) // Solicitar más archivos para tener mayor cobertura
                if (!continuationToken.isNullOrEmpty()) {
                    put("startFileName", continuationToken)
                }
            }
            
            Log.d(TAG, "Enviando solicitud fallback con body: ${requestBody.toString(2)}")
            
            val request = Request.Builder()
                .url(listFilesUrl)
                .post(requestBody.toString().toRequestBody("application/json".toMediaType()))
                .header("Authorization", authResponse.authorizationToken)
                .header("Cache-Control", "no-cache, no-store, must-revalidate")
                .header("Pragma", "no-cache")
                .header("Expires", "0")
                .build()
            
            // Usar el cliente personalizado si se proporciona
            val clientToUse = customClient ?: client
            
            var response: Response? = null
            try {
                Log.d(TAG, "Ejecutando solicitud fallback...")
                response = clientToUse.newCall(request).execute()
                
                if (!response.isSuccessful) {
                    Log.e(TAG, "Error en fallback: ${response.code} ${response.message}")
                    return emptyList()
                }
                
                val responseBody = response.body?.string() ?: ""
                Log.d(TAG, "Respuesta fallback recibida, procesando...")
                
                val jsonResponse = JSONObject(responseBody)
                
                if (!jsonResponse.has("files")) {
                    Log.e(TAG, "No se encontró el campo 'files' en la respuesta fallback")
                    return emptyList()
                }
                
                val files = jsonResponse.getJSONArray("files")
                Log.d(TAG, "Fallback: Encontrados ${files.length()} archivos en total")
                
                // Procesar todos los archivos y filtrar por imágenes - sin detener en maxImages
                var processedCount = 0
                for (i in 0 until files.length()) {
                    val file = files.getJSONObject(i)
                    val fileName = file.optString("fileName", "")
                    processedCount++
                    
                    // Usar el mismo filtrado flexible
                    if (fileName.toLowerCase().endsWith(".jpg") || 
                        fileName.toLowerCase().endsWith(".jpeg") || 
                        fileName.toLowerCase().endsWith(".png") || 
                        fileName.toLowerCase().endsWith(".gif") ||
                        fileName.toLowerCase().endsWith(".webp") ||
                        fileName.toLowerCase().endsWith(".bmp") ||
                        fileName.contains(".jpg") ||
                        fileName.contains(".jpeg") ||
                        fileName.contains(".png")) {
                        
                        // En b2_list_file_names no tendremos todos los metadatos
                        val fileId = file.optString("fileId", "")
                        val contentLength = file.optLong("size", 0)
                        
                        // Intentar obtener la fecha del nombre del archivo o usar timestamp actual
                        val uploadTimestamp = extractTimestampFromFileName(fileName) ?: System.currentTimeMillis()
                        
                        Log.d(TAG, "Fallback - Procesando imagen #${images.size + 1}: $fileName, Timestamp: $uploadTimestamp")
                        val downloadUrl = "${authResponse.downloadUrl}/file/$bucketName/$fileName"
                        
                        images.add(B2File(
                            fileName = fileName,
                            fileId = fileId,
                            contentType = "image/jpeg", // Asumimos JPEG
                            contentLength = contentLength,
                            uploadTimestamp = uploadTimestamp
                        ).apply {
                            this.imageUrl = downloadUrl
                        })
                    }
                    
                    // Mostrar progreso
                    if (processedCount % 200 == 0) {
                        Log.d(TAG, "Fallback: Procesados $processedCount archivos, encontradas ${images.size} imágenes")
                    }
                }
                
                // Verificar si hay un token de continuación para la paginación
                val nextFileName = jsonResponse.optString("nextFileName", "")
                if (nextFileName.isNotEmpty() && images.size < maxImages * 2) { // Obtenemos el doble para asegurarnos
                    Log.d(TAG, "Hay más archivos disponibles, continuando con: $nextFileName")
                    // Llamada recursiva para obtener más imágenes
                    val moreImages = fallbackToListFileNames(authResponse, bucketId, forceRefresh, nextFileName, maxImages, bucketName, customClient)
                    images.addAll(moreImages)
                }
                
                Log.d(TAG, "Fallback: Total de imágenes encontradas: ${images.size}")
                
                if (images.isEmpty()) {
                    Log.e(TAG, "No se encontraron imágenes en el fallback")
                    return emptyList()
                }
                
                // Ordenar las imágenes por nombre o timestamp si está disponible
                val sortedImages = images.sortedByDescending { 
                    it.uploadTimestamp
                }
                
                Log.d(TAG, "Fallback: Ordenando imágenes, mostrando primeras 5:")
                sortedImages.take(5).forEachIndexed { index, image ->
                    val date = java.util.Date(image.uploadTimestamp)
                    Log.d(TAG, "Imagen ${index+1}: ${image.fileName}, Fecha: $date")
                }
                
                // Tomar solo las primeras maxImages
                val result = sortedImages.take(maxImages)
                Log.d(TAG, "Fallback: Devolviendo las ${result.size} imágenes más recientes")
                return result
                
            } catch (e: Exception) {
                Log.e(TAG, "Error en método fallback: ${e.message}")
                return images
            } finally {
                response?.close()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error general en fallback: ${e.message}")
            return images
        }
    }
    
    // Método para intentar extraer timestamp del nombre del archivo
    private fun extractTimestampFromFileName(fileName: String): Long? {
        try {
            // Intentar extraer patrones de fecha o timestamp
            // Por ejemplo, si el nombre contiene fechas como "2023-05-20" o timestamps
            
            // Si no podemos extraer, retornar null
            return null
        } catch (e: Exception) {
            return null
        }
    }
    
    /**
     * Método para forzar una re-autenticación con Backblaze B2
     */
    fun forceReauthenticate(applicationKeyId: String, applicationKey: String): Boolean {
        Log.d(TAG, "Forzando re-autenticación con Backblaze B2")
        
        try {
            // Crear un cliente HTTP nuevo para evitar problemas de caché
            val freshClient = OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .cache(null) // Explícitamente sin caché
                .build()
            
            // Forzar la autenticación con un timestamp único
            val timestamp = System.currentTimeMillis()
            val authResponse = authenticateSync(applicationKeyId, applicationKey, freshClient)
            
            // Limpiar la caché de imágenes al forzar la re-autenticación
            imageCache.clear()
            Log.d(TAG, "Caché de imágenes limpiada durante la re-autenticación")
            
            Log.d(TAG, "Re-autenticación exitosa: API URL = ${authResponse.apiUrl}, Download URL = ${authResponse.downloadUrl}")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error durante la re-autenticación: ${e.message}")
            Log.e(TAG, "Stack trace: ${e.stackTraceToString()}")
            return false
        }
    }
    
    /**
     * Método para probar la conexión básica al bucket
     */
    fun testBucketConnection(
        bucketId: String,
        applicationKeyId: String,
        applicationKey: String,
        bucketName: String = "ProduccionPlayeras"
    ): String {
        Log.d(TAG, "Probando conexión al bucket: $bucketName (ID: $bucketId)")
        
        try {
            // Crear cliente HTTP nuevo
            val testClient = OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build()
            
            // Paso 1: Intentar autenticar
            Log.d(TAG, "Paso 1: Autenticación")
            val authResponse = authenticateSync(applicationKeyId, applicationKey, testClient)
            Log.d(TAG, "Autenticación exitosa: API URL = ${authResponse.apiUrl}")
            
            // Paso 2: Listar archivos (solo verificar si funciona)
            Log.d(TAG, "Paso 2: Listando archivos (máximo 10)")
            val listFilesUrl = "${authResponse.apiUrl}/b2api/v2/b2_list_file_names"
            
            val requestBody = JSONObject().apply {
                put("bucketId", bucketId)
                put("maxFileCount", 10)
            }
            
            val request = Request.Builder()
                .url(listFilesUrl)
                .post(requestBody.toString().toRequestBody("application/json".toMediaType()))
                .header("Authorization", authResponse.authorizationToken)
                .build()
            
            var response: Response? = null
            try {
                response = testClient.newCall(request).execute()
                
                if (!response.isSuccessful) {
                    val errorBody = response.body?.string() ?: "Sin detalles"
                    return "Error al listar archivos: Código ${response.code}, Error: $errorBody"
                }
                
                val responseBody = response.body?.string() ?: "{}"
                val jsonResponse = JSONObject(responseBody)
                
                // Verificar si hay archivos
                val filesArray = jsonResponse.optJSONArray("files")
                val fileCount = filesArray?.length() ?: 0
                
                return "Conexión exitosa. Archivos encontrados: $fileCount"
            } finally {
                response?.close()
            }
        } catch (e: Exception) {
            return "Error al probar conexión: ${e.message}"
        }
    }
} 
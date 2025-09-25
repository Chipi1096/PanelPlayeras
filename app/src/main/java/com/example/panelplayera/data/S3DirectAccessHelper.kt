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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.NodeList
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import android.util.Base64
import java.io.StringReader

class S3DirectAccessHelper {
    private val TAG = "S3DirectAccessHelper"
    private val client: OkHttpClient
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
    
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
    }
    
    /**
     * Construye una URL correcta para un archivo en el bucket
     */
    private fun buildImageUrl(endpoint: String, bucketName: String, fileKey: String): String {
        val cleanKey = fileKey.trim().replace(" ", "%20")
        val url = "https://$endpoint/file/$bucketName/$cleanKey?noresize=1"
        Log.d(TAG, "URL construida: $url")
        return url
    }
    
    /**
     * Obtiene imágenes directamente de un bucket S3
     */
    fun getImagesFromBucket(
        bucketName: String,
        endpoint: String,
        applicationKeyId: String,
        applicationKey: String,
        maxImages: Int = 20,
        forceRefresh: Boolean = false
    ): List<B2File> {
        Log.d(TAG, "Iniciando búsqueda de imágenes en bucket: $bucketName")
        Log.d(TAG, "Endpoint: $endpoint")
        Log.d(TAG, "Application Key ID: ${applicationKeyId.take(8)}...")
        Log.d(TAG, "¿Forzar recarga sin caché? $forceRefresh")
        
        val clientBuilder = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
        
        // Si estamos forzando la recarga, añadir un interceptor que añada headers para evitar la caché
        if (forceRefresh) {
            clientBuilder.addInterceptor { chain ->
                val original = chain.request()
                val requestBuilder = original.newBuilder()
                    .header("Cache-Control", "no-cache, no-store")
                    .header("Pragma", "no-cache")
                    .method(original.method, original.body)
                
                chain.proceed(requestBuilder.build())
            }
        }
            
        val client = clientBuilder.build()
            
        val images = mutableListOf<B2File>()
        
        try {
            // Construir URL base
            val baseUrl = "https://$endpoint/file/$bucketName"
            Log.d(TAG, "URL base: $baseUrl")
            
            // Verificar acceso al bucket
            val testUrl = "$baseUrl/test.txt"
            val testRequest = Request.Builder()
                .url(testUrl)
                .build()
                
            val testResponse = client.newCall(testRequest).execute()
            Log.d(TAG, "Test de acceso al bucket - Código: ${testResponse.code}")
            
            if (testResponse.code == 403) {
                Log.e(TAG, "Acceso denegado al bucket. Verificar credenciales y permisos.")
                return emptyList()
            }
            
            // Listar archivos en el bucket
            val listRequestBuilder = Request.Builder()
                .url("$baseUrl/")
                .addHeader("Authorization", "Basic ${Base64.encodeToString("$applicationKeyId:$applicationKey".toByteArray(), Base64.NO_WRAP)}")
                
            if (forceRefresh) {
                listRequestBuilder
                    .addHeader("Cache-Control", "no-cache, no-store")
                    .addHeader("Pragma", "no-cache")
            }
                
            val listRequest = listRequestBuilder.build()
            val response = client.newCall(listRequest).execute()
            
            if (!response.isSuccessful) {
                Log.e(TAG, "Error al listar archivos: ${response.code} - ${response.message}")
                return emptyList()
            }
            
            val xmlResponse = response.body?.string() ?: ""
            Log.d(TAG, "Respuesta XML: $xmlResponse")
            
            // Procesar XML para extraer URLs de imágenes
            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(StringReader(xmlResponse))
            
            var eventType = parser.eventType
            var currentKey: String? = null
            
            while (eventType != XmlPullParser.END_DOCUMENT && images.size < maxImages) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "Key" -> {
                                currentKey = parser.nextText()
                                if (currentKey?.endsWith(".jpg") == true || 
                                    currentKey?.endsWith(".jpeg") == true || 
                                    currentKey?.endsWith(".png") == true) {
                                    val imageUrl = buildImageUrl(endpoint, bucketName, currentKey!!)
                                    Log.d(TAG, "URL de imagen encontrada: $imageUrl")
                                    images.add(B2File(
                                        fileName = currentKey,
                                        fileId = "",
                                        contentLength = 0,
                                        contentType = "image/jpeg",
                                        uploadTimestamp = System.currentTimeMillis()
                                    ).apply {
                                        this.imageUrl = imageUrl
                                    })
                                }
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
            
            Log.d(TAG, "Total de imágenes encontradas: ${images.size}")
            return images
            
        } catch (e: Exception) {
            Log.e(TAG, "Error al obtener imágenes: ${e.message}")
            Log.e(TAG, "Stack trace: ${e.stackTraceToString()}")
            return emptyList()
        }
    }
    
    /**
     * Parsea la respuesta XML de S3 para extraer archivos y prefijos
     */
    private fun parseXmlResponse(xmlContent: String, baseUrl: String, maxImages: Int, endpoint: String, bucketName: String): List<B2File> {
        val images = mutableListOf<B2File>()
        val prefixes = mutableListOf<String>()
        
        try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = true
            val parser = factory.newPullParser()
            parser.setInput(xmlContent.reader())
            
            var eventType = parser.eventType
            var currentKey: String? = null
            var currentLastModified: String? = null
            var currentSize: String? = null
            var currentContentType: String? = null
            var isInContents = false
            var isInPrefix = false
            
            while (eventType != XmlPullParser.END_DOCUMENT && images.size < maxImages) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "Contents" -> isInContents = true
                            "CommonPrefixes" -> isInPrefix = true
                            "Key" -> if (isInContents) currentKey = null
                            "LastModified" -> if (isInContents) currentLastModified = null
                            "Size" -> if (isInContents) currentSize = null
                            "Prefix" -> if (isInPrefix) prefixes.add(parser.nextText())
                        }
                    }
                    XmlPullParser.TEXT -> {
                        when {
                            isInContents && parser.name == "Key" -> currentKey = parser.text
                            isInContents && parser.name == "LastModified" -> currentLastModified = parser.text
                            isInContents && parser.name == "Size" -> currentSize = parser.text
                            isInContents && parser.name == "ContentType" -> currentContentType = parser.text
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "Contents") {
                            isInContents = false
                            
                            if (currentKey != null && 
                                (currentKey.endsWith(".jpg", true) || 
                                 currentKey.endsWith(".jpeg", true) || 
                                 currentKey.endsWith(".png", true))) {
                                
                                Log.d(TAG, "Encontrada imagen: $currentKey")
                                
                                val fileName = currentKey!!.substringAfterLast("/")
                                val timestamp = currentLastModified?.let {
                                    try {
                                        dateFormat.parse(it)?.time ?: System.currentTimeMillis()
                                    } catch (e: Exception) {
                                        System.currentTimeMillis()
                                    }
                                } ?: System.currentTimeMillis()
                                
                                val fileSize = currentSize?.toLongOrNull() ?: 0
                                val contentType = currentContentType ?: 
                                    when {
                                        fileName.endsWith(".jpg", true) || fileName.endsWith(".jpeg", true) -> "image/jpeg"
                                        fileName.endsWith(".png", true) -> "image/png"
                                        else -> "application/octet-stream"
                                    }
                                
                                // Construir URL completa para la imagen
                                val imageUrl = "https://$endpoint/file/$bucketName/${currentKey?.trim()?.replace(" ", "%20")}?noresize=1"
                                Log.d(TAG, "URL construida: $imageUrl")
                                
                                images.add(
                                    B2File(
                                        fileName = fileName,
                                        fileId = currentKey!!,
                                        contentType = contentType,
                                        contentLength = fileSize,
                                        uploadTimestamp = timestamp
                                    ).apply {
                                        this.imageUrl = imageUrl
                                    }
                                )
                            }
                            
                            currentKey = null
                            currentLastModified = null
                            currentSize = null
                            currentContentType = null
                        } else if (parser.name == "CommonPrefixes") {
                            isInPrefix = false
                        }
                    }
                }
                eventType = parser.next()
            }
            
            // Log de prefijos encontrados (carpetas)
            if (prefixes.isNotEmpty()) {
                Log.d(TAG, "Prefijos/carpetas encontrados: ${prefixes.size}")
                prefixes.forEach { prefix ->
                    Log.d(TAG, "Prefijo: $prefix")
                }
                
                // TODO: Opcionalmente se podría buscar en subcarpetas si no hay imágenes en la raíz
            }
            
            Log.d(TAG, "Total de imágenes encontradas: ${images.size}")
            return images
            
        } catch (e: Exception) {
            Log.e(TAG, "Error al parsear respuesta XML: ${e.message}")
            e.printStackTrace()
            return emptyList()
        }
    }
}

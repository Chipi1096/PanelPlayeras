package com.example.panelplayera.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class B2Repository(private val preferences: AppPreferences) {
    
    private val apiService: B2ApiService
    private val s3Helper = S3DirectAccessHelper()
    private val nativeHelper = B2NativeHelper()
    private val TAG = "B2Repository"
    
    // URL para API B2 estándar
    private val b2ApiBaseUrl = "https://api.backblazeb2.com/"
    
    init {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
        
        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
            
        val retrofit = Retrofit.Builder()
            .baseUrl(b2ApiBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            
        apiService = retrofit.create(B2ApiService::class.java)
    }
    
    fun getLatestImages(maxCount: Int = 20): Flow<List<B2File>> = flow {
        try {
            if (!preferences.isConfigured()) {
                Log.d(TAG, "No está configurado el bucket")
                emit(emptyList())
                return@flow
            }
            
            val bucketId = preferences.bucketId
            val bucketName = preferences.bucketName
            val endpoint = preferences.endpoint
            val applicationKeyId = preferences.applicationKeyId
            val applicationKey = preferences.applicationKey
            
            Log.d(TAG, "Obteniendo imágenes para bucket: $bucketName")
            
            if (applicationKeyId.isBlank() || applicationKey.isBlank()) {
                Log.e(TAG, "Credenciales no configuradas")
                emit(emptyList())
                return@flow
            }
            
            // Para minimizar transacciones, vamos directo al nativeHelper
            // y usamos 1 sola llamada para obtener las imágenes
            try {
                Log.d(TAG, "Obteniendo imágenes directamente del helper para minimizar transacciones")
                
                val images = nativeHelper.getImagesFromBucket(
                    bucketId = bucketId,
                    applicationKeyId = applicationKeyId,
                    applicationKey = applicationKey,
                    maxImages = maxCount,
                    forceRefresh = true,
                    bucketName = bucketName
                )
                
                // Emitir resultados inmediatamente
                if (images.isNotEmpty()) {
                    Log.d(TAG, "Imágenes obtenidas correctamente: ${images.size}")
                    emit(images)
                    return@flow
                } else {
                    Log.e(TAG, "No se encontraron imágenes en el bucket")
                    emit(emptyList())
                    return@flow
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error al obtener imágenes: ${e.message}")
                emit(emptyList())
                return@flow
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Error general: ${e.message}")
            emit(emptyList())
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Método para obtener el helper nativo de B2
     */
    fun getNativeHelper(): B2NativeHelper {
        return nativeHelper
    }
} 
package com.example.panelplayera.data

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class BucketInfo(
    val name: String,
    val bucketId: String,
    val bucketName: String,
    val endpoint: String = "f004.backblazeb2.com",
    val applicationKeyId: String = "",
    val applicationKey: String = "",
    val provider: StorageProvider = StorageProvider.B2,
    // Campos para NAS
    val nasHost: String = "",
    val nasPort: Int = 22,
    val nasUsername: String = "",
    val nasPassword: String = "",
    val nasQuickConnectId: String = "",
    val nasBaseFolder: String = "PlayeraCap/linea_1",
    // Si está vacío, se calculará como /homes/<usuario>/<nasBaseFolder>/images
    val nasRemoteDir: String = ""
)

class BucketManager(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    
    var bucketList: List<BucketInfo>
        get() {
            val bucketsJson = prefs.getString(KEY_BUCKETS, null) ?: return emptyList()
            val type = object : TypeToken<List<BucketInfo>>() {}.type
            return gson.fromJson(bucketsJson, type) ?: emptyList()
        }
        set(value) {
            val bucketsJson = gson.toJson(value)
            prefs.edit { putString(KEY_BUCKETS, bucketsJson) }
        }
    
    var selectedBucketIndex: Int
        get() = prefs.getInt(KEY_SELECTED_BUCKET, -1)
        set(value) = prefs.edit { putInt(KEY_SELECTED_BUCKET, value) }
    
    val hasSelectedBucket: Boolean
        get() = selectedBucketIndex >= 0 && selectedBucketIndex < bucketList.size
    
    val selectedBucket: BucketInfo?
        get() = if (hasSelectedBucket) bucketList[selectedBucketIndex] else null
    
    /**
     * Agrega un nuevo bucket a la lista o actualiza uno existente con el mismo nombre
     */
    fun addOrUpdateBucket(bucket: BucketInfo) {
        val currentList = bucketList.toMutableList()
        val existingIndex = currentList.indexOfFirst { it.name == bucket.name }
        
        if (existingIndex >= 0) {
            currentList[existingIndex] = bucket
        } else {
            currentList.add(bucket)
        }
        
        bucketList = currentList
    }
    
    /**
     * Reinicia completamente la lista de buckets con los valores proporcionados
     */
    fun resetBuckets(defaultBuckets: List<BucketInfo>) {
        // Borrar datos previos
        prefs.edit { 
            clear() // Borra todas las preferencias
            apply()
        }
        
        // Establecer nuevos buckets
        bucketList = defaultBuckets
        
        // Si hay al menos un bucket, seleccionar el primero
        if (defaultBuckets.isNotEmpty()) {
            selectedBucketIndex = 0
        }
    }
    
    /**
     * Inicializa la lista con buckets por defecto si está vacía
     */
    fun initializeDefaultBucketsIfEmpty(defaultBuckets: List<BucketInfo>) {
        if (bucketList.isEmpty()) {
            bucketList = defaultBuckets
        }
    }
    
    /**
     * Elimina un bucket por índice
     */
    fun deleteBucketAt(index: Int) {
        val currentList = bucketList.toMutableList()
        if (index in currentList.indices) {
            currentList.removeAt(index)
            bucketList = currentList
            // Si el bucket eliminado era el seleccionado, resetear selección
            if (selectedBucketIndex >= currentList.size) {
                selectedBucketIndex = if (currentList.isNotEmpty()) 0 else -1
            }
        }
    }
    
    /**
     * Edita la información de un bucket en un índice específico
     */
    fun editBucketAt(index: Int, newBucket: BucketInfo) {
        val currentList = bucketList.toMutableList()
        if (index in currentList.indices) {
            currentList[index] = newBucket
            bucketList = currentList
        }
    }
    
    companion object {
        private const val PREFS_NAME = "bucket_manager_prefs"
        private const val KEY_BUCKETS = "buckets"
        private const val KEY_SELECTED_BUCKET = "selected_bucket_index"
    }
} 
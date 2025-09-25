package com.example.panelplayera.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.FileOutputStream

class LocalBucketRepository(private val context: Context) {
    
    private val TAG = "LocalBucketRepository"
    
    fun getLatestImages(bucketName: String, maxCount: Int = 10): Flow<List<B2File>> = flow {
        try {
            Log.d(TAG, "Obteniendo imágenes locales para bucket: $bucketName")
            
            // Crear directorio si no existe
            val bucketDir = File(context.getExternalFilesDir(null), bucketName)
            if (!bucketDir.exists()) {
                bucketDir.mkdirs()
                Log.d(TAG, "Directorio creado: ${bucketDir.absolutePath}")
                
                // Si es un bucket nuevo, crear algunas imágenes de ejemplo
                createSampleImages(bucketDir)
            }
            
            // Obtener lista de archivos
            val files = bucketDir.listFiles { file -> 
                file.isFile && isImageFile(file.name)
            }?.sortedByDescending { it.lastModified() }?.take(maxCount) ?: emptyList()
            
            Log.d(TAG, "Archivos encontrados: ${files.size}")
            
            // Convertir a B2File
            val imageFiles = files.map { file ->
                B2File(
                    fileName = file.name,
                    fileId = file.absolutePath,
                    contentType = "image/jpeg", // Asumimos que son imágenes JPEG
                    contentLength = file.length(),
                    uploadTimestamp = file.lastModified(),
                    imageUrl = "file://${file.absolutePath}"
                )
            }
            
            Log.d(TAG, "Total imágenes encontradas: ${imageFiles.size}")
            emit(imageFiles)
        } catch (e: Exception) {
            Log.e(TAG, "Excepción al obtener imágenes locales: ${e.message}", e)
            e.printStackTrace()
            emit(emptyList())
        }
    }.flowOn(Dispatchers.IO)
    
    private fun isImageFile(fileName: String): Boolean {
        val lowerCaseName = fileName.lowercase()
        return lowerCaseName.endsWith(".jpg") || 
               lowerCaseName.endsWith(".jpeg") || 
               lowerCaseName.endsWith(".png") || 
               lowerCaseName.endsWith(".gif") || 
               lowerCaseName.endsWith(".webp")
    }
    
    private fun createSampleImages(bucketDir: File) {
        Log.d(TAG, "Creando imágenes de ejemplo en ${bucketDir.absolutePath}")
        
        // Crear 5 imágenes de ejemplo con diferentes tamaños y colores
        for (i in 1..5) {
            val fileName = "imagen_ejemplo_$i.jpg"
            val file = File(bucketDir, fileName)
            
            // Crear una imagen real de prueba
            createTestImage(file, i)
            
            Log.d(TAG, "Imagen de ejemplo creada: ${file.absolutePath}")
        }
    }
    
    private fun createTestImage(file: File, index: Int) {
        try {
            // Crear un bitmap de 800x600 píxeles
            val width = 800
            val height = 600
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            
            // Definir colores para cada imagen
            val backgroundColor = when (index % 5) {
                0 -> Color.rgb(255, 200, 200) // Rojo claro
                1 -> Color.rgb(200, 255, 200) // Verde claro
                2 -> Color.rgb(200, 200, 255) // Azul claro
                3 -> Color.rgb(255, 255, 200) // Amarillo claro
                else -> Color.rgb(255, 200, 255) // Rosa claro
            }
            
            // Dibujar fondo
            canvas.drawColor(backgroundColor)
            
            // Dibujar un rectángulo en el centro
            val paint = Paint().apply {
                color = Color.BLACK
                style = Paint.Style.STROKE
                strokeWidth = 10f
            }
            
            val rect = Rect(width / 4, height / 4, width * 3 / 4, height * 3 / 4)
            canvas.drawRect(rect, paint)
            
            // Dibujar texto
            val textPaint = Paint().apply {
                color = Color.BLACK
                textSize = 60f
                isAntiAlias = true
            }
            
            val text = "Imagen de Prueba $index"
            val textBounds = Rect()
            textPaint.getTextBounds(text, 0, text.length, textBounds)
            
            val textX = (width - textBounds.width()) / 2f
            val textY = height / 2f
            
            canvas.drawText(text, textX, textY, textPaint)
            
            // Guardar el bitmap como JPEG
            val outputStream = FileOutputStream(file)
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
            outputStream.flush()
            outputStream.close()
            
            // Liberar recursos
            bitmap.recycle()
            
            Log.d(TAG, "Imagen de prueba creada exitosamente: ${file.absolutePath}")
        } catch (e: Exception) {
            Log.e(TAG, "Error al crear imagen de prueba: ${e.message}", e)
            // En caso de error, crear un archivo de texto como respaldo
            file.writeText("Esta es una imagen de ejemplo $index\nCreada el: ${System.currentTimeMillis()}")
        }
    }
} 
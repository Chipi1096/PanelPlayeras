package com.example.panelplayera.data

/**
 * Configuraciones centralizadas para optimizar el rendimiento y estabilidad de la app
 */
object AppConfig {
    
    // Configuraciones de memoria
    const val MAX_IMAGES_IN_MEMORY = 50
    const val MAX_CACHE_SIZE_MB = 200
    const val IMAGE_CACHE_DURATION_HOURS = 24
    
    // Configuraciones de red
    const val NETWORK_TIMEOUT_SECONDS = 30
    const val MAX_RETRY_ATTEMPTS = 3
    const val RETRY_DELAY_MS = 5000L
    
    // Configuraciones de SFTP
    const val SFTP_CONNECT_TIMEOUT_MS = 30000
    const val SFTP_SESSION_TIMEOUT_MS = 30000
    const val SFTP_MAX_DEPTH = 10
    const val SFTP_MAX_FILES_PER_SEARCH = 10000
    const val SFTP_OPTIMIZED_SEARCH_LIMIT = 100 // Límite para búsqueda optimizada por fecha
    
    // Configuraciones de actualización
    const val MIN_AUTO_UPDATE_INTERVAL_MS = 10000L // 10 segundos mínimo
    const val DEFAULT_AUTO_UPDATE_INTERVAL_MS = 30000L // 30 segundos por defecto
    const val MAX_AUTO_UPDATE_INTERVAL_MS = 300000L // 5 minutos máximo
    
    // Configuraciones de UI
    const val MIN_DISPLAY_DURATION_MS = 2000L // 2 segundos mínimo
    const val DEFAULT_DISPLAY_DURATION_MS = 5000L // 5 segundos por defecto
    const val MAX_DISPLAY_DURATION_MS = 30000L // 30 segundos máximo
    
    // Configuraciones de logging
    const val ENABLE_DETAILED_LOGGING = true // Cambiar a true para debug
    const val LOG_RETENTION_DAYS = 7
    
    // Configuraciones de seguridad
    const val MAX_PASSWORD_LENGTH = 128
    const val MIN_PASSWORD_LENGTH = 1
    
    // Configuraciones de archivos
    val SUPPORTED_IMAGE_EXTENSIONS = setOf(
        ".jpg", ".jpeg", ".png", ".webp", ".gif", ".bmp"
    )
    
    val SUPPORTED_IMAGE_MIME_TYPES = setOf(
        "image/jpeg", "image/png", "image/webp", "image/gif", "image/bmp"
    )
    
    // Configuraciones de rendimiento
    const val ENABLE_IMAGE_COMPRESSION = false
    const val ENABLE_LAZY_LOADING = true
    const val ENABLE_MEMORY_OPTIMIZATION = true
    
    /**
     * Valida si un intervalo de actualización es válido
     */
    fun isValidUpdateInterval(interval: Long): Boolean {
        return interval in MIN_AUTO_UPDATE_INTERVAL_MS..MAX_AUTO_UPDATE_INTERVAL_MS
    }
    
    /**
     * Valida si una duración de visualización es válida
     */
    fun isValidDisplayDuration(duration: Long): Boolean {
        return duration in MIN_DISPLAY_DURATION_MS..MAX_DISPLAY_DURATION_MS
    }
    
    /**
     * Obtiene el intervalo de actualización por defecto
     */
    fun getDefaultUpdateInterval(): Long = DEFAULT_AUTO_UPDATE_INTERVAL_MS
    
    /**
     * Obtiene la duración de visualización por defecto
     */
    fun getDefaultDisplayDuration(): Long = DEFAULT_DISPLAY_DURATION_MS
}

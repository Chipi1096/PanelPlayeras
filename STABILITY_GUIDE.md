# Guía de Estabilidad - Panel Playera

## Optimizaciones Implementadas para Evitar Cierres

### 1. Gestión de Memoria
- **Límite de imágenes en memoria**: Máximo 15 imágenes (reducido de 20)
- **Garbage Collection**: Forzado después de limpiar listas
- **Limpieza de recursos**: Listas limpiadas antes de nuevas cargas

### 2. Manejo de Conexiones
- **Mutex para operaciones concurrentes**: Evita múltiples conexiones simultáneas
- **Timeouts configurados**: 30 segundos para conexiones SFTP y HTTP
- **Cleanup robusto**: Siempre se desconectan sesiones y canales

### 3. Manejo de Errores
- **Exception Handler**: Captura excepciones no manejadas en corrutinas
- **Reintentos automáticos**: Máximo 3 intentos con delay de 5 segundos
- **Mensajes de error específicos**: Diferentes mensajes según el tipo de error

### 4. Configuraciones de Red
- **Keep-alive**: Configurado para mantener conexiones activas
- **MaxAuthTries**: Limitado a 3 intentos de autenticación
- **ServerAliveInterval**: 60 segundos para detectar conexiones muertas

### 5. Optimizaciones de UI
- **Operaciones asíncronas**: Todas las operaciones de red en background
- **Actualizaciones atómicas**: Estado actualizado de forma atómica
- **Cancelación de jobs**: Jobs cancelados al cambiar de bucket

## Configuraciones Recomendadas

### Para Uso Continuo (Varias Horas)
1. **Modo de actualización**: Manual (recomendado) o Automático con intervalo mínimo de 30 segundos
2. **Duración de visualización**: 5-10 segundos por imagen
3. **Conexión de red**: WiFi estable o Ethernet

### Para Redes Inestables
1. **Intervalo de actualización**: 60 segundos o más
2. **Reintentos**: Habilitados (máximo 3)
3. **Timeouts**: 30 segundos

## Monitoreo de Recursos

### Logs a Observar
- `B2ViewModel`: Operaciones de carga y cambios de estado
- `SynologyNasHelper`: Conexiones SFTP y errores de red
- `B2NativeHelper`: Conexiones HTTP y autenticación

### Indicadores de Problemas
- **Memoria alta**: Logs de garbage collection frecuentes
- **Conexiones lentas**: Timeouts en logs de red
- **Errores repetitivos**: Múltiples reintentos fallidos

## Solución de Problemas

### Si la App se Cierra Inesperadamente
1. **Verificar logs**: Buscar errores de memoria o red
2. **Reiniciar app**: Limpia el estado y reconecta
3. **Verificar red**: Asegurar conectividad estable
4. **Reducir carga**: Menos imágenes o intervalo más largo

### Si las Imágenes No se Actualizan
1. **Verificar credenciales**: NAS o B2 configurados correctamente
2. **Verificar conectividad**: Ping al servidor
3. **Reintentar manualmente**: Usar botón de actualización
4. **Verificar logs**: Buscar errores específicos

## Configuraciones de Rendimiento

### AppConfig.kt
```kotlin
// Memoria
MAX_IMAGES_IN_MEMORY = 15
MAX_CACHE_SIZE_MB = 100

// Red
NETWORK_TIMEOUT_SECONDS = 30
MAX_RETRY_ATTEMPTS = 3

// SFTP
SFTP_CONNECT_TIMEOUT_MS = 30000
SFTP_MAX_DEPTH = 10
```

### Recomendaciones para Producción
1. **Monitoreo continuo**: Verificar logs regularmente
2. **Backup de configuración**: Guardar configuraciones importantes
3. **Pruebas de conectividad**: Verificar acceso a NAS/B2 antes de usar
4. **Actualizaciones**: Mantener la app actualizada

## Contacto y Soporte
Para problemas de estabilidad, revisar:
1. Logs de la aplicación
2. Configuración de red
3. Estado del servidor (NAS/B2)
4. Recursos del dispositivo

# Industrial Image Viewer 📸

**Aplicación Android para cartelería/visor industrial**, diseñada para mostrar siempre las imágenes más recientes de **Synology NAS (SFTP)** y **Backblaze B2**, funcionando 24/7, con manejo de picos de hasta 10,000 imágenes por línea y recuperación automática ante fallas.

---

## 🚀 Elevator Pitch

- Visor industrial de imágenes actualizado automáticamente.  
- Compatible con **NAS y Backblaze B2**.  
- Escalable a miles de imágenes por línea de producción (`linea_1` … `linea_10`).  
- Resiliente: recupera conexión ante fallas de red o credenciales.  
- UI **Jetpack Compose** configurable y sencilla.

---

## ✨ Qué hace bien

- Muestra las imágenes más recientes por línea de producción.  
- Soporta múltiples proveedores de almacenamiento.  
- Escalable y optimizado para búsqueda por fecha.  
- Funcionamiento continuo sin bloquear la UI; limpieza de recursos automática.

---

## 🏗 Arquitectura

- **UI (Jetpack Compose)**: listas, diálogos, acciones de añadir/editar buckets.  
- **Capa de estado (ViewModel)**: `B2ViewModel` maneja flujo, valida credenciales, limita concurrencia con `Mutex`, gestiona reintentos.  
- **Capa de datos**:
  - `SynologyNasHelper` (SFTP/JSch): conexión robusta, traversal recursivo, listado y descarga.  
  - `B2NativeHelper` (Backblaze B2): autenticación y listado de objetos.  
  - `BucketInfo`: configuración por fuente.  
- **Configuración central**: `AppConfig.kt` (límites de memoria, network timeouts, parámetros SFTP, logging y retry).  
- **Cache local**: control de memoria y limpieza automática para evitar OOM.

---

## 🔄 Flujo de datos (simplificado)

1. Usuario selecciona proveedor y línea en `AddBucketDialog`.  
2. `B2ViewModel` valida y construye rutas efectivas, serializando acceso con `Mutex`.  
3. Helper correspondiente lista imágenes (NAS o B2).  
4. Se descargan solo las más recientes, se cachean y se publican a la UI.  
5. Ciclo continuo con reintentos, backoff y limpieza.

---

## 🛠 Tecnologías y librerías

- **Kotlin + Coroutines**: `SupervisorJob`, `CoroutineExceptionHandler`, concurrencia estructurada.  
- **Jetpack Compose**: `Dialog`, `Card`, `Column`, `Row`, `Button`, `OutlinedTextField`, `DropdownMenu`.  
- **Architecture Components**: `ViewModel`, `StateFlow` / `MutableState`.  
- **SFTP (JSch)**: `Session`/`ChannelSftp`, traversal recursivo, timeouts, keepalive.  
- **Backblaze B2**: autenticación y listado nativo.  
- **Gradle (KTS) + Version Catalog**: `libs.versions.toml` para consistencia de dependencias.  
- **Logging**: `ENABLE_DETAILED_LOGGING` para diagnósticos en campo.  
- **Configuración central**: límites de memoria, retries, timeouts (`AppConfig.kt`).

---

## ⚡ Retos de ingeniería

- **Rendimiento >10,000 imágenes**: búsqueda optimizada por fecha y directorios recientes.  
- **Estabilidad 24/7**: `Mutex` + reintentos con backoff + `SupervisorJob`.  
- **Variabilidad SFTP**: múltiples listados con filtrado y logs detallados.  
- **Memoria controlada**: límite de imágenes en memoria y limpieza de caché.

---

## 🔒 Seguridad y redes

- NAS via SFTP (usuario/clave); soporte para VPN/túneles/HTTPS.  
- Mantiene calidad de imágenes sin compresión.  

---

## 🎯 Por qué interesa a un reclutador

- Proyecto real de integración **on-premise + cloud**.  
- Diseño robusto orientado a **producción**: resiliencia, observabilidad y escalabilidad.  
- Uso de Android moderno: Compose + Coroutines + ViewModel.  
- Solución a problemas complejos de SFTP/NAS con ingeniería cuidadosa y logs.

---

## 🌱 Posibles mejoras futuras

- Paginación/streaming progresivo para NAS muy grandes.  
- Métricas y trazas (OpenTelemetry) y logs persistentes con rotación.  
- Keychain/biometría para credenciales.  
- Configuración remota y feature flags.  
- Previsualización/thumbnailing en background.

---

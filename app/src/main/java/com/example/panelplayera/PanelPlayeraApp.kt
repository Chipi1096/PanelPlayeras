package com.example.panelplayera

import android.app.Application
import android.util.Log
import com.example.panelplayera.data.AppPreferences
import com.example.panelplayera.data.BucketInfo
import com.example.panelplayera.data.BucketManager
import com.example.panelplayera.data.B2NativeHelper
import com.example.panelplayera.data.StorageProvider

class PanelPlayeraApp : Application() {
    
    // Propiedades compartidas a nivel de aplicación
    lateinit var appPreferences: AppPreferences
        private set
        
    lateinit var bucketManager: BucketManager
        private set
    
    lateinit var b2NativeHelper: B2NativeHelper
        private set
    
    override fun onCreate() {
        super.onCreate()
        
        // Inicializar preferencias
        appPreferences = AppPreferences(this)
        
        // Inicializar gestor de buckets
        bucketManager = BucketManager(this)
        
        // Solo inicializar los buckets por defecto si la lista está vacía
        initializeDefaultBucketsIfNeeded()
        
        // Inicializar B2NativeHelper
        b2NativeHelper = B2NativeHelper()
        
        Log.d("PanelPlayeraApp", "Inicialización completada")
        Log.d("PanelPlayeraApp", "Buckets cargados: ${bucketManager.bucketList.size}")
    }
    
    private fun initializeDefaultBucketsIfNeeded() {
        val buckets = listOf(
            BucketInfo(
                name = "ProduccionPlayeras",
                bucketId = "f8dec60ffe442c0d9b57041d",
                bucketName = "ProduccionPlayeras",
                endpoint = "s3.us-east-005.backblazeb2.com",
                applicationKeyId = "0058e6fe4cdb74d0000000005",
                applicationKey = "K005Zd/DhPWBWf589nNkgq4uGhquxDs",
                provider = StorageProvider.B2
            ),
            BucketInfo(
                name = "NAS Local",
                bucketId = "nas",
                bucketName = "nas",
                endpoint = "sftp",
                provider = StorageProvider.NAS,
                nasHost = "192.168.100.78",
                nasPort = 22,
                nasUsername = "EstampadosSC",
                nasPassword = "NAS_Txt!2025",
                nasQuickConnectId = "EstampadosSC",
                nasBaseFolder = "PlayeraCap/linea_1",
                nasRemoteDir = "/homes/EstampadosSC/PlayeraCap/linea_1"
            )
        )
        bucketManager.initializeDefaultBucketsIfEmpty(buckets)
    }
} 
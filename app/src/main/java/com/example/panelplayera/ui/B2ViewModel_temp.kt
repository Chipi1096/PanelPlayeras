package com.example.panelplayera.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.panelplayera.data.AppPreferences
import com.example.panelplayera.data.B2File
import com.example.panelplayera.data.B2Repository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class B2ViewModel_temp(application: Application) : AndroidViewModel(application) {
    
    // Inicialización explícita de todas las propiedades
    private val preferences: AppPreferences = AppPreferences(application)
    private val repository: B2Repository = B2Repository(preferences)
    
    private val _uiState: MutableStateFlow<B2ViewState> = MutableStateFlow(B2ViewState())
    val uiState: StateFlow<B2ViewState> = _uiState
    
    private var currentIndex: Int = 0
    private var isPolling: Boolean = false
    private var isShowingSlideshow: Boolean = false
    
    init {
        _uiState.update { it.copy(
            isConfigured = preferences.isConfigured(),
            bucketName = preferences.bucketName,
            bucketId = preferences.bucketId,
            endpoint = preferences.endpoint
        ) }
        
        if (preferences.isConfigured()) {
            startImagesPolling()
        }
    }
    
    fun startImagesPolling() {
        if (isPolling) return
        isPolling = true
        
        viewModelScope.launch {
            while (isPolling) {
                loadLatestImages()
                delay(preferences.refreshInterval)
            }
        }
        
        if (!isShowingSlideshow) {
            startImageSlideshow()
        }
    }
    
    private fun startImageSlideshow() {
        isShowingSlideshow = true
        viewModelScope.launch {
            while (isShowingSlideshow) {
                updateCurrentImage()
                delay(preferences.displayDuration)
            }
        }
    }
    
    fun saveConfiguration(bucketName: String, bucketId: String, endpoint: String) {
        preferences.bucketName = bucketName
        preferences.bucketId = bucketId
        preferences.endpoint = endpoint
        
        _uiState.update { it.copy(
            isConfigured = true,
            bucketName = bucketName,
            bucketId = bucketId,
            endpoint = endpoint
        ) }
        
        if (!isPolling) {
            startImagesPolling()
        } else {
            loadLatestImages()
        }
    }
    
    private fun loadLatestImages() {
        viewModelScope.launch {
            repository.getLatestImages(20).collectLatest { images ->
                _uiState.update { state ->
                    state.copy(
                        images = images,
                        isLoading = false,
                        error = if (images.isEmpty() && preferences.isConfigured()) "No se encontraron imágenes" else null
                    )
                }
                if (images.isNotEmpty() && _uiState.value.currentImage == null) {
                    updateCurrentImage()
                }
            }
        }
    }
    
    private fun updateCurrentImage() {
        val images = _uiState.value.images
        if (images.isNotEmpty()) {
            currentIndex = (currentIndex + 1) % images.size
            _uiState.update { state -> 
                state.copy(currentImage = images[currentIndex])
            }
        }
    }
    
    override fun onCleared() {
        super.onCleared()
        isPolling = false
        isShowingSlideshow = false
    }
} 
package com.example.panelplayera.data

import com.google.gson.annotations.SerializedName

data class B2FileListResponse(
    @SerializedName("files") val files: List<B2File> = emptyList(),
    @SerializedName("nextFileName") val nextFileName: String? = null
)

data class B2File(
    @SerializedName("fileName") val fileName: String,
    @SerializedName("fileId") val fileId: String,
    @SerializedName("contentType") val contentType: String,
    @SerializedName("contentLength") val contentLength: Long,
    @SerializedName("uploadTimestamp") val uploadTimestamp: Long,
    var imageUrl: String = ""
) {
    val isImage: Boolean
        get() = contentType.startsWith("image/")
} 
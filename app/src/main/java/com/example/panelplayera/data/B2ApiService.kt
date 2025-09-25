package com.example.panelplayera.data

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

interface B2ApiService {
    @GET
    suspend fun listFiles(
        @Url url: String,
        @Query("bucketId") bucketId: String,
        @Query("maxFileCount") maxFileCount: Int = 100
    ): Response<B2FileListResponse>
} 
package com.example.tonight.feature.auth.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface CatalogApi {

    @GET("cities")
    suspend fun getCities(
        @Query("search") search: String? = null,
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Long? = null,
    ): List<CityDto>
}

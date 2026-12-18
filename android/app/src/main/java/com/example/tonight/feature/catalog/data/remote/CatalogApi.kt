package com.example.tonight.feature.catalog.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface CatalogApi {

    @GET("cities")
    suspend fun getCities(
        @Query("search") search: String? = null,
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Long? = null,
    ): List<CityDto>

    @GET("categories")
    suspend fun getCategories(): List<CategoryDto>

    @GET("interests")
    suspend fun getInterests(
        @Query("category_id") categoryId: Long
    ): List<InterestDto>
}

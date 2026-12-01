package com.example.tonight.feature.auth.data.repository

import com.example.tonight.feature.auth.data.mapper.toCategories
import com.example.tonight.feature.auth.data.mapper.toCities
import com.example.tonight.feature.auth.data.mapper.toInterests
import com.example.tonight.feature.auth.data.remote.CatalogApi
import com.example.tonight.feature.auth.domain.entities.CatalogResult
import com.example.tonight.feature.auth.domain.entities.Category
import com.example.tonight.feature.auth.domain.entities.City
import com.example.tonight.feature.auth.domain.entities.Interest
import com.example.tonight.feature.auth.domain.repository.CatalogRepository
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

class CatalogRepositoryImpl @Inject constructor(
    private val catalogApi: CatalogApi,
) : CatalogRepository {

    override suspend fun getCities(
        search: String?,
        limit: Int?,
        offset: Long?,
    ): CatalogResult<City> =
        try {
            val cities = catalogApi.getCities(search, limit, offset).toCities()
            CatalogResult.Success(cities)
        } catch (exception: HttpException) {
            when (exception.code()) {
                400 -> CatalogResult.Error.InvalidRequest
                in 500..599 -> CatalogResult.Error.Server
                else -> CatalogResult.Error.InvalidResponse
            }
        } catch (_: SerializationException) {
            CatalogResult.Error.InvalidResponse
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            CatalogResult.Error.Connection
        }

    override suspend fun getCategories(): CatalogResult<Category> =
        try {
            val categories = catalogApi.getCategories().toCategories()
            CatalogResult.Success(categories)
        } catch (exception: HttpException) {
            when (exception.code()) {
                400 -> CatalogResult.Error.InvalidRequest
                in 500..599 -> CatalogResult.Error.Server
                else -> CatalogResult.Error.InvalidResponse
            }
        } catch (_: SerializationException) {
            CatalogResult.Error.InvalidResponse
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            CatalogResult.Error.Connection
        }

    override suspend fun getInterests(
        categoryId: Long
    ): CatalogResult<Interest> =
        try {
            val interests = catalogApi.getInterests(categoryId = categoryId).toInterests()
            CatalogResult.Success(interests)
        } catch (exception: HttpException) {
            when (exception.code()) {
                400 -> CatalogResult.Error.InvalidRequest
                in 500..599 -> CatalogResult.Error.Server
                else -> CatalogResult.Error.InvalidResponse
            }
        } catch (_: SerializationException) {
            CatalogResult.Error.InvalidResponse
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            CatalogResult.Error.Connection
        }
}

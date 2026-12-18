package com.example.tonight.feature.catalog.data.repository

import com.example.tonight.feature.catalog.data.mapper.toCategories
import com.example.tonight.feature.catalog.data.mapper.toCities
import com.example.tonight.feature.catalog.data.mapper.toInterests
import com.example.tonight.feature.catalog.data.remote.CatalogApi
import com.example.tonight.feature.catalog.domain.model.Category
import com.example.tonight.feature.catalog.domain.model.City
import com.example.tonight.feature.catalog.domain.model.Interest
import com.example.tonight.feature.catalog.domain.repository.CatalogRepository
import com.example.tonight.feature.catalog.domain.result.CatalogResult
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

class CatalogRepositoryImpl @Inject constructor(
    private val catalogApi: CatalogApi,
) : CatalogRepository {

    override suspend fun getCities(
        search: String?,
        limit: Int?,
        offset: Long?,
    ): CatalogResult<City> = catalogRequest {
        catalogApi.getCities(search, limit, offset).toCities()
    }

    override suspend fun getCategories(): CatalogResult<Category> =
        catalogRequest {
            catalogApi.getCategories().toCategories()
        }

    override suspend fun getInterests(
        categoryId: Long
    ): CatalogResult<Interest> = catalogRequest {
        catalogApi.getInterests(categoryId).toInterests()
    }

    private suspend fun <T> catalogRequest(
        call: suspend () -> List<T>
    ): CatalogResult<T> =
        try {
            CatalogResult.Success(call())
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

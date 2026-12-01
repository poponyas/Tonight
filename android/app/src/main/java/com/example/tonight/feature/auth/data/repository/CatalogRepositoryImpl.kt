package com.example.tonight.feature.auth.data.repository

import com.example.tonight.feature.auth.data.mapper.toEntity
import com.example.tonight.feature.auth.data.remote.CatalogApi
import com.example.tonight.feature.auth.domain.entities.CitiesResult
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
    ): CitiesResult =
        try {
            val cities = catalogApi.getCities(search, limit, offset).toEntity()
            CitiesResult.Success(cities)
        } catch (exception: HttpException) {
            when (exception.code()) {
                400 -> CitiesResult.Error.InvalidRequest
                in 500..599 -> CitiesResult.Error.Server
                else -> CitiesResult.Error.InvalidResponse
            }
        } catch (_: SerializationException) {
            CitiesResult.Error.InvalidResponse
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            CitiesResult.Error.Connection
        }
}

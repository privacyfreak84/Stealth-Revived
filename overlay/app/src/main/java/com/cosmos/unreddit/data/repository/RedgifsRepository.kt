package com.cosmos.unreddit.data.repository

import com.cosmos.unreddit.data.remote.api.redgifs.RedgifsApi
import com.cosmos.unreddit.data.remote.api.redgifs.RedgifsToken
import com.cosmos.unreddit.data.remote.api.redgifs.model.Item
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RedgifsRepository @Inject constructor(
    private val redgifsApi: RedgifsApi,
    private val redgifsToken: RedgifsToken,
) {

    fun getRedgifsGif(id: String): Flow<Item> = flow {
        val customHeader = "https://www.redgifs.com/watch/$id"

        val item = try {
            redgifsApi.getGif(
                redgifsToken.userAgent,
                redgifsToken.getAuthorization(),
                customHeader,
                id,
            )
        } catch (error: HttpException) {
            if (error.code() != 401) throw error

            redgifsApi.getGif(
                redgifsToken.userAgent,
                redgifsToken.getAuthorization(forceRefresh = true),
                customHeader,
                id,
            )
        }

        emit(item)
    }
}

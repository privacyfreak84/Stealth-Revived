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

    fun getRedgifsGif(id: String): Flow<RedgifsMediaResult> = flow {
        val customHeader = "https://www.redgifs.com/watch/$id"

        var authorization = redgifsToken.getAuthorization()
        val item = try {
            redgifsApi.getGif(
                redgifsToken.userAgent,
                authorization,
                customHeader,
                id,
            )
        } catch (error: HttpException) {
            if (error.code() != 401) throw error

            authorization = redgifsToken.getAuthorization(forceRefresh = true)
            redgifsApi.getGif(
                redgifsToken.userAgent,
                authorization,
                customHeader,
                id,
            )
        }

        emit(RedgifsMediaResult(item, authorization))
    }
}

/** API response plus the temporary credential required by RedGIFs media delivery. */
data class RedgifsMediaResult(
    val item: Item,
    val authorization: String,
)

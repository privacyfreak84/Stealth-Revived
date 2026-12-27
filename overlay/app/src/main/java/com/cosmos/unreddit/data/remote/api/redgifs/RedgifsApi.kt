package com.cosmos.unreddit.data.remote.api.redgifs

import com.cosmos.unreddit.data.remote.api.redgifs.model.Item
import com.cosmos.unreddit.data.remote.api.redgifs.model.Token
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.Path

interface RedgifsApi {

    @Headers(
        "Referer: https://www.redgifs.com/",
        "Origin: https://www.redgifs.com",
        "Accept: application/json",
    )
    @GET("/v2/auth/temporary")
    suspend fun getTemporaryToken(
        @Header("User-Agent") userAgent: String,
    ): Token

    @Headers(
        "Referer: https://www.redgifs.com/",
        "Origin: https://www.redgifs.com",
        "Content-Type: application/json",
        "Accept: application/json",
    )
    @GET("/v2/gifs/{id}")
    suspend fun getGif(
        @Header("User-Agent") userAgent: String,
        @Header("authorization") authorization: String,
        @Header("x-customheader") customHeader: String,
        @Path("id") id: String,
    ): Item

    companion object {
        const val BASE_URL = "https://api.redgifs.com/"
    }
}

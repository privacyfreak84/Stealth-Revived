package com.cosmos.unreddit.data.remote.api.redgifs

import android.content.Context
import android.webkit.WebSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RedgifsToken @Inject constructor(
    private val redgifsApi: RedgifsApi,
    @ApplicationContext private val context: Context,
) {

    private val tokenMutex = Mutex()
    private var token: String? = null

    /** Use the device's current WebView UA instead of the upstream's obsolete Firefox 15 UA. */
    val userAgent: String by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        WebSettings.getDefaultUserAgent(context)
    }

    suspend fun getAuthorization(forceRefresh: Boolean = false): String {
        tokenMutex.lock()
        try {
            if (forceRefresh) token = null

            val value = token?.takeIf { it.isNotBlank() }
                ?: redgifsApi.getTemporaryToken(userAgent).token.also { token = it }

            return "Bearer $value"
        } finally {
            tokenMutex.unlock()
        }
    }
}

package com.example.miniwms

import com.example.miniwms.data.remote.SessionExpiryInterceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionExpiryInterceptorTest {
    @Test
    fun reportsTheBearerUsedByAnExpiredRequest() {
        assertEquals(listOf("Bearer sample"), notifications("/api/transactions", 401, "Bearer sample"))
    }

    @Test
    fun leavesPermissionAndLoginErrorsToTheCurrentScreen() {
        assertEquals(emptyList<String>(), notifications("/api/locations", 403, "Bearer sample"))
        assertEquals(emptyList<String>(), notifications("/api/login", 401))
        assertEquals(emptyList<String>(), notifications("/api/logout", 401, "Bearer sample"))
    }

    private fun notifications(path: String, status: Int, authorization: String? = null): List<String> {
        val events = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor(SessionExpiryInterceptor { events.add(it) })
            .addInterceptor { chain ->
                // 模擬応答を返すので、端末やLaravelを起動せずに通信の判定を確認できる。
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(status)
                    .message("Test response")
                    .body("{}".toResponseBody())
                    .build()
            }
            .build()
        val request = Request.Builder().url("http://127.0.0.1$path").apply {
            authorization?.let { header("Authorization", it) }
        }.build()

        client.newCall(request).execute().use { assertEquals(status, it.code) }
        return events
    }
}

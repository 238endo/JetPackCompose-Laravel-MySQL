// 共通の通信処理で、ログイン中のAPIが401を返したときだけ画面へ通知する。
package com.example.miniwms.data.remote

import okhttp3.Interceptor
import okhttp3.Response

internal class SessionExpiryInterceptor(private val onExpired: (String) -> Unit) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        val authorization = request.header("Authorization")
        // ログイン時の401にはBearerがなく、ログアウト時の401はログアウト画面側で処理する。
        if (response.code == 401 && authorization?.startsWith("Bearer ") == true &&
            request.url.encodedPath != "/api/logout"
        ) {
            onExpired(authorization)
        }
        return response
    }
}

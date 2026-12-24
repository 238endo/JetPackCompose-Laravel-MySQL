// ログアウトAPI（API002）。成功は204で本文がないため、Response<Unit>で状態だけを受け取る。
package com.example.miniwms.data.remote

import retrofit2.Response
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

interface LogoutApi {
    @Headers("Accept: application/json")
    @POST("api/logout")
    suspend fun logout(@Header("Authorization") authorization: String): Response<Unit>
}
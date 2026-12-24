// 操作IDで保存済みの結果を確認するAPI。成功時の応答は更新APIと同じ形。
package com.example.miniwms.data.remote

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.Path

interface OperationApi {
    @Headers("Accept: application/json")
    @GET("api/operations/{operationId}")
    suspend fun show(
        @Header("Authorization") authorization: String,
        @Path("operationId") operationId: String
    ): StockChangeResponse
}
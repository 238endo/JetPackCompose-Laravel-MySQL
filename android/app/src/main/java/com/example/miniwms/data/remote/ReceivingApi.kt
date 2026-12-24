// 入庫・出庫のURLと、両方で使う送信項目・変更前後の在庫数の形式を定義する。
package com.example.miniwms.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

data class StockChangeRequest(
    @SerializedName("operation_id") val operationId: String,
    @SerializedName("product_code") val productCode: String,
    @SerializedName("location_code") val locationCode: String,
    val quantity: Int
)

data class StockChangeResponse(val data: StockChangeData)
data class StockChangeData(val changes: List<StockChange>)
data class StockChange(val before: Int, val after: Int)

interface ReceivingApi {
    @Headers("Accept: application/json")
    @POST("api/receivings")
    suspend fun receive(
        @Header("Authorization") authorization: String,
        @Body request: StockChangeRequest
    ): StockChangeResponse
}

interface ShippingApi {
    @Headers("Accept: application/json")
    @POST("api/shippings")
    suspend fun ship(
        @Header("Authorization") authorization: String,
        @Body request: StockChangeRequest
    ): StockChangeResponse
}

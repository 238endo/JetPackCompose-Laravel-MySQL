// 在庫移動APIのURLと送信項目を定義する。応答は入庫・出庫と同じ形で、移動元・移動先の順に2件返る。
package com.example.miniwms.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

data class TransferRequest(
    @SerializedName("operation_id") val operationId: String,
    @SerializedName("product_code") val productCode: String,
    @SerializedName("from_location_code") val fromLocationCode: String,
    @SerializedName("to_location_code") val toLocationCode: String,
    val quantity: Int
)

interface TransferApi {
    @Headers("Accept: application/json")
    @POST("api/transfers")
    suspend fun transfer(
        @Header("Authorization") authorization: String,
        @Body request: TransferRequest
    ): StockChangeResponse
}
// 入庫訂正でLaravelに送る５項目と、確定APIのURLを定義する。
package com.example.miniwms.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

data class CorrectionRequest(
    @SerializedName("operation_id") val operationId: String,
    @SerializedName("original_transaction_id") val originalTransactionId: Long,
    @SerializedName("corrected_quantity") val correctedQuantity: Int,
    @SerializedName("correction_reason") val correctionReason: String,
    @SerializedName("expected_version") val expectedVersion: Long
)

interface CorrectionApi {
    @Headers("Accept: application/json")
    @POST("api/corrections")
    suspend fun correct(
        @Header("Authorization") authorization: String,
        @Body request: CorrectionRequest
    ): StockChangeResponse
}

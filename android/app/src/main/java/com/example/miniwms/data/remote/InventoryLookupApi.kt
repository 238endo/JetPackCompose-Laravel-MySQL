// 現在庫の検索、履歴一覧、履歴詳細のAPIと受信するJSONの形を定義する。
package com.example.miniwms.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query

data class InventoryLookupResponse<T>(val data: T)

data class LookupOptions(val products: List<LookupOption>, val locations: List<LookupOption>)
data class LookupOption(val code: String, val name: String)

data class StockResult(
    val items: List<StockItem>,
    @SerializedName("total_quantity") val totalQuantity: Long?
)

data class StockItem(
    @SerializedName("product_code") val productCode: String,
    @SerializedName("product_name") val productName: String,
    @SerializedName("location_code") val locationCode: String,
    @SerializedName("location_name") val locationName: String,
    val quantity: Int
)

data class HistoryItem(
    val id: Long,
    @SerializedName("operation_type") val operationType: String,
    @SerializedName("created_at") val createdAt: String,
    val user: HistoryUser,
    @SerializedName("product_code") val productCode: String,
    @SerializedName("product_name") val productName: String,
    @SerializedName("location_code") val locationCode: String,
    @SerializedName("quantity_change") val quantityChange: Int,
    @SerializedName("correction_reason") val correctionReason: String?,
    @SerializedName("related_transaction_ids") val relatedTransactionIds: List<Long>?,
    // 元の入庫数に、これまでの訂正を反映した数量。
    @SerializedName("effective_quantity") val effectiveQuantity: Int? = null,

    // この商品が指定された棚に今ある数量。
    @SerializedName("quantity") val currentQuantity: Int? = null,

    // 在庫が更新されるたびに増える番号。
    val version: Long? = null
)

data class HistoryUser(val name: String)

interface InventoryLookupApi {
    @Headers("Accept: application/json")
    @GET("api/inventory-options")
    suspend fun options(
        @Header("Authorization") authorization: String,
        @Query("receivable") receivable: Boolean? = null
    ): InventoryLookupResponse<LookupOptions>

    @Headers("Accept: application/json")
    @GET("api/inventories")
    suspend fun stocks(
        @Header("Authorization") authorization: String,
        @Query("product_code") productCode: String?,
        @Query("location_code") locationCode: String?
    ): InventoryLookupResponse<StockResult>

    @Headers("Accept: application/json")
    @GET("api/transactions")
    suspend fun history(
        @Header("Authorization") authorization: String,
        @Query("product_code") productCode: String?,
        @Query("location_code") locationCode: String?,
        @Query("operation_type") operationType: String?,
        @Query("from") from: String?,
        @Query("to") to: String?
    ): InventoryLookupResponse<List<HistoryItem>>

    @Headers("Accept: application/json")
    @GET("api/transactions/{id}")
    suspend fun detail(
        @Header("Authorization") authorization: String,
        @Path("id") id: Long
    ): InventoryLookupResponse<HistoryItem>
}

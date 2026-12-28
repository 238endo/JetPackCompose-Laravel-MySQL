// 商品一覧・検索・登録・使用状態の変更に使うAPIの定義。
package com.example.miniwms.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query


// Laravelが返す {"data": [...]} の中身を商品リストとして受け取る。
// data class は、C#でいう record（record class）に近い
data class ProductsResponse(val data: List<ProductItem>)
data class ProductResponse(val data: ProductItem)
// Gsonはnullの項目を送らない。名称変更と使用状態の変更では、変える項目だけを指定する。
data class ProductUpdateRequest(
    @SerializedName("product_name") val name: String? = null,
    @SerializedName("is_enabled") val isEnabled: Boolean? = null
)

data class ProductRegistrationRequest(
    @SerializedName("product_code") val code: String,
    @SerializedName("product_name") val name: String,
    val barcode: String
)

// @SerializedName は、JSONの項目名とKotlinのプロパティ名を結びつけるGsonのアノテーションです。
// たとえばLaravelが {"product_name":"水"} を返すなら、Kotlinではこう受け取れます。

// Gsonは、Googleが開発したオープンソースのJavaライブラリで、
// JavaオブジェクトとJSON文字列を相互に変換（シリアライズ／デシリアライズ）するために使われます。

data class ProductItem(
    val id: Long,
    @SerializedName("product_code") val code: String,
    @SerializedName("product_name") val name: String,
    @SerializedName("is_enabled") val usageFlag: Int
)

interface ProductApi {
    // "@Headers(""Accept: application/json"")"
    // この関数を呼ぶたびに、固定値として「JSONで返してほしい」と伝える。

    // "@GET(""api/products"")"	商品一覧のURLに、取得用の GET リクエストを送る。

    // "@Header(""Authorization"") authorization: String"
    // 呼び出し時に渡した値を Authorization ヘッダーに入れる。
    // ログインで取得したトークンを送るときに使う。

    @Headers("Accept: application/json")
    @GET("api/products")
    // ★③ 送る。list() に渡された「Bearer トークン」を、Laravelへ送る Authorization ヘッダーに入れる。
    suspend fun list(
        @Header("Authorization") authorization: String,
        @Query("q") search: String? = null
    ): ProductsResponse

    // バーコードの完全一致検索。該当がなければ data は空になる。
    @Headers("Accept: application/json")
    @GET("api/products")
    suspend fun findByBarcode(
        @Header("Authorization") authorization: String,
        @Query("barcode") barcode: String
    ): ProductsResponse

    @Headers("Accept: application/json")
    @GET("api/products")
    suspend fun findByCode(
        @Header("Authorization") authorization: String,
        @Query("product_code") code: String
    ): ProductsResponse

    @Headers("Accept: application/json")
    @POST("api/products")
    suspend fun register(
        @Header("Authorization") authorization: String,
        @Body request: ProductRegistrationRequest
    ): ProductResponse

    // 商品名や使用状態を変更する。画面の「使用停止」は is_enabled: false を送る。
    @Headers("Accept: application/json")
    @PATCH("api/products/{id}")
    suspend fun update(
        @Header("Authorization") authorization: String,
        @Path("id") id: Long,
        @Body request: ProductUpdateRequest
    ): ProductResponse
}

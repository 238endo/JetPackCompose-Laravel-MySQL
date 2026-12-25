// 商品一覧APIの定義。認証トークンを送り、商品コードと商品名の一覧を受け取る。
package com.example.miniwms.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.Query


// Laravelが返す {"data": [...]} の中身を商品リストとして受け取る。
// data class は、C#でいう record（record class）に近い
data class ProductsResponse(val data: List<ProductItem>)

// @SerializedName は、JSONの項目名とKotlinのプロパティ名を結びつけるGsonのアノテーションです。
// たとえばLaravelが {"product_name":"水"} を返すなら、Kotlinではこう受け取れます。

// Gsonは、Googleが開発したオープンソースのJavaライブラリで、
// JavaオブジェクトとJSON文字列を相互に変換（シリアライズ／デシリアライズ）するために使われます。

data class ProductItem(
    @SerializedName("product_code") val code: String,
    @SerializedName("product_name") val name: String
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
    suspend fun list(@Header("Authorization") authorization: String): ProductsResponse

    // バーコードの完全一致検索。該当がなければ data は空になる。
    @Headers("Accept: application/json")
    @GET("api/products")
    suspend fun findByBarcode(
        @Header("Authorization") authorization: String,
        @Query("barcode") barcode: String
    ): ProductsResponse

}

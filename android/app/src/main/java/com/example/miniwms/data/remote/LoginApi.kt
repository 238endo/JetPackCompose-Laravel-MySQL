// ログインAPIの定義。送る作業者ID・パスワードと、受け取るトークン・ユーザー情報の形を決める。
package com.example.miniwms.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

// Laravelに送るJSONの形。Kotlinでは loginId、JSONでは login_id と呼ぶ。
data class LoginRequest(
    @SerializedName("login_id") val loginId: String,
    val password: String
)

// Laravelの応答 {"data": {"token": "...", "user": {...}}} に対応する。
data class LoginResponse(val data: LoginData)
data class LoginData(val token: String, val user: LoginUser)
data class LoginUser(val id: Long, val name: String, val role: String)

interface LoginApi {
    @Headers("Accept: application/json") // LaravelにJSONでの応答を求める。
    @POST("api/login") // 接続先URLの後ろに api/login を付けてPOSTする。
    // @Body は送るデータ。suspend は通信の完了を画面を止めずに待てるようにする。
    suspend fun login(@Body request: LoginRequest): LoginResponse
}

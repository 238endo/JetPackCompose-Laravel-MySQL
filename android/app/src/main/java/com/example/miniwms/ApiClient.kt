package com.example.miniwms

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiClient {
    val loginApi: LoginApi = Retrofit.Builder()
        // エミュレーターから開発PC上のLaravelへ接続する。末尾の / も付ける。
        .baseUrl("http://10.0.2.2:18080/")
        // KotlinのデータとJSONを相互に変換する。
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        // LoginApi の @POST などを読み取り、実際に通信する処理を作る。
        .create(LoginApi::class.java)
}
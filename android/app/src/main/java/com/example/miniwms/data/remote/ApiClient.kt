// API通信の共通設定。Laravelの接続先とJSONの変換方法を設定し、各APIで共有する。
// ApiClient は、Laravelと通信するための共通設定を持つファイルです。
package com.example.miniwms.data.remote

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

// C#で static class ApiClient に static void Connect() を書いて、
// ApiClient.Connect() と呼ぶ感覚
object ApiClient {
    private val expiredSession = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val expiredSessions = expiredSession.asSharedFlow()

    private val httpClient = OkHttpClient.Builder()
        .addInterceptor(SessionExpiryInterceptor { expiredSession.tryEmit(it) })
        .build()

    // 各APIは同じLaravelに接続するので、この設定を共有する。
    private val retrofit = Retrofit.Builder()
        .baseUrl("http://10.0.2.2:18080/")
        .client(httpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val loginApi: LoginApi = retrofit.create(LoginApi::class.java)
    val productApi: ProductApi = retrofit.create(ProductApi::class.java)
    val locationApi: LocationApi = retrofit.create(LocationApi::class.java)
    val receivingApi: ReceivingApi = retrofit.create(ReceivingApi::class.java)
    val correctionApi: CorrectionApi = retrofit.create(CorrectionApi::class.java)
    val shippingApi: ShippingApi = retrofit.create(ShippingApi::class.java)
    val transferApi: TransferApi = retrofit.create(TransferApi::class.java)
    val operationApi: OperationApi = retrofit.create(OperationApi::class.java)
    val logoutApi: LogoutApi = retrofit.create(LogoutApi::class.java)



    val inventoryLookupApi: InventoryLookupApi = retrofit.create(InventoryLookupApi::class.java)
}

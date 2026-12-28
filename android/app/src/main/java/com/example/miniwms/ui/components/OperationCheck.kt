// 通信が切れた操作の結果を確認する。入出庫・在庫移動・入庫訂正の画面で共通に使う。
package com.example.miniwms.ui.components

import com.example.miniwms.data.remote.ApiClient
import com.example.miniwms.data.remote.StockChange
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.IOException
import retrofit2.HttpException

sealed interface OperationCheck {
    // 確定済み。保存されていた変更前後の数を返す。
    data class Succeeded(val changes: List<StockChange>) : OperationCheck
    // 拒否で確定済み。在庫は変わっていないので、入力を直してやり直せる。
    data class Rejected(val message: String, val code: String? = null) : OperationCheck
    // まだ分からない。操作IDを残し、確認や再送を続ける。
    data class Unknown(val message: String) : OperationCheck
}

suspend fun checkOperation(token: String, operationId: String): OperationCheck {
    return try {
        OperationCheck.Succeeded(ApiClient.operationApi.show("Bearer $token", operationId).data.changes)
    } catch (e: HttpException) {
        val (code, message) = e.readOperationError()

        when {
            code == "OPERATION_NOT_FOUND" ->
                OperationCheck.Unknown("結果はまだ登録されていません。同じ操作で再送できます。")
            // 404は「未登録」以外にも、保存された拒否（商品・棚がない）がある。
            e.code() == 409 || e.code() == 422 || code == "PRODUCT_NOT_FOUND" || code == "LOCATION_NOT_FOUND" ->
                OperationCheck.Rejected(message ?: "操作は拒否されました（HTTP ${e.code()}）", code)
            else -> OperationCheck.Unknown(message ?: "結果を確認できませんでした（HTTP ${e.code()}）")
        }
    } catch (e: IOException) {
        OperationCheck.Unknown("通信に失敗しました。接続を確認してください。")
    } catch (e: JsonParseException) {
        OperationCheck.Unknown("結果を読み取れませんでした。")
    }
}

internal data class OperationError(val code: String?, val message: String?)

// エラー本文は１回しか読めないので、判定用コードと表示用メッセージをまとめて取り出す。
internal fun HttpException.readOperationError(): OperationError {
    val error = runCatching {
        JsonParser.parseString(response()?.errorBody()?.string() ?: "{}")
            .asJsonObject.getAsJsonObject("error")
    }.getOrNull()
    val code = runCatching { error?.get("code")?.asString }.getOrNull()
    val message = runCatching { error?.get("message")?.asString }.getOrNull()

    return OperationError(code, message)
}

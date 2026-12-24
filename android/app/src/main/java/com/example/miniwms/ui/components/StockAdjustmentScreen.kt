// 入庫と出庫の共通フォーム。商品・棚・数量を選び、確定後の在庫数を表示する。
package com.example.miniwms.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.miniwms.data.remote.ApiClient
import com.example.miniwms.data.remote.LookupOption
import com.example.miniwms.data.remote.StockChange
import com.example.miniwms.data.remote.StockChangeRequest
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.launch
import retrofit2.HttpException
import kotlin.math.abs

enum class StockDirection(val label: String) { Receiving("入庫"), Shipping("出庫") }

@Composable
fun StockAdjustmentScreen(token: String, direction: StockDirection, onBack: () -> Unit, modifier: Modifier = Modifier) {
    var product by remember { mutableStateOf<LookupOption?>(null) }
    var location by remember { mutableStateOf<LookupOption?>(null) }
    var quantityText by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<StockChangeRequest?>(null) }
    var result by remember { mutableStateOf<StockChange?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val quantity = quantityText.toIntOrNull()
    val productCode = product?.code
    val locationCode = location?.code
    val isInputValid = productCode != null && locationCode != null && quantity != null && quantity > 0
    val canLeave = pending == null && !isSubmitting
    val completed = result
    val action = direction.label

    // 結果が不明な間は画面に留まり、同じ入力・同じ操作IDで再送する。
    BackHandler { if (canLeave) onBack() }

    Column(
        modifier = modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (completed != null) {
            Text("${action}完了", style = MaterialTheme.typography.headlineSmall)
            Text("$productCode・棚 $locationCode を ${abs(completed.after - completed.before)} 個${action}しました")
            Text("棚の在庫 ${completed.before} 個 → ${completed.after} 個")
            Button(onClick = onBack) { Text("メニューに戻る") }
        } else {
            Text("${action}処理", style = MaterialTheme.typography.headlineSmall)
            InventorySelectors(
                token = token,
                product = product,
                onProductSelected = { product = it },
                location = location,
                onLocationSelected = { location = it },
                enabled = pending == null,
                required = true,
                receivableOnly = direction == StockDirection.Receiving
            )
            OutlinedTextField(
                value = quantityText,
                onValueChange = { quantityText = it },
                label = { Text("${action}数量") },
                supportingText = { Text("1以上の整数を入力してください") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                enabled = pending == null,
                modifier = Modifier.fillMaxWidth()
            )

            errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Button(
                onClick = {
                    // 初回だけ操作IDを作る。再送時は保存したリクエストをそのまま使う。
                    val request = pending ?: StockChangeRequest(
                        operationId = UUID.randomUUID().toString(),
                        productCode = productCode ?: return@Button,
                        locationCode = locationCode ?: return@Button,
                        quantity = quantity ?: return@Button
                    )
                    pending = request
                    isSubmitting = true
                    errorMessage = null

                    scope.launch {
                        try {
                            val response = when (direction) {
                                StockDirection.Receiving -> ApiClient.receivingApi.receive("Bearer $token", request)
                                StockDirection.Shipping -> ApiClient.shippingApi.ship("Bearer $token", request)
                            }
                            result = response.data.changes.singleOrNull()
                            if (result != null) {
                                pending = null
                            } else {
                                errorMessage = "${action}結果を読み取れませんでした。同じ操作で再送できます。"
                            }
                        } catch (e: HttpException) {
                            if (e.code() in 400..499 && e.code() != 408 && e.code() != 429) {
                                pending = null
                                errorMessage = stockErrorMessage(e, action)
                            } else {
                                errorMessage = "${action}結果を確認できませんでした。同じ操作で再送できます。"
                            }
                        } catch (e: IOException) {
                            errorMessage = "通信に失敗しました。同じ操作で再送できます。"
                        } catch (e: JsonParseException) {
                            errorMessage = "${action}結果を読み取れませんでした。同じ操作で再送できます。"
                        } finally {
                            isSubmitting = false
                        }
                    }
                },
                enabled = !isSubmitting && (pending != null || isInputValid)
            ) {
                Text(when {
                    isSubmitting -> "確定中…"
                    pending != null -> "同じ操作で再送"
                    else -> "${action}を確定"
                })
            }
            // 結果が分からないときは、在庫を動かさずにサーバーの記録を確認できる。
            val unresolved = pending
            if (unresolved != null && !isSubmitting) {
                Button(onClick = {
                    isSubmitting = true
                    scope.launch {
                        try {
                            when (val check = checkOperation(token, unresolved.operationId)) {
                                is OperationCheck.Succeeded -> {
                                    result = check.changes.singleOrNull()
                                    if (result != null) pending = null
                                }
                                is OperationCheck.Rejected -> {
                                    pending = null
                                    errorMessage = check.message
                                }
                                is OperationCheck.Unknown -> errorMessage = check.message
                            }
                        } finally {
                            isSubmitting = false
                        }
                    }
                }) { Text("${action}できたか確認する") }
            }
            Button(onClick = onBack, enabled = canLeave) { Text("メニューに戻る") }
        }
    }
}

private fun stockErrorMessage(exception: HttpException, action: String): String {
    val message = runCatching {
        JsonParser.parseString(exception.response()?.errorBody()?.string() ?: "{}")
            .asJsonObject.getAsJsonObject("error")?.get("message")?.asString
    }.getOrNull()

    return message ?: "${action}できませんでした（HTTP ${exception.code()}）"
}

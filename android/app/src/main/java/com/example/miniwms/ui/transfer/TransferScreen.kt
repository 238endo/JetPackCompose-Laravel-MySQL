// 在庫移動フォーム。商品・移動元・移動先・数量を選び、両方の棚の変更後の数を表示する。
package com.example.miniwms.ui.transfer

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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.miniwms.data.remote.LookupOptions
import com.example.miniwms.data.remote.StockChange
import com.example.miniwms.data.remote.TransferRequest
import com.example.miniwms.ui.components.InventorySelectBox
import com.example.miniwms.ui.components.OperationCheck
import com.example.miniwms.ui.components.checkOperation
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.launch
import retrofit2.HttpException

@Composable
fun TransferScreen(token: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    var options by remember { mutableStateOf<LookupOptions?>(null) }
    var optionsError by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    var product by remember { mutableStateOf<LookupOption?>(null) }
    var from by remember { mutableStateOf<LookupOption?>(null) }
    var to by remember { mutableStateOf<LookupOption?>(null) }
    var quantityText by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<TransferRequest?>(null) }
    var result by remember { mutableStateOf<List<StockChange>?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    // 使用停止の商品も残在庫は移動できるので、すべての商品を候補にする。
    LaunchedEffect(token, attempt) {
        optionsError = null
        try {
            options = ApiClient.inventoryLookupApi.options("Bearer $token").data
        } catch (e: HttpException) {
            optionsError = "候補を取得できませんでした（HTTP ${e.code()}）"
        } catch (e: IOException) {
            optionsError = "商品・棚の候補を取得できませんでした"
        }
    }

    val quantity = quantityText.toIntOrNull()
    val productCode = product?.code
    val fromCode = from?.code
    val toCode = to?.code
    val sameLocation = fromCode != null && fromCode == toCode
    val isInputValid = productCode != null && fromCode != null && toCode != null &&
        !sameLocation && quantity != null && quantity > 0
    val canLeave = pending == null && !isSubmitting
    val completed = result

    // 結果が不明な間は画面に留まり、同じ入力・同じ操作IDで再送する。
    BackHandler { if (canLeave) onBack() }

    Column(
        modifier = modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (completed != null) {
            Text("移動完了", style = MaterialTheme.typography.headlineSmall)
            Text("$productCode を $fromCode から $toCode へ $quantityText 個移動しました")
            Text("移動元 $fromCode：${completed[0].before} 個 → ${completed[0].after} 個")
            Text("移動先 $toCode：${completed[1].before} 個 → ${completed[1].after} 個")
            Button(onClick = onBack) { Text("メニューに戻る") }
        } else {
            Text("在庫移動", style = MaterialTheme.typography.headlineSmall)

            val currentOptions = options
            val currentError = optionsError
            when {
                currentOptions != null -> {
                    val enabled = pending == null
                    InventorySelectBox("商品", product, currentOptions.products, enabled, false) { product = it }
                    InventorySelectBox("移動元の棚", from, currentOptions.locations, enabled, false) { from = it }
                    InventorySelectBox("移動先の棚", to, currentOptions.locations, enabled, false) { to = it }
                }
                currentError != null -> {
                    Text(currentError, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { attempt++ }) { Text("候補を読み直す") }
                }
                else -> Text("商品・棚の候補を取得中…")
            }

            if (sameLocation) {
                Text("移動元と移動先には別の棚を選んでください", color = MaterialTheme.colorScheme.error)
            }

            OutlinedTextField(
                value = quantityText,
                onValueChange = { quantityText = it },
                label = { Text("移動数量") },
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
                    val request = pending ?: TransferRequest(
                        operationId = UUID.randomUUID().toString(),
                        productCode = productCode ?: return@Button,
                        fromLocationCode = fromCode ?: return@Button,
                        toLocationCode = toCode ?: return@Button,
                        quantity = quantity ?: return@Button
                    )
                    pending = request
                    isSubmitting = true
                    errorMessage = null

                    scope.launch {
                        try {
                            val changes = ApiClient.transferApi.transfer("Bearer $token", request).data.changes
                            if (changes.size == 2) {
                                result = changes
                                pending = null
                            } else {
                                errorMessage = "移動結果を読み取れませんでした。同じ操作で再送できます。"
                            }
                        } catch (e: HttpException) {
                            // 再ログイン後にも、未確定の移動を同じ操作IDで確認できるようにする。
                            if (e.code() in 400..499 && e.code() !in listOf(401, 408, 429)) {
                                pending = null
                                errorMessage = transferErrorMessage(e)
                            } else {
                                errorMessage = "移動結果を確認できませんでした。同じ操作で再送できます。"
                            }
                        } catch (e: IOException) {
                            errorMessage = "通信に失敗しました。同じ操作で再送できます。"
                        } catch (e: JsonParseException) {
                            errorMessage = "移動結果を読み取れませんでした。同じ操作で再送できます。"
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
                    else -> "移動を確定"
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
                                    if (check.changes.size == 2) {
                                        result = check.changes
                                        pending = null
                                    }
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
                }) { Text("移動できたか確認する") }
            }
            Button(onClick = onBack, enabled = canLeave) { Text("メニューに戻る") }
        }
    }
}

private fun transferErrorMessage(exception: HttpException): String {
    val message = runCatching {
        JsonParser.parseString(exception.response()?.errorBody()?.string() ?: "{}")
            .asJsonObject.getAsJsonObject("error")?.get("message")?.asString
    }.getOrNull()

    return message ?: "移動できませんでした（HTTP ${exception.code()}）"
}

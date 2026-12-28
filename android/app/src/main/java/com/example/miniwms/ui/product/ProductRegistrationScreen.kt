// 管理者が商品を登録し、Laravelの入力エラーを該当する欄に表示する。
package com.example.miniwms.ui.product

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.unit.dp
import com.example.miniwms.data.remote.ApiClient
import com.example.miniwms.data.remote.ProductItem
import com.example.miniwms.data.remote.ProductRegistrationRequest
import com.google.gson.Gson
import com.google.gson.JsonParseException
import java.io.IOException
import kotlinx.coroutines.launch
import retrofit2.HttpException

private data class ProductRegistrationError(
    val message: String?,
    val errors: Map<String, List<String>>?
)

@Composable
fun ProductRegistrationScreen(
    authorization: String,
    onBack: () -> Unit,
    onRegistered: (ProductItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    // 入力値とは別に、Laravelの項目名ごとにエラーを保持する。
    var fieldErrors by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var message by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    BackHandler { if (!isSubmitting) onBack() }

    Column(
        modifier = modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("商品登録", style = MaterialTheme.typography.headlineSmall)
        ProductRegistrationField("商品コード", code, fieldErrors["product_code"]?.firstOrNull(), !isSubmitting) {
            code = it
            fieldErrors = fieldErrors - "product_code"
        }
        ProductRegistrationField("商品名", name, fieldErrors["product_name"]?.firstOrNull(), !isSubmitting) {
            name = it
            fieldErrors = fieldErrors - "product_name"
        }
        ProductRegistrationField("バーコード", barcode, fieldErrors["barcode"]?.firstOrNull(), !isSubmitting) {
            barcode = it
            // この欄を編集したら、前のバーコードに対するエラーだけを消す。
            fieldErrors = fieldErrors - "barcode"
        }

        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            enabled = !isSubmitting && code.isNotBlank() && name.isNotBlank() && barcode.isNotBlank(),
            onClick = {
                if (isSubmitting) return@Button
                val request = ProductRegistrationRequest(code.trim(), name.trim(), barcode.trim())
                isSubmitting = true
                fieldErrors = emptyMap()
                message = null
                scope.launch {
                    try {
                        val product = ApiClient.productApi.register(authorization, request).data
                        onRegistered(product)
                    } catch (e: HttpException) {
                        val errorBody = runCatching {
                            e.response()?.errorBody()?.use {
                                Gson().fromJson(it.charStream(), ProductRegistrationError::class.java)
                            }
                        }.getOrNull()
                        if (e.code() == 422) {
                            // errors.barcode など、対象の入力欄に表示できるメッセージを取り出す。
                            fieldErrors = errorBody?.errors.orEmpty().filterKeys {
                                it == "product_code" || it == "product_name" || it == "barcode"
                            }
                        }
                        if (fieldErrors.isEmpty()) {
                            message = errorBody?.message ?: "商品を登録できませんでした（HTTP ${e.code()}）"
                        }
                    } catch (e: IOException) {
                        message = "通信に失敗しました。商品一覧で登録されたか確認してください。"
                    } catch (e: JsonParseException) {
                        message = "処理結果を読み取れませんでした。商品一覧で登録されたか確認してください。"
                    } finally {
                        isSubmitting = false
                    }
                }
            }
        ) { Text(if (isSubmitting) "登録中…" else "登録") }

        Button(onClick = onBack, enabled = !isSubmitting) { Text("商品一覧に戻る") }
    }
}

@Composable
private fun ProductRegistrationField(
    label: String,
    value: String,
    error: String?,
    enabled: Boolean,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = if (error != null) {
            { Text(error) }
        } else {
            null
        },
        singleLine = true,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth()
    )
}

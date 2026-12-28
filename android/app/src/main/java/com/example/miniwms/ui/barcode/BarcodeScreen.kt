// ハンディターミナルかカメラで読み取り、商品と棚ごとの在庫を表示する。
// ハンディ端末は「読み取った文字を入力して Enter を送る」キーボード方式を前提にする。
package com.example.miniwms.ui.barcode

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.miniwms.data.remote.ApiClient
import com.example.miniwms.data.remote.ProductItem
import com.example.miniwms.data.remote.StockResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

import java.io.IOException
import kotlinx.coroutines.launch
import retrofit2.HttpException

@Composable
fun BarcodeScreen(token: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    var input by remember { mutableStateOf("") }
    var productCodeInput by remember { mutableStateOf("") }
    var product by remember { mutableStateOf<ProductItem?>(null) }
    var stock by remember { mutableStateOf<StockResult?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isSearching by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    fun search(value: String = input, byProductCode: Boolean = false) {
        val query = value.trim()
        if (query.isEmpty() || isSearching) return
        // ハンディ端末が次に送る文字と前回のコードがつながらないようにする。
        if (!byProductCode) input = ""
        isSearching = true
        // 前の商品を残すと取り違えるので、検索のたびに消す。
        product = null
        stock = null
        message = null
        scope.launch {
            try {
                val authorization = "Bearer $token"
                val products = if (byProductCode) {
                    ApiClient.productApi.findByCode(authorization, query)
                } else {
                    ApiClient.productApi.findByBarcode(authorization, query)
                }
                val found = products.data.firstOrNull()
                if (found == null) {
                    message = "商品が見つかりません（$query）"
                } else {
                    product = found
                    stock = ApiClient.inventoryLookupApi.stocks(authorization, found.code, null).data
                }
            } catch (e: HttpException) {
                message = "検索に失敗しました（HTTP ${e.code()}）"
            } catch (e: IOException) {
                message = "通信に失敗しました。もう一度検索してください。"
            } finally {
                isSearching = false
            }
        }
    }

    // 読み取り画面を開き、読めた値を受け取る。戻るボタンで閉じた場合は contents が null になる。
    val camera = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { search(it) }
    }

    // 画面を開いたら、すぐ読み取れるように入力欄へカーソルを置く。
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = modifier.fillMaxWidth().imePadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Button(onClick = onBack) { Text("メニューに戻る") } }
        item { Text("バーコード照会", style = MaterialTheme.typography.headlineSmall) }
        item {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("バーコードを読み取る") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent { event ->
                        // 端末が送る Enter はここで受け、フォーカスが移らないようにする。
                        if (event.key == Key.Enter || event.key == Key.NumPadEnter) {
                            if (event.type == KeyEventType.KeyUp) search()
                            true
                        } else {
                            false
                        }
                    }
            )
        }
        item {
            Button(onClick = { search() }, enabled = !isSearching && input.isNotBlank()) {
                Text(if (isSearching) "検索中…" else "検索")
            }
        }
        item {
            OutlinedButton(
                onClick = {
                    camera.launch(
                        ScanOptions()
                            .setPrompt("バーコードを枠に合わせてください")
                            .setBeepEnabled(true)
                    )
                },
                enabled = !isSearching
            ) { Text("カメラで読み取る") }
        }
        item {
            OutlinedTextField(
                value = productCodeInput,
                onValueChange = { productCodeInput = it },
                label = { Text("読み取れない場合は商品コードを入力") },
                singleLine = true,
                enabled = !isSearching,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search(productCodeInput, byProductCode = true) }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedButton(
                onClick = { search(productCodeInput, byProductCode = true) },
                enabled = !isSearching && productCodeInput.isNotBlank()
            ) { Text("商品コードで検索") }
        }
        message?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
        product?.let { found ->
            item { Text("${found.code} ${found.name}", style = MaterialTheme.typography.titleLarge) }
        }
        stock?.let { result ->
            result.totalQuantity?.let { total -> item { Text("合計 $total 個") } }
            if (result.items.isEmpty()) item { Text("在庫の記録がありません") }
            items(result.items) { row ->
                Text("${row.locationCode} ${row.locationName}：${row.quantity} 個")
            }
        }
    }
}

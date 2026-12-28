// 管理者が商品を検索し、登録・名称変更・使用状態の変更を行う画面。
package com.example.miniwms.ui.product

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import com.example.miniwms.data.remote.ApiClient
import com.example.miniwms.data.remote.ProductItem
import com.example.miniwms.data.remote.ProductUpdateRequest
import com.example.miniwms.ui.components.readOperationError
import com.google.gson.JsonParseException
import java.io.IOException
import kotlinx.coroutines.launch
import retrofit2.HttpException

@Composable
fun ProductListRoute(token: String, canManage: Boolean, onBack: () -> Unit, modifier: Modifier = Modifier) {
    var products by remember(token) { mutableStateOf<List<ProductItem>?>(null) }
    var errorMessage by remember(token) { mutableStateOf<String?>(null) }
    var selected by remember(token) { mutableStateOf<ProductItem?>(null) }
    var renaming by remember(token) { mutableStateOf<ProductItem?>(null) }
    var newName by remember(token) { mutableStateOf("") }
    var searchText by remember(token) { mutableStateOf("") }
    var search by remember(token) { mutableStateOf("") }
    var isStopping by remember(token) { mutableStateOf(false) }
    var notice by remember(token) { mutableStateOf<String?>(null) }
    var stopError by remember(token) { mutableStateOf<String?>(null) }
    var showRegistration by remember(token) { mutableStateOf(false) }
    var reload by remember(token) { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val authorization = "Bearer $token"

    // 商品一覧を開くたびに取得する。表示中の再描画だけではリクエストを繰り返さない。
    LaunchedEffect(token, reload, search) {
        errorMessage = null
        products = null
        try {
            products = ApiClient.productApi.list(authorization, search.ifBlank { null }).data
        } catch (e: HttpException) {
            errorMessage = "商品一覧を取得できませんでした（HTTP ${e.code()}）"
        } catch (e: IOException) {
            errorMessage = "商品一覧の通信に失敗しました"
        }
    }

    if (canManage && showRegistration) {
        ProductRegistrationScreen(
            authorization = authorization,
            modifier = modifier,
            onBack = {
                showRegistration = false
                // 結果が不明な通信エラーの後でも、一覧に戻れば登録の有無を確認できる。
                reload++
            },
            onRegistered = { product ->
                searchText = ""
                search = ""
                reload++
                notice = "${product.code} を登録しました"
                stopError = null
                showRegistration = false
            }
        )
        return
    }

    fun update(product: ProductItem, request: ProductUpdateRequest, action: String) {
        isStopping = true
        notice = null
        stopError = null
        scope.launch {
            try {
                ApiClient.productApi.update(authorization, product.id, request)
                notice = "${product.code} の${action}が完了しました"
                reload++
                renaming = null
            } catch (e: HttpException) {
                stopError = e.readOperationError().message ?: "${action}できませんでした（HTTP ${e.code()}）"
            } catch (e: IOException) {
                stopError = "通信に失敗しました。最新の状態を確認してください。"
                reload++
            } catch (e: JsonParseException) {
                stopError = "処理結果を読み取れませんでした。最新の状態を確認してください。"
                reload++
            } finally {
                isStopping = false
            }
        }
    }

    BackHandler { if (!isStopping) onBack() }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Button(onClick = onBack, enabled = !isStopping) { Text("メニューに戻る") }
        Text("商品一覧")
        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            label = { Text("商品コード・商品名") },
            singleLine = true,
            enabled = !isStopping
        )
        Button(onClick = { search = searchText.trim(); reload++ }, enabled = !isStopping) { Text("検索") }
        if (canManage) {
            Button(onClick = { showRegistration = true }, enabled = !isStopping) { Text("商品登録") }
        }
        notice?.let { Text(it) }
        stopError?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        val currentProducts = products
        val currentError = errorMessage
        when {
            currentError != null -> Text(currentError)
            currentProducts == null -> Text("商品を取得中…")
            currentProducts.isEmpty() -> Text("商品がありません")
            else -> ProductListScreen(
                products = currentProducts,
                onChangeUsage = if (canManage && !isStopping) {
                    { product -> selected = product }
                } else {
                    null
                },
                onRename = if (canManage && !isStopping) {
                    { product ->
                        stopError = null
                        newName = product.name
                        renaming = product
                    }
                } else {
                    null
                }
            )
        }
    }

    val product = selected
    if (product != null && canManage) {
        val enable = product.usageFlag == 0
        val action = if (enable) "使用再開" else "使用停止"
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("${product.code} ${product.name} を${action}しますか？") },
            text = {
                Text(if (enable) "新規入庫の候補に戻ります。" else "新規入庫の候補から外れます。棚に残っている在庫は出庫できます。")
            },
            confirmButton = {
                Button(onClick = {
                    selected = null
                    update(product, ProductUpdateRequest(isEnabled = enable), action)
                }) { Text(action) }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("キャンセル") } }
        )
    }
    renaming?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!isStopping) renaming = null },
            title = { Text("${target.code} の商品名変更") },
            text = {
                OutlinedTextField(
                    value = newName, onValueChange = { newName = it },
                    singleLine = true, enabled = !isStopping, label = { Text("商品名") },
                    isError = stopError != null,
                    supportingText = stopError?.let { error -> { Text(error) } }
                )
            },
            confirmButton = {
                Button(
                    onClick = { update(target, ProductUpdateRequest(name = newName.trim()), "商品名変更") },
                    enabled = !isStopping && newName.trim().length in 1..255 && newName.trim() != target.name
                ) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }, enabled = !isStopping) { Text("キャンセル") } }
        )
    }
}

@Composable
fun ProductListScreen(
    products: List<ProductItem>,
    onChangeUsage: ((ProductItem) -> Unit)? = null,
    onRename: ((ProductItem) -> Unit)? = null
) {
    // 商品を縦に並べ、各行の間に16dpの余白を空ける。
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        products.forEach { product ->
            Column {
                Text("${product.code} ${product.name}")
                if (product.usageFlag == 0) {
                    Text("使用停止中")
                }
                if (onRename != null) {
                    TextButton(onClick = { onRename(product) }) { Text("商品名変更") }
                }
                if (onChangeUsage != null) {
                    TextButton(onClick = { onChangeUsage(product) }) {
                        Text(if (product.usageFlag == 0) "使用再開" else "使用停止")
                    }
                }
            }
        }
    }
}

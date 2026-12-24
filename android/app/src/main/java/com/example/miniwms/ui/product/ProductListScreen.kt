// 商品一覧を開いたときにAPIから取得し、取得結果を表示する。
package com.example.miniwms.ui.product

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.miniwms.data.remote.ApiClient
import com.example.miniwms.data.remote.ProductItem
import java.io.IOException
import retrofit2.HttpException

@Composable
fun ProductListRoute(token: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    var products by remember(token) { mutableStateOf<List<ProductItem>?>(null) }
    var errorMessage by remember(token) { mutableStateOf<String?>(null) }

    // 商品一覧を開くたびに取得する。表示中の再描画だけではリクエストを繰り返さない。
    LaunchedEffect(token) {
        try {
            products = ApiClient.productApi.list("Bearer $token").data
        } catch (e: HttpException) {
            errorMessage = "商品一覧を取得できませんでした（HTTP ${e.code()}）"
        } catch (e: IOException) {
            errorMessage = "商品一覧の通信に失敗しました"
        }
    }

    BackHandler(onBack = onBack)

    Column(modifier = modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Button(onClick = onBack) { Text("メニューに戻る") }
        Text("商品一覧")

        val currentProducts = products
        val currentError = errorMessage
        when {
            currentError != null -> Text(currentError)
            currentProducts == null -> Text("商品を取得中…")
            currentProducts.isEmpty() -> Text("商品がありません")
            else -> ProductListScreen(products = currentProducts)
        }
    }
}

@Composable
fun ProductListScreen(products: List<ProductItem>){
    // 商品を縦に並べ、各行の間に16dpの余白を空ける。
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        products.forEach { product ->
            // 商品1件につき、商品コードと商品名を1行で表示する。
            Text("${product.code} ${product.name}")
        }
    }
}

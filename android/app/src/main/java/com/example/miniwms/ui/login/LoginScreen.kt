// ログインと、認証が切れたときの再ログインに使う画面。
package com.example.miniwms.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.miniwms.data.remote.ApiClient
import com.example.miniwms.data.remote.LoginData
import com.example.miniwms.data.remote.LoginRequest
import java.io.IOException
import kotlinx.coroutines.launch
import retrofit2.HttpException


@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    previousLoginId: String? = null,
    expectedUserId: Long? = null,
    onLoginSuccess: (LoginData, String) -> Unit // C#の Action<LoginData, string> に近い。
) {
    var loginId by remember { mutableStateOf(previousLoginId ?: "legacy-1") }
    var password by remember { mutableStateOf(if (previousLoginId == null) "password" else "") }

    val scope = rememberCoroutineScope() // ボタンから通信処理を開始するために使う。
    var isLoading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

/*    // APIから商品が返ったら更新し、画面の表示にも反映する。
    var products by remember { mutableStateOf(emptyList<ProductItem>()) }*/

    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("MiniWMS ログイン")
        if (previousLoginId != null) {
            Text("認証の有効期限が切れました。同じ作業者IDで再ログインしてください。")
        }

        OutlinedTextField(
            value = loginId,                      // 入力欄に表示する現在の文字列。
            onValueChange = { loginId = it },      // it は入力後の文字列。loginId に保存すると表示も更新される。
            label = { Text("作業者ID") },           // 入力欄のラベルとして「作業者ID」を表示する。
            readOnly = previousLoginId != null,
            enabled = !isLoading,
            singleLine = true,                    // 入力欄を1行にする。
            modifier = Modifier.fillMaxWidth()    // 親の中で使える横幅いっぱいに広げる。
        )

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("パスワード") },
            enabled = !isLoading,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                isLoading = true
                message = ""
                val submittedId = loginId

                // ログインの応答を待っている間も、画面を操作できるようにする。
                scope.launch {
                    try {
                        val response = ApiClient.loginApi.login(
                            LoginRequest(loginId = submittedId, password = password)
                        )

                        // // 再ログインでは、別の作業者への入れ替わりを防ぐ
                        if (expectedUserId != null && response.data.user.id != expectedUserId) {
                            message = "元の作業者として再ログインできませんでした。"
                        } else {
                            // 画面の切り替えは親が担当する
                            onLoginSuccess(response.data, submittedId)
                        }

                        /*
                        // 成功の確認には作業者名を使う。トークンは画面に表示しない。
                        message = "${response.data.user.name} でログインできました"
                         */

/*                        // ★② 渡す。受け取ったトークンの前に「Bearer 」を付けて、商品一覧の list() に渡す。
                        try {
                            products = ApiClient.productApi.list("Bearer ${response.data.token}").data
                        } catch (e: HttpException) {
                            message = "ログインできましたが、商品一覧を取得できませんでした（HTTP ${e.code()}）"
                        } catch (e: IOException) {
                            message = "ログインできましたが、商品一覧の通信に失敗しました"
                        }*/

                    } catch (e: HttpException) {
                        message = when (e.code()) {
                            401 -> "作業者IDまたはパスワードが違います"
                            429 -> "試行回数が上限に達しました。少し待ってから試してください"
                            else -> "ログインできませんでした（HTTP ${e.code()}）"
                        }
                    } catch (e: IOException) {
                        message = "Laravelに接続できませんでした"
                    } finally {
                        // 成功でも失敗でも、もう一度ボタンを押せる状態に戻す。
                        isLoading = false
                    }
                }
            },
            enabled = !isLoading && loginId.isNotBlank() && password.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isLoading) "通信中…" else "ログイン")
        }

        if (message.isNotEmpty()) {
            Text(message, color = MaterialTheme.colorScheme.error)
        }

/*        if (products.isNotEmpty()) {
            // 取得済みの商品リストを、表示を担当する部品に渡す。
            ProductListScreen(products = products)
        }*/
    }
}

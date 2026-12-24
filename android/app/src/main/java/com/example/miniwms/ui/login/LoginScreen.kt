// ログイン画面。入力とボタンの状態を管理し、ログイン後に取得した商品一覧を表示する。
package com.example.miniwms.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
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
import com.example.miniwms.data.remote.ApiClient
import com.example.miniwms.data.remote.LoginData
import com.example.miniwms.data.remote.LoginRequest
import java.io.IOException
import kotlinx.coroutines.launch
import retrofit2.HttpException


@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    onLoginSuccess:(LoginData) -> Unit // ログイン結果を受け取る処理。C#なら Action<LoginData> に近い
) {
    var loginId by remember { mutableStateOf("legacy-1") } // Composableがついていればremember確定
    var password by remember { mutableStateOf("password") }

    val scope = rememberCoroutineScope() // ボタンから通信処理を開始するために使う。
    var isLoading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

/*    // APIから商品が返ったら更新し、画面の表示にも反映する。
    var products by remember { mutableStateOf(emptyList<ProductItem>()) }*/

    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("MiniWMS ログイン")

        OutlinedTextField(
            value = loginId,                      // 入力欄に表示する現在の文字列。
            onValueChange = { loginId = it },      // it は入力後の文字列。loginId に保存すると表示も更新される。
            label = { Text("作業者ID") },           // 入力欄のラベルとして「作業者ID」を表示する。
            singleLine = true,                    // 入力欄を1行にする。
            modifier = Modifier.fillMaxWidth()    // 親の中で使える横幅いっぱいに広げる。
        )

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("パスワード") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                isLoading = true
                message = ""

                // ログインの応答を待っている間も、画面を操作できるようにする。
                scope.launch {
                    try {
                        // ★① 受け取る。Laravelのログイン応答が response に入り、トークンは response.data.token で読める。
                        val response = ApiClient.loginApi.login(
                            LoginRequest(loginId = loginId, password = password)
                        )

                        // ★ Laravelから受け取った作業者情報とトークンを、画面の切り替えを担当する親へ渡す。
                        onLoginSuccess(response.data)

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
            Text(message)
        }

/*        if (products.isNotEmpty()) {
            // 取得済みの商品リストを、表示を担当する部品に渡す。
            ProductListScreen(products = products)
        }*/
    }
}

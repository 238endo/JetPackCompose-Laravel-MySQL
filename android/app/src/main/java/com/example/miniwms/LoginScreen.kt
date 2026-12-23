package com.example.miniwms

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
import java.io.IOException
import kotlinx.coroutines.launch
import retrofit2.HttpException

@Composable
fun LoginScreen(modifier: Modifier = Modifier) {
    var loginId by remember { mutableStateOf("") } // Composableがついていればremember確定
    var password by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope() // ボタンから通信処理を開始するために使う。
    var isLoading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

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
                        val response = ApiClient.loginApi.login(
                            LoginRequest(loginId = loginId, password = password)
                        )
                        // 成功の確認には作業者名を使う。トークンは画面に表示しない。
                        message = "${response.data.user.name} でログインできました"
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
    }
}

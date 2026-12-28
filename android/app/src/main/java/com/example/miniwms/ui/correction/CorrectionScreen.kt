// 入庫数量の訂正を入力し、見込みを確認してから確定する。
package com.example.miniwms.ui.correction

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.miniwms.data.remote.StockChange
import com.example.miniwms.ui.components.readOperationError
import com.google.gson.JsonParseException
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.launch
import retrofit2.HttpException


@Composable
fun CorrectionScreen(
    effectiveQuantity: Int,
    currentQuantity: Int,
    onBack: () -> Unit,
    // 最新の数量とversionを取り直す。失敗したら例外を投げる。
    reload: suspend () -> Unit,
    // 操作ID・正しい数量・理由を受け取って送信する。
    submit: suspend (String, Int, String) -> StockChange?
) {

    // 画面で入力した文字を保持する。数量を消したときの空欄も扱える。
    var quantityText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    // 空欄や文字は null。訂正後の入庫数量には 0 個も指定できる。
    val correctedQuantity = quantityText.toIntOrNull()?.takeIf { it >= 0 }

    // 結果が不明な間はIDを残す。同じIDで再送すれば二重に訂正されない。
    var operationId by remember { mutableStateOf<String?>(null) }
    var isSending by remember { mutableStateOf(false) }
    var isDone by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    // 結果が不明な間に内容を変えると、同じIDで別の内容になるので編集を止める。
    val canEdit = !isSending && !isDone && operationId == null

    fun send(quantity: Int) {
        val id = operationId ?: UUID.randomUUID().toString()
        operationId = id
        isSending = true
        message = null
        scope.launch {
            try {
                submit(id, quantity, reason.trim())
                isDone = true
                message = "訂正しました。履歴詳細に戻ると最新の数量を確認できます。"
            } catch (e: HttpException) {
                val error = e.readOperationError()
                // 409と422は拒否が確定しているので、次は新しい操作IDを使う。
                if (e.code() == 409 || e.code() == 422) operationId = null
                message = error.message ?: "訂正できませんでした（HTTP ${e.code()}）"

                if (error.code == "VERSION_CONFLICT") {
                    // 入力は残し、最新の在庫で見込みを計算し直す。確定は利用者がもう一度押す。
                    message = try {
                        reload()
                        "他の操作で在庫が変わりました。最新の見込みを確認して、もう一度確定してください。"
                    } catch (e: HttpException) {
                        "最新の在庫を取得できませんでした（HTTP ${e.code()}）。履歴詳細に戻って開き直してください。"
                    } catch (e: IOException) {
                        "最新の在庫を取得できませんでした。履歴詳細に戻って開き直してください。"
                    }
                }
            } catch (e: IOException) {
                message = "結果が不明です。同じ内容で再送してください。"
            } catch (e: JsonParseException) {
                message = "結果を読み取れません。同じ内容で再送してください。"
            } finally {
                isSending = false
            }
        }
    }

    // 送信中は戻らせない。
    BackHandler { if (!isSending) onBack() }


    Column(
        modifier = Modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("入庫数量訂正")
        Text("訂正前の入庫数量：$effectiveQuantity 個")
        Text("現在の棚在庫：$currentQuantity 個")

        OutlinedTextField(
            value = quantityText,
            enabled = canEdit,

            onValueChange = { quantityText = it },
            label = { Text("正しい入庫数量") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true
        )

        OutlinedTextField(
            value = reason,
            enabled = canEdit,

            onValueChange = { reason = it },
            label = { Text("訂正理由") }
        )

        if (correctedQuantity != null) {
            // 入庫100個を90個に直すなら、今回の増減は−10個。
            val difference = correctedQuantity - effectiveQuantity
            val stockAfter = currentQuantity.toLong() + difference

            Text("訂正差分：$difference 個")
                        Text("訂正後の棚在庫：$stockAfter 個")
        }

        message?.let { Text(it) }
        Button(
            onClick = { correctedQuantity?.let { send(it) } },
            // 数量と理由がそろい、訂正前と数量が違うときだけ押せる。
            enabled = !isSending && !isDone && reason.isNotBlank() &&
                correctedQuantity != null && correctedQuantity != effectiveQuantity
        ) {
            Text(
                when {
                    isSending -> "送信中…"
                    operationId != null && !isDone -> "同じ内容で再送"
                    else -> "訂正を確定"
                }
            )
        }
        Button(onClick = onBack, enabled = !isSending) { Text("履歴詳細に戻る") }

    }
}

@Preview(showBackground = true)
@Composable
private fun CorrectionScreenPreview() {
    // APIの代わりに練習用の数字を渡す。
        CorrectionScreen(
        effectiveQuantity = 100,
        currentQuantity = 80,
        onBack = {},
        reload = {},
        submit = { _, _, _ -> null }
    )

}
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
import com.example.miniwms.data.remote.CorrectionRequest
import com.example.miniwms.data.remote.StockChange
import com.example.miniwms.ui.components.OperationCheck
import com.example.miniwms.ui.components.readOperationError
import com.google.gson.JsonParseException
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.launch
import retrofit2.HttpException


@Composable
fun CorrectionScreen(
    transactionId: Long,
    expectedVersion: Long,
    effectiveQuantity: Int,
    currentQuantity: Int,
    onBack: () -> Unit,
    // 最新の数量とversionを取り直す。失敗したら例外を投げる。
    reload: suspend () -> Unit,
    // 確定結果だけを読み取る。訂正のPOSTは送らない。
    lookupResult: suspend (String) -> OperationCheck,
    submit: suspend (CorrectionRequest) -> StockChange?
) {

    // 画面で入力した文字を保持する。数量を消したときの空欄も扱える。
    var quantityText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    // 空欄や文字は null。訂正後の入庫数量には 0 個も指定できる。
    val correctedQuantity = quantityText.toIntOrNull()?.takeIf { it >= 0 }

    // 再ログインで最新のversionを取り直しても、再送には最初に送った内容をそのまま使う。
    var pending by remember { mutableStateOf<CorrectionRequest?>(null) }
    val operationId = pending?.operationId
    var isSending by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<StockChange?>(null) }
    var needsReload by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    // 結果が不明な間に内容を変えると、同じIDで別の内容になるので編集を止める。
    val canLeave = !isSending && operationId == null
    val canEdit = canLeave && result == null

    suspend fun refreshAfterConflict(): String {
        // 入力は残し、最新の在庫で見込みを計算し直してから利用者に再確認してもらう。
        needsReload = true
        return try {
            reload()
            needsReload = false
            "他の操作で在庫が変わりました。最新の見込みを確認して、もう一度確定してください。"
        } catch (e: HttpException) {
            "最新の在庫を取得できませんでした（HTTP ${e.code()}）。履歴詳細に戻って開き直してください。"
        } catch (e: IOException) {
            "最新の在庫を取得できませんでした。履歴詳細に戻って開き直してください。"
        } catch (e: JsonParseException) {
            "最新の在庫を読み取れませんでした。履歴詳細に戻って開き直してください。"
        }
    }

    fun confirmResult(id: String) {
        isSending = true
        message = null
        scope.launch {
            try {
                when (val outcome = lookupResult(id)) {
                    is OperationCheck.Succeeded -> {
                        val change = outcome.changes.singleOrNull()
                        if (change == null) {
                            message = "訂正結果を読み取れませんでした。改めて結果を確認してください。"
                        } else {
                            result = change
                            pending = null
                        }
                    }
                    is OperationCheck.Rejected -> {
                        pending = null
                        message = if (outcome.code == "VERSION_CONFLICT") refreshAfterConflict() else outcome.message
                    }
                    is OperationCheck.Unknown -> message = outcome.message
                }
            } finally {
                isSending = false
            }
        }
    }

    fun send(quantity: Int) {
        val request = pending ?: CorrectionRequest(
            UUID.randomUUID().toString(), transactionId, quantity, reason.trim(), expectedVersion
        )
        pending = request
        isSending = true
        message = null
        scope.launch {
            try {
                val change = submit(request)
                if (change == null) {
                    // 確定後の数量が取れなければ完了表示を出さず、同じIDを残す。
                    message = "訂正結果を読み取れません。同じ内容で再送してください。"
                } else {
                    result = change
                    pending = null
                }
            } catch (e: HttpException) {
                val error = e.readOperationError()
                // 409と422は拒否が確定しているので、次は新しい操作IDを使う。
                if (e.code() == 409 || e.code() == 422) pending = null
                message = error.message ?: "訂正できませんでした（HTTP ${e.code()}）"

                if (error.code == "VERSION_CONFLICT") {
                    message = refreshAfterConflict()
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

    // 結果が不明な操作IDを画面に残し、同じ操作として再送できるようにする。
    BackHandler { if (canLeave) onBack() }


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

        result?.let { Text("訂正完了。棚の在庫：${it.before} 個 → ${it.after} 個") }
        message?.let { Text(it) }
        operationId?.let { id ->
            Button(onClick = { confirmResult(id) }, enabled = !isSending) { Text("結果を確認する") }
        }
        if (result == null) Button(
            onClick = { correctedQuantity?.let { send(it) } },
            // 数量と理由がそろい、訂正前と数量が違うときだけ押せる。
            enabled = !isSending && (operationId != null || (!needsReload && reason.isNotBlank() &&
                correctedQuantity != null && correctedQuantity != effectiveQuantity))
        ) {
            Text(
                when {
                    isSending -> "送信中…"
                    operationId != null -> "同じ内容で再送"
                    else -> "訂正を確定"
                }
            )
        }
        Button(onClick = onBack, enabled = canLeave) { Text("履歴詳細に戻る") }

    }
}

@Preview(showBackground = true)
@Composable
private fun CorrectionScreenPreview() {
    // APIの代わりに練習用の数字を渡す。
        CorrectionScreen(
        transactionId = 1,
        expectedVersion = 1,
        effectiveQuantity = 100,
        currentQuantity = 80,
        onBack = {},
        reload = {},
        lookupResult = { OperationCheck.Unknown("まだ結果がありません") },
        submit = { null }
    )

}

// 商品・棚で在庫と履歴を検索し、履歴１件の詳細を表示する。
package com.example.miniwms.ui.inventory

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.miniwms.data.remote.ApiClient
import com.example.miniwms.data.remote.HistoryItem
import com.example.miniwms.data.remote.LookupOption
import com.example.miniwms.data.remote.StockResult
import com.example.miniwms.ui.components.InventorySelectors
import com.example.miniwms.ui.components.InventorySelectBox
import com.example.miniwms.ui.components.checkOperation
import com.example.miniwms.ui.correction.CorrectionScreen
import java.io.IOException
import java.util.Calendar
import kotlinx.coroutines.launch
import retrofit2.HttpException

// 画面の日本語ラベルと、履歴APIに送る処理区分の対応。
private val historyTypes = listOf(
    LookupOption("in", "入庫"),
    LookupOption("out", "出庫"),
    LookupOption("move", "移動"),
    LookupOption("correct", "入庫訂正")
)

@Composable
fun InventoryLookupScreen(
    token: String,
    canCorrect: Boolean,
    startWithHistory: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showHistory by remember { mutableStateOf(startWithHistory) }
    var product by remember { mutableStateOf<LookupOption?>(null) }
    var location by remember { mutableStateOf<LookupOption?>(null) }
    var historyType by remember { mutableStateOf<LookupOption?>(null) }
    var startDate by remember { mutableStateOf<HistoryDate?>(null) }
    var endDate by remember { mutableStateOf<HistoryDate?>(null) }
    var stock by remember { mutableStateOf<StockResult?>(null) }
    var history by remember { mutableStateOf<List<HistoryItem>?>(null) }
    var detailId by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var isSearching by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val authorization = "Bearer $token"
    val period = HistoryPeriod(startDate, endDate)

    fun search(historySearch: Boolean) {
        if (isSearching || (historySearch && !period.isValid)) return
        val productCode = product?.code
        val locationCode = location?.code
        val operationType = historyType?.code
        showHistory = historySearch
        isSearching = true
        error = null
        scope.launch {
            try {
                if (historySearch) {
                    history = ApiClient.inventoryLookupApi.history(
                        authorization, productCode, locationCode, operationType, period.fromUtc(), period.toUtcExclusive()
                    ).data
                } else {
                    stock = ApiClient.inventoryLookupApi.stocks(authorization, productCode, locationCode).data
                }
            } catch (e: HttpException) {
                error = if (e.code() == 404) "商品または棚が見つかりません" else "検索に失敗しました（HTTP ${e.code()}）"
            } catch (e: IOException) {
                error = "通信に失敗しました。もう一度検索してください"
            } finally {
                isSearching = false
            }
        }
    }

    fun clearResults() {
        stock = null
        history = null
        error = null
    }

    fun goBack() {
        when {
            detailId != null -> detailId = null
            showHistory && !startWithHistory -> {
                showHistory = false
                error = null
            }
            else -> onBack()
        }
    }

    BackHandler { if (!isSearching) goBack() }
    val selectedId = detailId
    if (selectedId != null) {
        HistoryDetail(
            token = token,
            id = selectedId,
            canCorrect = canCorrect,
            onBack = ::goBack,
            onSelectRelated = { detailId = it },
            modifier = modifier
        )
        return
    }

    val validSearch = if (showHistory) period.isValid else product != null || location != null
    val currentStock = stock
    val currentHistory = history
    LazyColumn(
        modifier = modifier.fillMaxWidth().imePadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(onClick = ::goBack, enabled = !isSearching) {
                Text(if (showHistory && !startWithHistory) "在庫照会に戻る" else "メニューに戻る")
            }
        }
        item { Text(if (showHistory) "在庫履歴" else "在庫照会", style = MaterialTheme.typography.headlineSmall) }
        item {
            InventorySelectors(
                token = token,
                product = product,
                onProductSelected = {
                    product = it
                    clearResults()
                },
                location = location,
                onLocationSelected = {
                    location = it
                    clearResults()
                },
                enabled = !isSearching
            )
        }
        if (showHistory) {
            item {
                InventorySelectBox(
                    label = "処理区分", selected = historyType, options = historyTypes,
                    enabled = !isSearching, allowUnspecified = true,
                    onSelect = { historyType = it; clearResults() }
                )
            }
            item { Text("期間（日本時間）") }
            item {
                HistoryDateField("開始日", startDate, !isSearching) {
                    startDate = it
                    clearResults()
                }
            }
            item {
                HistoryDateField("終了日", endDate, !isSearching) {
                    endDate = it
                    clearResults()
                }
            }
            if (!period.isValid) {
                item { Text("終了日は開始日と同じ日か後の日を選んでください。", color = MaterialTheme.colorScheme.error) }
            }
        }
        item {
            Button(onClick = { search(showHistory) }, enabled = !isSearching && validSearch) {
                Text(if (isSearching) "検索中…" else "検索")
            }
        }
        if (!showHistory) {
            // 選択した商品・棚のコードを、そのまま履歴検索にも使う。
            item {
                TextButton(onClick = { search(true) }, enabled = !isSearching && validSearch && period.isValid) {
                    Text("この条件で履歴を見る")
                }
            }
        }

        val currentError = error
        when {
            isSearching -> Unit
            currentError != null -> item { Text(currentError, color = MaterialTheme.colorScheme.error) }
            showHistory && currentHistory != null -> {
                if (currentHistory.isEmpty()) item { Text("履歴がありません") }
                items(currentHistory, key = { it.id }) { row ->
                    TextButton(onClick = { detailId = row.id }) {
                        Text("${historyTimestampInJapan(row.createdAt)}\n${row.summary()}")
                    }
                }
            }
            !showHistory && currentStock != null -> {
                currentStock.totalQuantity?.let { total -> item { Text("合計 $total 個") } }
                if (currentStock.items.isEmpty()) item { Text("在庫の記録がありません") }
                items(currentStock.items) { row ->
                    Text("${row.productCode} ${row.productName}\n${row.locationCode} ${row.locationName}：${row.quantity} 個")
                }
            }
        }
    }
}

@Composable
private fun HistoryDateField(label: String, date: HistoryDate?, enabled: Boolean, onChange: (HistoryDate?) -> Unit) {
    val context = LocalContext.current
    var showPicker by remember { mutableStateOf(false) }
    if (showPicker) {
        DisposableEffect(context) {
            val initial = date?.midnight() ?: Calendar.getInstance(warehouseTimeZone)
            val picker = DatePickerDialog(
                context,
                { _, year, month, day -> onChange(HistoryDate(year, month + 1, day)) },
                initial.get(Calendar.YEAR),
                initial.get(Calendar.MONTH),
                initial.get(Calendar.DAY_OF_MONTH)
            )
            picker.setOnDismissListener { showPicker = false }
            picker.show()
            onDispose {
                picker.setOnDismissListener(null)
                picker.dismiss()
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { showPicker = true },
            enabled = enabled
        ) { Text("$label：${date?.display() ?: "指定なし"}") }
        if (date != null) TextButton(onClick = { onChange(null) }, enabled = enabled) { Text("解除") }
    }
}

@Composable
private fun HistoryDetail(
    token: String,
    id: Long,
    canCorrect: Boolean,
    onBack: () -> Unit,
    onSelectRelated: (Long) -> Unit,
    modifier: Modifier
) {
    val authorization = "Bearer $token"
    var detail by remember(id) { mutableStateOf<HistoryItem?>(null) }
    var error by remember(id) { mutableStateOf<String?>(null) }
    var showCorrection by remember(id) { mutableStateOf(false) }
    var reloadDetail by remember(id) { mutableStateOf(0) }

    LaunchedEffect(id, authorization, reloadDetail) {
        error = null
        try {
            detail = ApiClient.inventoryLookupApi.detail(authorization, id).data
        } catch (e: HttpException) {
            error = "履歴を取得できませんでした（HTTP ${e.code()}）"
        } catch (e: IOException) {
            error = "履歴の通信に失敗しました"
        }
    }

    val row = detail
    val effectiveQuantity = row?.effectiveQuantity
    val currentQuantity = row?.currentQuantity
    val canOpenCorrection = canCorrect && row?.operationType == "in" && row.version != null &&
        effectiveQuantity != null && currentQuantity != null

    if (showCorrection && canOpenCorrection) {
        LazyColumn(modifier = modifier.fillMaxWidth().imePadding()) {
            item {
                CorrectionScreen(
                    transactionId = row.id,
                    expectedVersion = row.version,
                    effectiveQuantity = effectiveQuantity,
                    currentQuantity = currentQuantity,
                    onBack = {
                        showCorrection = false
                        // 確定後に履歴へ戻ったら、数量とversionを取り直す。
                        detail = null
                        reloadDetail++
                    },
                    reload = {
                        // nullを挟まずに差し替え、訂正画面の入力を残す。
                        detail = ApiClient.inventoryLookupApi.detail(authorization, id).data
                    },
                    lookupResult = { operationId -> checkOperation(token, operationId) },
                    submit = { request ->
                        ApiClient.correctionApi.correct(authorization, request).data.changes.singleOrNull()
                    }
                )
            }
        }
        return
    }

    LazyColumn(modifier = modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Button(onClick = onBack) { Text("履歴一覧に戻る") } }
        item { Text("履歴詳細", style = MaterialTheme.typography.headlineSmall) }
        if (row == null) {
            item { Text(error ?: "履歴を取得中…") }
        } else {
            item { Text(row.summary()) }
            item { Text("確定日時 ${historyTimestampInJapan(row.createdAt)}") }
            // 入庫の詳細に３つの値がそろっていたら、確認用に表示する。
            if (row.effectiveQuantity != null && row.currentQuantity != null && row.version != null) {
                item { Text("訂正前の入庫数量：${row.effectiveQuantity} 個") }
                item { Text("現在の棚在庫：${row.currentQuantity} 個") }
                item { Text("在庫の version：${row.version}") }
            }
            // 入庫を開いた管理者だけに、訂正画面へのボタンを表示する。
            if (canOpenCorrection) {
                item { Button(onClick = { showCorrection = true }) { Text("入庫数量を訂正する") } }
            }
            row.correctionReason?.let { reason -> item { Text("訂正理由 $reason") } }
            items(row.relatedTransactionIds.orEmpty()) { relatedId ->
                TextButton(onClick = { onSelectRelated(relatedId) }) { Text("関連履歴 #$relatedId") }
            }
        }
    }
}

private fun HistoryItem.summary(): String {
    val kind = when (operationType) {
        "in" -> "入庫"
        "out" -> "出庫"
        "move" -> "移動"
        "correct" -> "訂正"
        else -> operationType
    }
    val change = if (quantityChange > 0) "+$quantityChange" else quantityChange.toString()
    return "$kind $productCode $productName・$locationCode・$change 個\n作業者 ${user.name}"
}

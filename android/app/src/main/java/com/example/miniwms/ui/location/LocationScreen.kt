// 管理者向けの棚一覧。登録と名称変更は、一覧の上に開くダイアログで行う。
package com.example.miniwms.ui.location

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.miniwms.data.remote.LocationItem
import com.example.miniwms.data.remote.LocationRequest
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.IOException
import kotlinx.coroutines.launch
import retrofit2.HttpException

@Composable
fun LocationScreen(token: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val authorization = "Bearer $token"
    val scope = rememberCoroutineScope()
    var shelves by remember { mutableStateOf<List<LocationItem>?>(null) }
    var searchInput by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var listError by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<LocationItem?>(null) }
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var editorError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(token, search, reload) {
        shelves = null
        listError = null
        try {
            shelves = ApiClient.locationApi.list(authorization, search.ifBlank { null }).data
        } catch (error: HttpException) {
            listError = "棚一覧を取得できませんでした（HTTP ${error.code()}）"
        } catch (error: IOException) {
            listError = "棚一覧の通信に失敗しました"
        } catch (error: JsonParseException) {
            listError = "棚一覧を読み取れませんでした"
        }
    }

    fun openEditor(shelf: LocationItem?) {
        selected = shelf
        code = shelf?.code.orEmpty()
        name = shelf?.name.orEmpty()
        editorError = null
        editorOpen = true
    }

    fun save() {
        val shelf = selected
        isSaving = true
        editorError = null
        scope.launch {
            try {
                val saved = if (shelf == null) {
                    ApiClient.locationApi.register(authorization, LocationRequest(code.trim(), name.trim())).data
                } else {
                    // 名称変更では既存の棚IDを指定し、棚名だけを送る。
                    ApiClient.locationApi.rename(authorization, shelf.id, LocationRequest(name = name.trim())).data
                }
                notice = if (shelf == null) "${saved.code} を登録しました" else "${saved.code} の棚名を変更しました"
                if (shelf == null) {
                    searchInput = ""
                    search = ""
                }
                editorOpen = false
                reload++
            } catch (error: HttpException) {
                val body = runCatching {
                    JsonParser.parseString(error.response()?.errorBody()?.string() ?: "{}").asJsonObject
                }.getOrNull()
                editorError = runCatching { body?.get("message")?.asString }.getOrNull()
                    ?: "保存できませんでした（HTTP ${error.code()}）"
            } catch (error: IOException) {
                editorError = "通信に失敗しました。一覧で保存されたか確認してください。"
                reload++
            } catch (error: JsonParseException) {
                editorError = "結果を読み取れませんでした。一覧で保存されたか確認してください。"
                reload++
            } finally {
                isSaving = false
            }
        }
    }

    BackHandler { if (!isSaving) onBack() }
    LazyColumn(
        modifier = modifier.fillMaxWidth().imePadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Button(onClick = onBack) { Text("メニューに戻る") } }
        item { Text("棚一覧", style = MaterialTheme.typography.headlineSmall) }
        item {
            OutlinedTextField(
                value = searchInput, onValueChange = { searchInput = it },
                label = { Text("棚コード・棚名") }, singleLine = true
            )
        }
        item { Button(onClick = { search = searchInput.trim(); reload++ }) { Text("検索") } }
        item { Button(onClick = { openEditor(null) }) { Text("棚登録") } }
        notice?.let { item { Text(it) } }
        val currentShelves = shelves
        when {
            listError != null -> item { Text(listError.orEmpty(), color = MaterialTheme.colorScheme.error) }
            currentShelves == null -> item { Text("棚を取得中…") }
            currentShelves.isEmpty() -> item { Text("棚がありません") }
            else -> items(currentShelves, key = { it.id }) { shelf ->
                TextButton(onClick = { openEditor(shelf) }) { Text("${shelf.code} ${shelf.name} を編集") }
            }
        }
    }

    if (editorOpen) {
        val isNew = selected == null
        AlertDialog(
            onDismissRequest = { if (!isSaving) editorOpen = false },
            title = { Text(if (isNew) "棚登録" else "$code の棚名変更") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isNew) OutlinedTextField(
                        value = code, onValueChange = { code = it },
                        label = { Text("棚コード") }, singleLine = true, enabled = !isSaving
                    )
                    OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        label = { Text("棚名") }, singleLine = true, enabled = !isSaving
                    )
                    editorError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(
                    onClick = ::save,
                    enabled = !isSaving && name.trim().length in 1..100 &&
                        (!isNew || code.trim().length in 1..20)
                ) { Text(if (isSaving) "保存中…" else "保存") }
            },
            dismissButton = {
                TextButton(onClick = { editorOpen = false }, enabled = !isSaving) { Text("キャンセル") }
            }
        )
    }
}

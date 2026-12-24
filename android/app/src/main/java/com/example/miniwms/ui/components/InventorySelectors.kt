// 商品と棚の候補を取得し、入庫・在庫照会・在庫履歴で共通のセレクトボックスを表示する。
package com.example.miniwms.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.miniwms.data.remote.ApiClient
import com.example.miniwms.data.remote.LookupOption
import com.example.miniwms.data.remote.LookupOptions
import java.io.IOException
import retrofit2.HttpException

@Composable
fun InventorySelectors(
    token: String,
    product: LookupOption?,
    onProductSelected: (LookupOption?) -> Unit,
    location: LookupOption?,
    onLocationSelected: (LookupOption?) -> Unit,
    enabled: Boolean,
    required: Boolean = false,
    receivableOnly: Boolean = false
) {
    var options by remember(token, receivableOnly) { mutableStateOf<LookupOptions?>(null) }
    var error by remember(token, receivableOnly) { mutableStateOf<String?>(null) }
    var attempt by remember(token, receivableOnly) { mutableStateOf(0) }

    LaunchedEffect(token, receivableOnly, attempt) {
        error = null
        try {
            options = ApiClient.inventoryLookupApi.options("Bearer $token", receivable = receivableOnly).data
        } catch (e: HttpException) {
            error = "候補を取得できませんでした（HTTP ${e.code()}）"
        } catch (e: IOException) {
            error = "商品・棚の候補を取得できませんでした"
        }
    }

    val currentOptions = options
    val currentError = error
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            currentOptions != null -> {
                val allowUnspecified = !required
                InventorySelectBox("商品", product, currentOptions.products, enabled, allowUnspecified, onProductSelected)
                InventorySelectBox("棚", location, currentOptions.locations, enabled, allowUnspecified, onLocationSelected)
            }
            currentError != null -> {
                Text(currentError, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { attempt++ }, enabled = enabled) { Text("候補を読み直す") }
            }
            else -> Text("商品・棚の候補を取得中…")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InventorySelectBox(
    label: String,
    selected: LookupOption?,
    options: List<LookupOption>,
    enabled: Boolean,
    allowUnspecified: Boolean,
    onSelect: (LookupOption?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("") }
    val open = expanded && enabled

    fun dismiss() {
        expanded = false
        filter = ""
    }

    // 読み取り専用の欄をタップすると、その欄にひも付いた候補メニューが開く。
    ExposedDropdownMenuBox(
        expanded = open,
        onExpandedChange = { if (it && enabled) expanded = true else dismiss() },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selected?.let { "${it.code} ${it.name}" } ?: if (allowUnspecified) "指定なし" else "",
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            placeholder = { Text("${label}を選択") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            singleLine = true,
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled).fillMaxWidth()
        )

        ExposedDropdownMenu(expanded = open, onDismissRequest = ::dismiss, modifier = Modifier.heightIn(max = 280.dp)) {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                label = { Text("コード・名前で絞り込む") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            )
            if (allowUnspecified) {
                DropdownMenuItem(text = { Text("指定なし") }, onClick = {
                    dismiss()
                    onSelect(null)
                })
            }

            val query = filter.trim()
            val matching = options.filter {
                it.code.contains(query, ignoreCase = true) || it.name.contains(query, ignoreCase = true)
            }
            if (matching.isEmpty()) Text("該当する候補がありません", modifier = Modifier.padding(12.dp))
            matching.forEach { option ->
                DropdownMenuItem(text = { Text("${option.code} ${option.name}") }, onClick = {
                    dismiss()
                    onSelect(option)
                })
            }
        }
    }
}

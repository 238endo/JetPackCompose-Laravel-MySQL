// ログイン後のメニュー。作業者名と利用できる画面へのボタンを表示する。
package com.example.miniwms.ui.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Composable
fun MainMenuScreen(
    workerName: String, // ログインAPIから受け取った作業者名を、後でここに渡す。
    onOpenProductList: (() -> Unit)?,  // 管理者の場合だけ商品マスタを開く処理を受け取る。
    onOpenReceiving: () -> Unit,    // 入庫ボタンを押したときに実行する処理。
    onOpenShipping: () -> Unit,
    onOpenTransfer: () -> Unit,

    onOpenInventory: () -> Unit,
        onOpenHistory: () -> Unit,
        onOpenBarcode: () -> Unit,
        onLogout: () -> Unit,
    isLoggingOut: Boolean = false,
    logoutError: String? = null,
    onOpenLocations: (() -> Unit)? = null
){
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("メインメニュー")
        Text("作業者:$workerName")

        Button(onClick = onOpenReceiving) {
            Text("入庫")
        }
        Button(onClick = onOpenShipping) { Text("出庫") }
        Button(onClick = onOpenTransfer) { Text("在庫移動") }


        Button(onClick = onOpenInventory) { Text("在庫照会") }
        Button(onClick = onOpenHistory) { Text("在庫履歴") }
        Button(onClick = onOpenBarcode) { Text("バーコード照会") }


        onOpenProductList?.let { Button(onClick = it) { Text("商品一覧") } }
        onOpenLocations?.let { Button(onClick = it) { Text("棚一覧") } }

        logoutError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        OutlinedButton(onClick = onLogout, enabled = !isLoggingOut) {
            Text(if (isLoggingOut) "ログアウト中…" else "ログアウト")
        }

    }
}

// Android StudioのPreviewで、仮の作業者名を使って見た目を確認する。
@Preview(showBackground = true)
@Composable
private fun MainMenuScreenPreview() {
    MainMenuScreen(
        workerName = "テスト作業者",
        onOpenProductList = {}, // Previewではボタンを押したときの処理を空にしておく。
        onOpenReceiving = {},
        onOpenShipping = {},
        onOpenTransfer = {},

        onOpenInventory = {},
                onOpenHistory = {},
                onOpenBarcode = {},
        onLogout = {}


    )
}

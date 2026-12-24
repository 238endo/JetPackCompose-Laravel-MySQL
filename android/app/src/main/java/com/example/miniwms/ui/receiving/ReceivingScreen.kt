// メインメニューから開く入庫画面。共通フォームを入庫として表示する。
package com.example.miniwms.ui.receiving

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.miniwms.ui.components.StockAdjustmentScreen
import com.example.miniwms.ui.components.StockDirection

@Composable
fun ReceivingScreen(token: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    StockAdjustmentScreen(token, StockDirection.Receiving, onBack, modifier)
}

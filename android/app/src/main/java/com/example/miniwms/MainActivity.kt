// Composeを起動し、ログイン状態とメニューの選択に応じて画面を切り替える。
package com.example.miniwms

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.miniwms.data.remote.ApiClient
import com.example.miniwms.data.remote.LoginData
import com.example.miniwms.ui.barcode.BarcodeScreen

import java.io.IOException
import kotlinx.coroutines.launch
import com.example.miniwms.ui.components.StockAdjustmentScreen
import com.example.miniwms.ui.components.StockDirection
import com.example.miniwms.ui.login.LoginScreen
import com.example.miniwms.ui.location.LocationScreen
import com.example.miniwms.ui.inventory.InventoryLookupScreen
import com.example.miniwms.ui.menu.MainMenuScreen
import com.example.miniwms.ui.product.ProductListRoute
import com.example.miniwms.ui.receiving.ReceivingScreen
import com.example.miniwms.ui.theme.MiniWMSTheme
import com.example.miniwms.ui.transfer.TransferScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MiniWMSTheme {
                var loginData by remember { mutableStateOf<LoginData?>(null) }
                var loginId by remember { mutableStateOf("") }
                var requiresLogin by remember { mutableStateOf(false) }
                var confirmLeave by remember { mutableStateOf(false) }
                var screen by remember { mutableStateOf(MenuScreen.Menu) }
                var isLoggingOut by remember { mutableStateOf(false) }
                var logoutError by remember { mutableStateOf<String?>(null) }
                val scope = rememberCoroutineScope()

                LaunchedEffect(Unit) {
                    ApiClient.expiredSessions.collect { authorization ->
                        val activeLogin = loginData
                        // 古い通信の応答が再ログイン後に届いても、新しいログインには影響させない。
                        if (activeLogin != null && authorization == "Bearer ${activeLogin.token}") {
                            requiresLogin = true
                        }
                    }
                }

                // サーバーがトークンを削除できたら（401は削除済み・失効済み）、ログイン情報を捨てる。
                fun logout(token: String) {
                    isLoggingOut = true
                    logoutError = null
                    scope.launch {
                        try {
                            val response = ApiClient.logoutApi.logout("Bearer $token")
                            if (response.isSuccessful || response.code() == 401) {
                                loginData = null
                                requiresLogin = false
                                screen = MenuScreen.Menu
                            } else {
                                logoutError = "ログアウトできませんでした（HTTP ${response.code()}）"
                            }
                        } catch (e: IOException) {
                            logoutError = "通信に失敗しました。もう一度ログアウトしてください。"
                        } finally {
                            isLoggingOut = false
                        }
                    }
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val currentLogin = loginData

                    if(currentLogin == null) {
                        LoginScreen(
                            modifier = Modifier.padding(innerPadding),
                            // 名前付きの関数で書く場合は、LoginScreen の呼び出しより前に次の関数を置く。
                            // fun saveLoginResult(result: LoginData, id: String) { loginData = result; loginId = id }
                            // 引数は onLoginSuccess = ::saveLoginResult と書ける。
                            onLoginSuccess = { result, id ->
                                loginData = result
                                loginId = id
                            }
                        )
                    } else if (screen == MenuScreen.Products) {
                        ProductListRoute(
                            token = currentLogin.token,
                            canManage = currentLogin.user.role == "admin",
                            onBack = { screen = MenuScreen.Menu },
                            modifier = Modifier.padding(innerPadding)
                        )
                    } else if (screen == MenuScreen.Locations && currentLogin.user.role == "admin") {
                        LocationScreen(
                            token = currentLogin.token,
                            onBack = { screen = MenuScreen.Menu },
                            modifier = Modifier.padding(innerPadding)
                        )
                    } else if (screen == MenuScreen.Receiving) {
                        ReceivingScreen(
                            token = currentLogin.token,
                            onBack = { screen = MenuScreen.Menu },
                            modifier = Modifier.padding(innerPadding)
                        )
                    } else if (screen == MenuScreen.Shipping) {
                        StockAdjustmentScreen(
                            token = currentLogin.token,
                            direction = StockDirection.Shipping,
                            onBack = { screen = MenuScreen.Menu },
                            modifier = Modifier.padding(innerPadding)
                        )
                    } else if (screen == MenuScreen.Transfer) {
                        TransferScreen(
                            token = currentLogin.token,
                            onBack = { screen = MenuScreen.Menu },
                            modifier = Modifier.padding(innerPadding)
                        )
                    } else if (screen == MenuScreen.Barcode) {
                        BarcodeScreen(
                            token = currentLogin.token,
                            onBack = { screen = MenuScreen.Menu },
                            modifier = Modifier.padding(innerPadding)
                        )
                    } else if (screen == MenuScreen.Inventory || screen == MenuScreen.History) {
                        InventoryLookupScreen(
                            token = currentLogin.token,
                            canCorrect = currentLogin.user.role == "admin",
                            startWithHistory = screen == MenuScreen.History,
                            onBack = { screen = MenuScreen.Menu },
                            modifier = Modifier.padding(innerPadding)
                        )
                    } else {
                        Box(modifier = Modifier.padding(innerPadding)) {
                            MainMenuScreen(
                                workerName = currentLogin.user.name,
                                // 管理者にだけマスタ画面への操作を渡す。APIでも管理者権限を確認する。
                                onOpenProductList = if (currentLogin.user.role == "admin") {
                                    { screen = MenuScreen.Products }
                                } else null,
                                onOpenLocations = if (currentLogin.user.role == "admin") {
                                    { screen = MenuScreen.Locations }
                                } else null,
                                onOpenReceiving = { screen = MenuScreen.Receiving },
                                onOpenShipping = { screen = MenuScreen.Shipping },
                                onOpenTransfer = { screen = MenuScreen.Transfer },
                                onOpenInventory = { screen = MenuScreen.Inventory },
                                onOpenHistory = { screen = MenuScreen.History },
                                onOpenBarcode = { screen = MenuScreen.Barcode },

                                onLogout = { logout(currentLogin.token) },
                                isLoggingOut = isLoggingOut,
                                logoutError = logoutError
                            )
                        }
                    }
                }

                val lockedUser = loginData?.user
                if (requiresLogin && lockedUser != null) {
                    // 画面を作り直すと未確定の操作IDが消えるので、手前に再ログイン画面を重ねる。
                    Dialog(
                        onDismissRequest = {},
                        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
                    ) {
                        Surface {
                            Column(modifier = Modifier.imePadding()) {
                                LoginScreen(
                                    modifier = Modifier.weight(1f, fill = false),
                                    previousLoginId = loginId,
                                    expectedUserId = lockedUser.id,
                                    onLoginSuccess = { result, _ ->
                                        loginData = result
                                        requiresLogin = false
                                        confirmLeave = false
                                    }
                                )
                                TextButton(
                                    onClick = { confirmLeave = true },
                                    modifier = Modifier.padding(start = 12.dp)
                                ) { Text("作業画面を閉じる") }
                            }
                        }
                    }
                    if (confirmLeave) {
                        AlertDialog(
                            onDismissRequest = { confirmLeave = false },
                            title = { Text("作業画面を閉じますか？") },
                            text = { Text("画面の入力と操作IDが消えます。結果が不明な操作は、再度送る前に在庫履歴を確認してください。") },
                            confirmButton = {
                                TextButton(onClick = {
                                    confirmLeave = false
                                    requiresLogin = false
                                    loginData = null
                                    screen = MenuScreen.Menu
                                }) { Text("閉じる") }
                            },
                            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("再ログインに戻る") } }
                        )
                    }
                }
            }
        }
    }
}

private enum class MenuScreen { Menu, Products, Locations, Receiving, Shipping, Transfer, Inventory, History, Barcode }

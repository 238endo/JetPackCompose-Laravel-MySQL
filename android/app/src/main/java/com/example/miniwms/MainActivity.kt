// Composeを起動し、ログイン状態とメニューの選択に応じて画面を切り替える。
package com.example.miniwms

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.miniwms.data.remote.ApiClient
import com.example.miniwms.data.remote.LoginData
import com.example.miniwms.ui.barcode.BarcodeScreen

import java.io.IOException
import kotlinx.coroutines.launch
import com.example.miniwms.ui.components.StockAdjustmentScreen
import com.example.miniwms.ui.components.StockDirection
import com.example.miniwms.ui.login.LoginScreen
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
                var screen by remember { mutableStateOf(MenuScreen.Menu) }
                var isLoggingOut by remember { mutableStateOf(false) }
                var logoutError by remember { mutableStateOf<String?>(null) }
                val scope = rememberCoroutineScope()

                // サーバーがトークンを削除できたら（401は削除済み・失効済み）、ログイン情報を捨てる。
                fun logout(token: String) {
                    isLoggingOut = true
                    logoutError = null
                    scope.launch {
                        try {
                            val response = ApiClient.logoutApi.logout("Bearer $token")
                            if (response.isSuccessful || response.code() == 401) {
                                loginData = null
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
                            // fun saveLoginResult(result: LoginData) { loginData = result }
                            // 引数は onLoginSuccess = ::saveLoginResult と書ける。
                            // LoginScreen の onLoginSuccess(response.data) で、result に response.data が入る。
                            onLoginSuccess = {result -> loginData = result}
                        )
                    } else if (screen == MenuScreen.Products) {
                        ProductListRoute(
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
                                onOpenProductList = { screen = MenuScreen.Products },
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
            }
        }
    }
}

private enum class MenuScreen { Menu, Products, Receiving, Shipping, Transfer, Inventory, History, Barcode }

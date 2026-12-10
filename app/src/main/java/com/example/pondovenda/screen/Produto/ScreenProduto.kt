package com.example.pondovenda.screen.Produto

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.pondovenda.screen.CommonDrawerContent
import com.example.pondovenda.viewmodel.ProdutoViewModel
import com.example.pondovenda.viewmodel.SyncViewModel

@Composable
fun ScreenProduto(
    locCodi: String,
    navController: NavHostController,
    userName: String,
    empCodi: String,
    cxaCodi: String,
    venCodi: String,
    usCD: String,
    syncViewModel: SyncViewModel,
    produtoViewModel: ProdutoViewModel = viewModel(key = "screen_produto_catalogo_$locCodi"),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pending?.invoke()
        pending = null
    }
    ScreenProdutoContent(
        locCodi, empCodi, cxaCodi, venCodi, usCD, context, produtoViewModel,
        onProdutoClick = { product ->
            navController.navigate("produto_detalhes/${product.proCodi}/$locCodi/$empCodi/$cxaCodi/$venCodi/$usCD/$userName") {
                launchSingleTop = true
                restoreState = true
            }
        },
        requestScan = { granted ->
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                granted()
            } else {
                pending = granted
                launcher.launch(Manifest.permission.CAMERA)
            }
        },
        scanner = { result, close -> BarcodeScannerView(result, close) },
        drawer = { state ->
            CommonDrawerContent(
                navController, navController.currentBackStackEntry?.destination?.route, scope, state,
                locCodi, userName, empCodi, cxaCodi, venCodi, usCD, syncViewModel,
            )
        },
    )
}

@Composable
fun BarcodeScannerView(
    onBarcodeScanned: (String) -> Unit,
    onClose: () -> Unit
) {
    LeitorCodigoBarrasCamera(
        onBarcodeScanned = onBarcodeScanned,
        onClose = onClose
    )
}


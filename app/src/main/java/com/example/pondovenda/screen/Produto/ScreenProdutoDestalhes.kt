package com.example.pondovenda.screen.Produto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.pondovenda.screen.CommonDrawerContent
import com.example.pondovenda.viewmodel.SyncViewModel
import com.example.pondovenda.viewmodel.ProdutoViewModel

@Composable
fun ScreenProdutoDetalhes(
    proCodi: String,
    locCodi: String,
    empCodi: String,
    cxaCodi: String,
    venCodi: String,
    usCD: String,
    navController: NavHostController,
    userName: String,
    syncViewModel: SyncViewModel,
    produtoViewModel: ProdutoViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ScreenProdutoDetalhesContent(
        proCodi, locCodi, venCodi, context, produtoViewModel,
        onBack = { navController.popBackStack() },
        openImage = { photo ->
            navController.currentBackStackEntry?.savedStateHandle?.set("mftFoto", photo)
            navController.navigate("imageZoom/$proCodi")
        },
        drawer = { state ->
            CommonDrawerContent(
                navController, navController.currentBackStackEntry?.destination?.route, scope, state,
                locCodi, userName, empCodi, cxaCodi, venCodi, usCD, syncViewModel,
            )
        },
    )
}

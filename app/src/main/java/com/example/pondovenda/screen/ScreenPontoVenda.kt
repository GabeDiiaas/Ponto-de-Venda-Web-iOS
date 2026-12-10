package com.example.pondovenda.screen

import android.content.Context
import android.widget.Toast
import androidx.compose.material3.DrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.pondovenda.viewmodel.CadastroProdutoViewModel
import com.example.pondovenda.viewmodel.SyncViewModel
import kotlinx.coroutines.CoroutineScope

@Composable
fun CadastroProductoScreen(
    navController: NavHostController,
    drawerState: DrawerState,
    scope: CoroutineScope,
    userName: String,
    viewModel: CadastroProdutoViewModel = viewModel(),
    drawerOpenedOnce: Boolean,
    syncViewModel: SyncViewModel,
    onDrawerOpened: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("user_data", Context.MODE_PRIVATE)
    val locCodi by viewModel.locCodi.collectAsState()
    val empCodi by viewModel.empCodi.collectAsState()
    val cxaCodi by viewModel.cxaCodi.collectAsState()
    val venCodi by viewModel.venCodi.collectAsState()
    val usCD by viewModel.usCD.collectAsState()
    CadastroProductoContent(
        drawerState, scope, context, viewModel, drawerOpenedOnce,
        prefs.getString("loc_nome_fantasia", "").orEmpty(),
        prefs.getString("nome", "").orEmpty(),
        onDrawerOpened,
        onMessage = { message, long ->
            Toast.makeText(context, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
        },
        onNewOrder = {
            navController.navigate("telaAdicionarProduto/$locCodi/$empCodi/$cxaCodi/$venCodi/$usCD")
        },
        onContinueOrder = { navController.navigate(it) },
    ) {
        CommonDrawerContent(
            navController, "", scope, drawerState, locCodi, userName,
            empCodi, cxaCodi, venCodi, usCD, syncViewModel,
        )
    }
}

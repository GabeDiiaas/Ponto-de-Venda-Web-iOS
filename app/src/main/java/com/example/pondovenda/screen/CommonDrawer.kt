package com.example.pondovenda.screen

import androidx.compose.material3.DrawerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import com.example.pondovenda.model.SessionManager
import com.example.pondovenda.viewmodel.SyncViewModel
import kotlinx.coroutines.CoroutineScope

@Composable
fun CommonDrawerContent(
    navController: NavHostController,
    currentRoute: String?,
    scope: CoroutineScope,
    drawerState: DrawerState,
    locCodi: String,
    userName: String,
    empCodi: String,
    cxaCodi: String,
    venCodi: String,
    usCD: String,
    syncViewModel: SyncViewModel,
    modifier: Modifier = Modifier
) {
    val currentSection = when {
        currentRoute?.startsWith("cadastro_produto") == true -> DrawerSection.ORDERS
        currentRoute?.startsWith("cliente") == true -> DrawerSection.CLIENTS
        currentRoute?.startsWith("produtos") == true -> DrawerSection.PRODUCTS
        currentRoute?.startsWith("opcoes") == true -> DrawerSection.OPTIONS
        else -> null
    }
    PdvDrawerContent(
        currentRoute = currentSection,
        scope = scope,
        drawerState = drawerState,
        userName = userName,
        syncViewModel = syncViewModel,
        onNavigate = { section ->
            val storePath = "${locCodi.trim()}/$empCodi/$cxaCodi/$venCodi/$usCD"
            val route = when (section) {
                DrawerSection.ORDERS -> "cadastro_produto/$storePath"
                DrawerSection.CLIENTS -> "cliente/$storePath"
                DrawerSection.PRODUCTS -> "produtos/$storePath"
                DrawerSection.OPTIONS -> "opcoes/${locCodi.trim()}/$userName/$empCodi/$cxaCodi/$venCodi/$usCD"
            }
            navController.navigate(route) { launchSingleTop = true }
        },
        onLogout = {
            SessionManager.clearToken()
            SessionManager.clearInstancia()
            syncViewModel.clearSyncTimestamp()
            navController.navigate("login") {
                popUpTo(navController.graph.startDestinationId) { inclusive = true }
            }
        },
        modifier = modifier,
    )
}

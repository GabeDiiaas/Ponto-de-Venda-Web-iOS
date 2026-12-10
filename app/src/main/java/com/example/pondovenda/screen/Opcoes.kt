package com.example.pondovenda.screen

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import com.example.pondovenda.viewmodel.SyncViewModel

@Composable
fun Opcoes(
    navController: NavHostController,
    locCodi: String,
    userName: String,
    empCodi: String,
    cxaCodi: String,
    venCodi: String,
    usCD: String,
    syncViewModel: SyncViewModel,
) {
    val prefs = LocalContext.current.getSharedPreferences("user_data", Context.MODE_PRIVATE)
    val scope = rememberCoroutineScope()
    OpcoesContent(
        locCodi, userName, empCodi, cxaCodi, venCodi, usCD,
        prefs.getString("loc_nome_fantasia", "").orEmpty(),
        prefs.getString("loc_nome", "").orEmpty(),
    ) { drawerState ->
        CommonDrawerContent(
            navController, navController.currentBackStackEntry?.destination?.route, scope, drawerState,
            locCodi, userName, empCodi, cxaCodi, venCodi, usCD, syncViewModel,
        )
    }
}

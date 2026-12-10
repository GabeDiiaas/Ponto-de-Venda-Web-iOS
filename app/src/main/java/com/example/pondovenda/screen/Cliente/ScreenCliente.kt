package com.example.pondovenda.screen.Cliente

import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import com.example.pondovenda.screen.CommonDrawerContent
import com.example.pondovenda.viewmodel.ClienteViewModel
import com.example.pondovenda.viewmodel.SyncViewModel

@Composable
fun ScreenCliente(
    locCodi: String,
    empCodi: String,
    cxaCodi: String,
    venCodi: String,
    usCD: String,
    navController: NavHostController,
    userName: String,
    syncViewModel: SyncViewModel,
    clienteViewModel: ClienteViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ScreenClienteContent(
        locCodi, context, clienteViewModel,
        onClienteClick = { cliente, identificador ->
            val id = Uri.encode(identificador)
            val name = Uri.encode(userName)
            val status = Uri.encode(cliente.cliSitc.orEmpty())
            navController.navigate("cliente_detalhes/$id/$locCodi/$empCodi/$cxaCodi/$venCodi/$usCD/$name/$status") {
                launchSingleTop = true
                restoreState = true
            }
        },
        onMessage = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() },
        drawer = { state ->
            CommonDrawerContent(
                navController, navController.currentBackStackEntry?.destination?.route, scope, state,
                locCodi, userName, empCodi, cxaCodi, venCodi, usCD, syncViewModel,
            )
        },
    )
}

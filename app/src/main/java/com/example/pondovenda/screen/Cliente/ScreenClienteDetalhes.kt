package com.example.pondovenda.screen.Cliente

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.pondovenda.screen.CommonDrawerContent
import com.example.pondovenda.viewmodel.SyncViewModel
import com.example.pondovenda.viewmodel.CadastroProdutoViewModel
import com.example.pondovenda.viewmodel.ClienteViewModel
import android.widget.Toast

@Composable
fun ScreenClienteDetalhes(
    cpf: String,
    locCodi: String,
    empCodi: String,
    cxaCodi: String,
    venCodi: String,
    usCD: String,
    userName: String,
    cliSitc: String,
    syncViewModel: SyncViewModel,
    navController: NavHostController,
    clienteViewModel: ClienteViewModel = viewModel(),
    cadastroProdutoViewModel: CadastroProdutoViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ScreenClienteDetalhesContent(
        cpf, locCodi, cliSitc, context, clienteViewModel,
        onBack = { navController.popBackStack() },
        onMessage = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() },
        onNewOrder = { cliente ->
            cadastroProdutoViewModel.limparParaNovoPedido()
            cadastroProdutoViewModel.updateClienteTemporario(
                cliente?.codCliente.orEmpty(), cliente?.nomeCliente ?: "Cliente", cliente?.cpf ?: cpf, userName,
            )
            cadastroProdutoViewModel.setOrigemNavegacao(
                "cliente_detalhes", cliente?.cpf ?: cpf, locCodi, empCodi, cxaCodi, venCodi, usCD, userName,
            )
            navController.navigate("telaAdicionarProduto/$locCodi/$empCodi/$cxaCodi/$venCodi/$usCD")
        },
        drawer = { state ->
            CommonDrawerContent(
                navController, navController.currentBackStackEntry?.destination?.route, scope, state,
                locCodi, userName, empCodi, cxaCodi, venCodi, usCD, syncViewModel,
            )
        },
    )
}

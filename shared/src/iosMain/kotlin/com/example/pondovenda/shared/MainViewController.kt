package com.example.pondovenda.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pondovenda.screen.Cliente.ScreenClienteContent
import com.example.pondovenda.screen.CadastroProductoContent
import com.example.pondovenda.screen.Cliente.ScreenClienteDetalhesContent
import com.example.pondovenda.screen.OpcoesContent
import com.example.pondovenda.screen.DrawerSection
import com.example.pondovenda.screen.PdvDrawerContent
import com.example.pondovenda.screen.Produto.ScreenImageZoomContent
import com.example.pondovenda.screen.Produto.ScreenProdutoContent
import com.example.pondovenda.screen.Produto.ScreenProdutoDetalhesContent
import com.example.pondovenda.screen.TelaAdicionarProduto
import com.example.pondovenda.screen.Pedido
import com.example.pondovenda.screen.Cliente.TelaSelecionarCliente
import com.example.pondovenda.screen.Produto.TelaSelecionarProduto
import com.example.pondovenda.screen.Produto.ScreenEditarProdutoSelecionado
import com.example.pondovenda.util.normalizarProCodi
import com.example.pondovenda.model.SessionManager
import com.example.pondovenda.shared.platform.ApplicationEnvironment
import com.example.pondovenda.viewmodel.CadastroProdutoViewModel
import com.example.pondovenda.viewmodel.ClienteViewModel
import com.example.pondovenda.viewmodel.ProdutoViewModel
import com.example.pondovenda.viewmodel.SyncViewModel
import kotlinx.coroutines.launch
import platform.Foundation.NSData

interface IosHost {
    fun loadCredential(): String?
    fun saveCredential(value: String): Boolean
    fun clearCredential()
    fun scan(result: ScanResult)
    fun updateBackHandler(handler: NativeBackHandler?)
    fun updateOrderBackHandler(handler: NativeBackHandler?)
    fun presentPdf(data: NSData, filename: String, print: Boolean, result: PdfDelivery)
}

interface ScanResult {
    fun finish(code: String?)
}

fun MainViewController(host: IosHost) = ComposeUIViewController {
    val context = remember { ApplicationEnvironment() }
    val clients: ClienteViewModel = viewModel { ClienteViewModel() }
    val products: ProdutoViewModel = viewModel { ProdutoViewModel() }
    val sync: SyncViewModel = viewModel { SyncViewModel(context) }
    val orders: CadastroProdutoViewModel = viewModel { CadastroProdutoViewModel(context) }
    val vault = remember(host) {
        object : CredentialVault {
            override fun read() = host.loadCredential()
            override fun save(value: String) = host.saveCredential(value)
            override fun clear() = host.clearCredential()
        }
    }
    PontoVendaApp(vault, context, clients, products, sync) { store, user, logout ->
        var route by remember { mutableStateOf<CatalogScreen>(CatalogScreen.PendingOrders) }
        var message by remember { mutableStateOf<String?>(null) }
        var drawerOpenedOnce by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val loc = store.codigo.trim()
        val emp = user.empCodi.orEmpty().trim().padStart(3, '0')
        val register = user.cxaCodi.orEmpty().trim().padStart(3, '0')
        val seller = user.venCodi.orEmpty().trim().padStart(3, '0')
        val userCode = user.usCd.orEmpty().trim().padStart(3, '0')
        val stateHolder = rememberSaveableStateHolder()
        val snackbar = remember { SnackbarHostState() }
        val orderPlatform = remember(context, host) {
            IosOrderPlatform(context, host) { text, long ->
                snackbar.currentSnackbarData?.dismiss()
                scope.launch {
                    snackbar.showSnackbar(text, duration = if (long) SnackbarDuration.Long else SnackbarDuration.Short)
                }
            }
        }
        val orderNavigation = remember(loc, emp, register, seller, userCode) {
            IosOrderNavigation(
                exit = { destination ->
                    if (destination?.startsWith("cadastro_produto/") == true) route = CatalogScreen.PendingOrders
                },
                onRemove = stateHolder::removeState,
            )
        }
        Box(Modifier.fillMaxSize()) {
        val orderEntry = orderNavigation.currentBackStackEntry
        if (orderEntry != null) {
            DisposableEffect(orderNavigation) {
                host.updateOrderBackHandler(object : NativeBackHandler {
                    override fun back() { orderNavigation.popBackStack() }
                })
                onDispose { host.updateOrderBackHandler(null) }
            }
            val path = orderEntry.route.substringBefore('?').split('/')
            fun arg(index: Int, fallback: String = "") = path.getOrElse(index) { fallback }.replace('|', '/')
            stateHolder.SaveableStateProvider(orderEntry.id) {
                when (path.first()) {
                    "telaAdicionarProduto" -> TelaAdicionarProduto(orderNavigation, orderPlatform, orders)
                    "selecionar_cliente" -> TelaSelecionarCliente(orderNavigation, orderPlatform, arg(1, loc), clients, orders)
                    "selecionar_produto" -> TelaSelecionarProduto(
                        navController = orderNavigation, platform = orderPlatform, locCodi = arg(1, loc),
                        tabelaPrecoIndex = arg(2, "1"), parPrecoQt = arg(3), tipoVenda = arg(4, "0"),
                        venCodi = arg(5, seller), locNomeFantasia = arg(6, store.nomeFantasia).replace('_', ' '),
                        userName = arg(7, user.nome.orEmpty()), telefoneCliente = arg(8),
                        codigoCliente = arg(9), nomeCliente = arg(10),
                        recuperarPendente = orderEntry.route.substringAfter('?', "").contains("recuperarPendente=true"),
                        produtoViewModel = products, cadastroProdutoViewModel = orders,
                    )
                    "editar_produto_selecionado" -> {
                        LaunchedEffect(orderEntry.id) {
                            orders.produtosSelecionados.value.firstOrNull {
                                normalizarProCodi(it.proCodi) == normalizarProCodi(arg(3))
                            }?.let { orders.iniciarEdicao(it.copy(proFracao = arg(5, "N"))) }
                        }
                        ScreenEditarProdutoSelecionado(
                            orderNavigation, orderPlatform, orders, products, arg(1, loc), arg(2),
                            arg(4, "0"), arg(5, "N"),
                        )
                    }
                    "pedido" -> Pedido(orderNavigation, orderPlatform, orders, arg(1))
                }
            }
        } else {
        val drawer: @Composable (DrawerState) -> Unit = { state ->
            PdvDrawerContent(
                currentRoute = when (route) {
                    CatalogScreen.PendingOrders -> DrawerSection.ORDERS
                    CatalogScreen.Products, is CatalogScreen.ProductDetails, is CatalogScreen.Zoom -> DrawerSection.PRODUCTS
                    CatalogScreen.Clients, is CatalogScreen.ClientDetails -> DrawerSection.CLIENTS
                    CatalogScreen.Options -> DrawerSection.OPTIONS
                },
                scope = scope,
                drawerState = state,
                userName = user.nome.orEmpty(),
                syncViewModel = sync,
                onNavigate = { section ->
                    route = when (section) {
                        DrawerSection.ORDERS -> CatalogScreen.PendingOrders
                        DrawerSection.CLIENTS -> CatalogScreen.Clients
                        DrawerSection.PRODUCTS -> CatalogScreen.Products
                        DrawerSection.OPTIONS -> CatalogScreen.Options
                    }
                },
                onLogout = logout,
            )
        }

        when (val current = route) {
            CatalogScreen.PendingOrders -> {
                val drawerState = rememberDrawerState(DrawerValue.Closed)
                LaunchedEffect(loc, emp, register, seller, userCode) {
                    orders.setParametros(
                        locCodi = loc, empCodi = emp, cxaCodi = register, venCodi = seller, usCD = userCode,
                        usNome = user.nome.orEmpty(), locNome = store.nome, locNomeFantasia = store.nomeFantasia,
                        locTabPrecTransf = store.locTabPrecTransf, locUF = store.uf.orEmpty(),
                        instancia = SessionManager.getInstancia().orEmpty(),
                    )
                }
                val activeLocation by orders.locCodi.collectAsState()
                if (activeLocation == loc) CadastroProductoContent(
                    drawerState, scope, context, orders, drawerOpenedOnce, store.nomeFantasia, user.nome.orEmpty(),
                    onDrawerOpened = { drawerOpenedOnce = true },
                    onMessage = { text, _ -> message = text },
                    onNewOrder = { orderNavigation.navigate("telaAdicionarProduto/$loc/$emp/$register/$seller/$userCode") },
                    onContinueOrder = { orderNavigation.navigate(it) },
                    drawer = { drawer(drawerState) },
                )
            }
            CatalogScreen.Products -> ScreenProdutoContent(
                loc, emp, register, seller, userCode, context, products,
                onProdutoClick = { produto ->
                    produto.proCodi?.let { route = CatalogScreen.ProductDetails(it) }
                },
                requestScan = { open -> open() },
                scanner = { result, close ->
                    LaunchedEffect(Unit) {
                        host.scan(object : ScanResult {
                            override fun finish(code: String?) {
                                if (code == null) close() else result(code)
                            }
                        })
                    }
                },
                drawer = drawer,
            )
            CatalogScreen.Clients -> ScreenClienteContent(
                loc, context, clients,
                onClienteClick = { cliente, id -> route = CatalogScreen.ClientDetails(id, cliente.cliSitc.orEmpty()) },
                onMessage = { message = it },
                drawer = drawer,
            )
            CatalogScreen.Options -> OpcoesContent(
                loc, user.nome.orEmpty(), emp, register, seller, userCode,
                store.nomeFantasia, store.nome, drawer,
            )
            is CatalogScreen.ProductDetails -> ScreenProdutoDetalhesContent(
                current.code, loc, seller, context, products,
                onBack = { route = CatalogScreen.Products },
                openImage = { route = CatalogScreen.Zoom(current.code, it) },
                drawer = drawer,
            )
            is CatalogScreen.ClientDetails -> ScreenClienteDetalhesContent(
                current.id, loc, current.status, context, clients,
                onBack = { route = CatalogScreen.Clients },
                onMessage = { message = it },
                onNewOrder = { cliente ->
                    orders.limparParaNovoPedido()
                    orders.updateClienteTemporario(cliente?.codCliente.orEmpty(), cliente?.nomeCliente ?: "Cliente",
                        cliente?.cpf ?: current.id, user.nome.orEmpty())
                    orders.setOrigemNavegacao("cliente_detalhes", cliente?.cpf ?: current.id,
                        loc, emp, register, seller, userCode, user.nome.orEmpty())
                    orderNavigation.navigate("telaAdicionarProduto/$loc/$emp/$register/$seller/$userCode")
                },
                drawer = drawer,
            )
            is CatalogScreen.Zoom -> ScreenImageZoomContent(current.code, current.bytes) {
                route = CatalogScreen.ProductDetails(current.code)
            }
        }
        }

        message?.let { text ->
            AlertDialog(
                onDismissRequest = { message = null },
                text = { Text(text) },
                confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } },
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }
}

private sealed interface CatalogScreen {
    data object PendingOrders : CatalogScreen
    data object Products : CatalogScreen
    data object Clients : CatalogScreen
    data object Options : CatalogScreen
    data class ProductDetails(val code: String) : CatalogScreen
    data class ClientDetails(val id: String, val status: String) : CatalogScreen
    class Zoom(val code: String, val bytes: ByteArray?) : CatalogScreen
}

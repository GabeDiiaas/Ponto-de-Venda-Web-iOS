package com.example.pondovenda.screen.Produto

import com.example.pondovenda.shared.order.OrderNavigation
import com.example.pondovenda.shared.order.OrderPlatform
import com.example.pondovenda.shared.platform.*
import com.example.pondovenda.shared.platform.CacheLog as Log
import com.example.pondovenda.shared.ui.decodeCatalogImage
import com.example.pondovenda.shared.ui.formatCatalogNumber
import com.example.pondovenda.shared.ui.formatDefaultNumber

















    import androidx.compose.animation.core.LinearEasing
    import androidx.compose.animation.core.RepeatMode
    import androidx.compose.animation.core.animateFloat
    import androidx.compose.animation.core.infiniteRepeatable
    import androidx.compose.animation.core.rememberInfiniteTransition
    import androidx.compose.animation.core.tween
    import androidx.compose.foundation.ExperimentalFoundationApi
    import androidx.compose.foundation.Image
    import androidx.compose.foundation.background
    import androidx.compose.foundation.border
    import androidx.compose.foundation.clickable
    import androidx.compose.foundation.layout.*
    import androidx.compose.foundation.lazy.LazyColumn
    import androidx.compose.foundation.lazy.items
    import androidx.compose.foundation.lazy.rememberLazyListState
    import androidx.compose.foundation.rememberScrollState
    import androidx.compose.foundation.text.KeyboardOptions
    import androidx.compose.foundation.verticalScroll
    import androidx.compose.foundation.shape.CircleShape
    import androidx.compose.foundation.shape.RoundedCornerShape
    import androidx.compose.material.icons.Icons
    import androidx.compose.material.icons.automirrored.filled.ArrowBack
    import androidx.compose.material.icons.filled.*
    import androidx.compose.material3.*
    import androidx.compose.runtime.*
    import androidx.compose.ui.Alignment
    import androidx.compose.ui.Modifier
    import androidx.compose.ui.draw.clip
    import androidx.compose.ui.draw.shadow
    import androidx.compose.ui.graphics.Brush
    import androidx.compose.ui.graphics.Color
    import androidx.compose.ui.graphics.ImageBitmap

    import androidx.compose.ui.layout.ContentScale

    import androidx.compose.ui.text.font.FontStyle
    import androidx.compose.ui.text.font.FontWeight
    import androidx.compose.ui.text.input.KeyboardType
    import androidx.compose.ui.text.style.TextAlign
    import androidx.compose.ui.text.style.TextOverflow
    import androidx.compose.ui.unit.dp
    import androidx.compose.ui.unit.sp

    import androidx.compose.ui.window.DialogProperties

    import androidx.lifecycle.Lifecycle
    import androidx.lifecycle.LifecycleEventObserver
    import androidx.lifecycle.compose.LocalLifecycleOwner
    import androidx.lifecycle.viewmodel.compose.viewModel


    import com.example.pondovenda.AppDatabase.Preco
    import com.example.pondovenda.CacheManager

    import com.example.pondovenda.model.ClienteSelecionado
    import com.example.pondovenda.model.PedidoEmergencia       // ← NOVO
    import com.example.pondovenda.model.PedidoObservacao
    import com.example.pondovenda.model.PedidoRelatorioData
    import com.example.pondovenda.model.PedidoRelatorioItem
    import com.example.pondovenda.model.PedidoRelatorioLayout
    import com.example.pondovenda.model.PedidoRelatorioPagamento
    import com.example.pondovenda.model.OrigemNavegacao
    import com.example.pondovenda.model.Produto
    import com.example.pondovenda.model.ProdutoEmergencia      // ← NOVO
    import com.example.pondovenda.model.ProdutoSelecionado
    import com.example.pondovenda.model.ResultadoValidacaoCredito
    import com.example.pondovenda.screen.MensagemTransferenciaDialog
    import com.example.pondovenda.screen.isMensagemDialogoTransferencia
    import com.example.pondovenda.viewmodel.CadastroProdutoViewModel
    import com.example.pondovenda.viewmodel.ProdutoViewModel






    import kotlinx.coroutines.CoroutineScope
    import kotlinx.coroutines.Dispatchers
    import kotlinx.coroutines.delay
    import kotlinx.coroutines.flow.debounce
    import kotlinx.coroutines.flow.distinctUntilChanged
    import kotlinx.coroutines.flow.filter
    import kotlinx.coroutines.flow.filterNotNull
    import kotlinx.coroutines.flow.first
    import kotlinx.coroutines.launch
    import kotlinx.coroutines.suspendCancellableCoroutine
    import kotlinx.coroutines.withContext





    import kotlin.coroutines.resume
    import kotlinx.serialization.encodeToString  // ← MANTER
    import kotlinx.serialization.json.Json        // ← MANTER



    // ═══════════════════════════════════════════════════════════
    // TELA PRINCIPAL
    // ═══════════════════════════════════════════════════════════

    /**
     * Linha editável de parcela no diálogo de pagamento (forma TCB_PRDF='N').
     * `dias` = vencimento em dias a partir de hoje; `valor` em texto (parseado na hora).
     */
    private data class LinhaParcelaEditavel(val dias: String, val valor: String)

    /**
     * TCB_PRDF='N': cria somente as linhas e sugere os vencimentos. Os valores
     * ficam vazios para serem definidos manualmente pelo usuário.
     */
    private fun gerarParcelasParaPreenchimento(quantidade: Int): List<LinhaParcelaEditavel> {
        val n = quantidade.coerceAtLeast(1)
        return (0 until n).map { idx ->
            LinhaParcelaEditavel(
                dias = (if (n == 1) 0 else 30 * (idx + 1)).toString(),
                valor = ""
            )
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun TelaSelecionarProduto(
        navController: OrderNavigation,
    platform: OrderPlatform,
        locCodi: String,
        tabelaPrecoIndex: String,
        parPrecoQt: String,
        venCodi: String,
        tipoVenda: String,
        locNomeFantasia: String = "", // ← NOVO
        userName: String = "",        // ← NOVO
        telefoneCliente: String = "",
        codigoCliente: String = "",
        nomeCliente: String = "",
        recuperarPendente: Boolean = false,
        produtoViewModel: ProdutoViewModel = viewModel(key = "tela_selecionar_pedido_$locCodi"),
        cadastroProdutoViewModel: CadastroProdutoViewModel = viewModel()
    ) {
        val context = platform.context
        val coroutineScope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }

        val produtoUiState by produtoViewModel.uiState.collectAsState()
        val searchText by produtoViewModel.searchQuery.collectAsState()
        val selectedProducts by cadastroProdutoViewModel.produtosSelecionados.collectAsState()
        val mensagemErro by cadastroProdutoViewModel.mensagemErro.collectAsState()
        val naturezaOperacaoSelecionada by cadastroProdutoViewModel.naturezaOperacaoSelecionada.collectAsState()
        val localizacaoDestinoSelecionada by cadastroProdutoViewModel.localizacaoDestinoSelecionada.collectAsState()
        val isRestaurando by cadastroProdutoViewModel.isRestaurandoPendente.collectAsState()

        var showScanner by remember { mutableStateOf(false) }
        var showBottomSheet by remember { mutableStateOf(false) }
        val tabelaPrecoInt = tabelaPrecoIndex.toIntOrNull() ?: 1
        var isSearchingPrice by remember { mutableStateOf(false) }
        var showFilterDialog by remember { mutableStateOf(false) }
        var selectedFilter by remember { mutableStateOf(produtoUiState.filterType ?: "Descrição") }

        val filterOptions = listOf("Descrição", "Código", "Referência")
        
        val aplicarControleEstoque = remember(tipoVenda) { tipoVenda == "1" || tipoVenda == "2" }
        val aplicarPrecoTransferencia = naturezaOperacaoSelecionada?.nopEstq == 4
        var precosBuscadosNaTelaAtual by remember { mutableStateOf(setOf<String>()) }
        val precos by cadastroProdutoViewModel.precos.collectAsState()
        val isLoadingPrecos by cadastroProdutoViewModel.isLoadingPrecos.collectAsState()

        val lifecycleOwner = LocalLifecycleOwner.current
        val listState = rememberLazyListState()
        var lastValidResults by remember { mutableStateOf<List<Produto>>(emptyList()) }
        var isRefreshing by remember { mutableStateOf(false) }
        var showCancelDialog by remember { mutableStateOf(false) }

        val clienteTemporario by cadastroProdutoViewModel.clienteTemporario.collectAsState()
        val nomeClienteDiversosEditado by cadastroProdutoViewModel.nomeClienteDiversosEditado.collectAsState()
        var nomeClienteDiversos = nomeClienteDiversosEditado ?: clienteTemporario?.nome ?: ""
        var showFinalizarDialog by remember { mutableStateOf(false) }
        var showBloqueioCreditoDialog by remember { mutableStateOf(false) }
        var bloqueioCredito by remember { mutableStateOf<ResultadoValidacaoCredito.Bloqueado?>(null) }
        /*
         * Autorizacao de limite por supervisor fica guardada para uso futuro.
         *
         * var showAutorizacaoCreditoDialog by remember { mutableStateOf(false) }
         * var supervisorEmail by remember { mutableStateOf("") }
         * var supervisorSenha by remember { mutableStateOf("") }
         * var autorizacaoCreditoErro by remember { mutableStateOf<String?>(null) }
         * var autorizandoCredito by remember { mutableStateOf(false) }
         */
        var showCarrinhoVazioDialog by remember { mutableStateOf(false) }
        var mensagemDialogoTransferencia by remember { mutableStateOf<String?>(null) }
        var pedidoRelatorioPendente by remember { mutableStateOf<PedidoRelatorioData?>(null) }
        var origemAposFinalizacao by remember { mutableStateOf<OrigemNavegacao?>(null) }
        var atualizandoOpcaoImpressao by remember { mutableStateOf(false) }
        val preferenciasImpressao = remember {
            context.preferences("preferencias_impressao")
        }
        var layoutRelatorioSelecionado by remember {
            mutableStateOf(
                PedidoRelatorioLayout.porColunas(
                    preferenciasImpressao.getInt("layout_pedido_colunas", 42)
                )
            )
        }

        val codigoPedidoAtual by cadastroProdutoViewModel.codigoPedidoAtual.collectAsState()

        
        val observacaoPadrao by cadastroProdutoViewModel.observacaoPadrao.collectAsState()

        fun navegarAposFinalizacao() {
            val origem = origemAposFinalizacao
            pedidoRelatorioPendente = null
            origemAposFinalizacao = null
            when (origem?.origem) {
                "cliente_detalhes" -> {
                    val cpfCompleto = origem.cpf ?: ""
                    val route =
                        "cliente_detalhes/$cpfCompleto/${origem.locCodi}/${origem.empCodi}/" +
                            "${origem.cxaCodi}/${origem.venCodi}/${origem.usCD}/${origem.userName}"
                    cadastroProdutoViewModel.clearOrigemNavegacao()
                    cadastroProdutoViewModel.limparParaNovoPedido()
                    navController.navigate(route) {
                        popUpTo(route) { inclusive = false }
                        launchSingleTop = true
                    }
                }

                else -> {
                    val loc = cadastroProdutoViewModel.locCodi.value
                    val emp = cadastroProdutoViewModel.empCodi.value
                    val cxa = cadastroProdutoViewModel.cxaCodi.value
                    val ven = cadastroProdutoViewModel.venCodi.value
                    val us = cadastroProdutoViewModel.usCD.value
                    cadastroProdutoViewModel.clearOrigemNavegacao()
                    cadastroProdutoViewModel.limparParaNovoPedido()
                    navController.navigate("cadastro_produto/$loc/$emp/$cxa/$ven/$us") {
                        popUpTo("cadastro_produto/$loc/$emp/$cxa/$ven/$us") {
                            inclusive = false
                        }
                        launchSingleTop = true
                    }
                }
            }
        }

        // Regra 21.1 — formas de pagamento na finalização
        val formaPagamentoObrigatoria by cadastroProdutoViewModel.formaPagamentoObrigatoria.collectAsState()
        val formasPagamentoDisponiveis by cadastroProdutoViewModel.formasPagamentoDisponiveis.collectAsState()
        val pagamentosSelecionados by cadastroProdutoViewModel.pagamentosSelecionados.collectAsState()
        val isLoadingFormasPagamento by cadastroProdutoViewModel.isLoadingFormasPagamento.collectAsState()
        var showFormaPagamentoDialog by remember { mutableStateOf(false) }



        fun handleRefresh() {
            isRefreshing = true
            coroutineScope.launch {
                produtoViewModel.clearEstoqueTimestamps()
                produtoViewModel.refresh()

                // Aguarda o loading terminar
                snapshotFlow { produtoUiState.isLoading }
                    .filter { !it }
                    .first()

                isRefreshing = false
            }
        }



        LaunchedEffect(mensagemErro) {
            mensagemErro?.let { erro ->
                if (erro.isMensagemDialogoTransferencia()) {
                    mensagemDialogoTransferencia = erro
                } else {
                    snackbarHostState.showSnackbar(message = erro, duration = SnackbarDuration.Long)
                }
                cadastroProdutoViewModel.limparMensagens()
            }
        }


        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) {
                    if (cadastroProdutoViewModel.produtosSelecionados.value.isNotEmpty()) {
                        cadastroProdutoViewModel.salvarEstadoComoPendente(context)
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        // SUBSTITUA o BackHandler existente
        platform.interceptBack(enabled = selectedProducts.isNotEmpty() || codigoPedidoAtual != null) {
            showCancelDialog = true
        }

        // Cole logo após o BackHandler

        if (showCancelDialog) {
            AlertDialog(
                onDismissRequest = { showCancelDialog = false },
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false
                ),
                containerColor = Color.White,
                tonalElevation = 0.dp,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Aviso",
                            tint = Color(0xFFE53935),
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            "Cancelar pedido?",
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (selectedProducts.isNotEmpty()) {
                            Text(
                                "Você possui ${selectedProducts.size} produto(s) no carrinho.",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                "Ao cancelar, os produtos selecionados serão perdidos.",
                                fontSize = 14.sp,
                                color = Color.Gray
                            )
                        } else {
                            Text(
                                "Existe um pedido em andamento (${codigoPedidoAtual?.toString()?.padStart(9, '0') ?: ""}).",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                "Deseja cancelar o pedido antes de sair?",
                                fontSize = 14.sp,
                                color = Color.Gray
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showCancelDialog = false
                            coroutineScope.launch {
                                try {
                                    val resultado = cadastroProdutoViewModel.cancelarPedido()
                                    withContext(Dispatchers.Main) {
                                        if (resultado.isSuccess) {
                                            cadastroProdutoViewModel.limparAposCancelamento()
                                            platform.message("Pedido cancelado", long = false)
                                            navController.popBackStack()
                                        } else {
                                            platform.message("Erro ao cancelar: ${resultado.exceptionOrNull()?.message}", long = true)
                                        }
                                    }
                                } catch (e: Exception) {
                                    withContext(Dispatchers.Main) {
                                        platform.message("Erro inesperado: ${e.message}", long = true)
                                    }
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935))
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sim, cancelar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCancelDialog = false }) {
                        Text("Não, continuar", color = Color(0xFF027DB8))
                    }
                }
            )
        }

        if (showCarrinhoVazioDialog) {
            AlertDialog(
                onDismissRequest = { showCarrinhoVazioDialog = false },
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false
                ),
                containerColor = Color.White,
                tonalElevation = 0.dp,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShoppingCart,
                            contentDescription = "Carrinho vazio",
                            tint = Color(0xFFE53935),
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            "Carrinho vazio",
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                text = {
                    Text(
                        "Todos os produtos foram removidos. Deseja cancelar o pedido?",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showCarrinhoVazioDialog = false
                            coroutineScope.launch {
                                try {
                                    val resultado = cadastroProdutoViewModel.cancelarPedido()
                                    withContext(Dispatchers.Main) {
                                        if (resultado.isSuccess) {
                                            cadastroProdutoViewModel.limparAposCancelamento()
                                            platform.message("Pedido cancelado", long = false)
                                            navController.popBackStack()
                                        } else {
                                            platform.message("Erro ao cancelar: ${resultado.exceptionOrNull()?.message}", long = true)
                                        }
                                    }
                                } catch (e: Exception) {
                                    withContext(Dispatchers.Main) {
                                        platform.message("Erro inesperado: ${e.message}", long = true)
                                    }
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935))
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sim, cancelar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCarrinhoVazioDialog = false }) {
                        Text("Não, continuar", color = Color(0xFF027DB8))
                    }
                }
            )
        }


        fun normalizarProCodi(codi: String?): String {
            return codi?.trim()?.filter { it.isDigit() }?.padStart(10, '0')?.take(10) ?: ""
        }

        LaunchedEffect(clienteTemporario, nomeClienteDiversosEditado) {
            clienteTemporario?.let { cliente ->
                if ((cliente.codigo == "000000" || cliente.codigo == "0000000000") &&
                    nomeClienteDiversosEditado?.isNotBlank() == true &&
                    nomeClienteDiversosEditado!!.trim().uppercase() != "CLIENTES DIVERSOS"
                ) {
                    val nomeFinal = nomeClienteDiversosEditado!!.trim()
                    if (cliente.nome != nomeFinal || cliente.cliNome != nomeFinal) {
                        cadastroProdutoViewModel.setClienteTemporario(
                            cliente.copy(nome = nomeFinal, cliNome = nomeFinal)
                        )
                    }
                }
            }
        }

        LaunchedEffect(listState) {
            snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.key as? String } }
                .distinctUntilChanged()
                .debounce(300)
                .collect { visibleKeys ->
                    val produtosVisiveis = visibleKeys.filterNotNull().mapNotNull { proCodi ->
                        produtoUiState.filteredProducts.firstOrNull { it.proCodi == proCodi }
                    }
                    if (produtosVisiveis.isNotEmpty()) {
                        val codigosVisiveis = produtosVisiveis.mapNotNull { it.proCodi }
                        produtoViewModel.atualizarEstoqueProdutosVisiveis(codigosVisiveis)

                        // ✅ Busca preços dos produtos visíveis que ainda não têm preço carregado
                        val produtosVisivelSemPreco = produtosVisiveis.filter { produto ->
                            val proCodi = produto.proCodi ?: return@filter false
                            val proCodiNorm = proCodi.trim().filter { it.isDigit() }.padStart(10, '0').take(10)
                            val locCodiNorm = locCodi.trim()
                            val precosProduto = precos.filter { p ->
                                p.matCodi.trim().filter { it.isDigit() }.padStart(10, '0').take(10) == proCodiNorm &&
                                    p.locCodi.trim() == locCodiNorm
                            }
                            if (parPrecoQt == "S") {
                                (1..4).any { tabela -> precosProduto.none { it.tabela == tabela } }
                            } else {
                                precosProduto.isEmpty()
                            }
                        }

                        if (produtosVisivelSemPreco.isNotEmpty()) {
                            cadastroProdutoViewModel.carregarPrecosPorTipoParalelo(
                                tipoIndex = tabelaPrecoInt,
                                produtos = produtosVisivelSemPreco,
                                locCodi = locCodi,
                                precoPorQuantidade = parPrecoQt == "S"
                            )
                        }
                    }
                }
        }

        val requestCamera = platform.cameraRequest { showScanner = true }

        DisposableEffect(navController) {
            val dispose = navController.observeDestination { route ->
                if (route.startsWith("telaAdicionarProduto")) produtoViewModel.clearSearchQuery(clearDataToo = false)
            }
            onDispose(dispose)
        }



        LaunchedEffect(produtoUiState.filterType) {
            selectedFilter = produtoUiState.filterType ?: "Descrição"
        }

        DisposableEffect(Unit) {
            onDispose { cadastroProdutoViewModel.cancelBackgroundLoading() }
        }

        LaunchedEffect(produtoUiState.filteredProducts, searchText) {
            if (searchText.isNotBlank()) {
                lastValidResults = produtoUiState.filteredProducts
            }
        }

        fun carregarPrecosSeNecessario() {
            if (produtoUiState.isLoading || produtoUiState.filteredProducts.isEmpty()) return

            val produtosParaBuscar = produtoUiState.filteredProducts.take(10).filter { produto ->
                val proCodiNorm = produto.proCodi.trim().filter { it.isDigit() }.padStart(10, '0').take(10)
                val locCodiNorm = locCodi.trim()
                val precosProduto = precos.filter { p ->
                    p.matCodi.trim().filter { it.isDigit() }.padStart(10, '0').take(10) == proCodiNorm &&
                        p.locCodi.trim() == locCodiNorm
                }
                if (parPrecoQt == "S") {
                    (1..4).any { tabela -> precosProduto.none { it.tabela == tabela } }
                } else {
                    precosProduto.isEmpty()
                }
            }

            if (produtosParaBuscar.isNotEmpty()) {
                produtoViewModel.atualizarEstoqueProdutosVisiveis(produtosParaBuscar.mapNotNull { it.proCodi })
                cadastroProdutoViewModel.carregarPrecosPorTipoParalelo(
                    tipoIndex = tabelaPrecoInt,
                    produtos = produtosParaBuscar,
                    locCodi = locCodi,
                    precoPorQuantidade = parPrecoQt == "S"
                )
            }
        }

        LaunchedEffect(produtoUiState.filteredProducts, locCodi, tabelaPrecoInt) {
            carregarPrecosSeNecessario()
        }

        LaunchedEffect(clienteTemporario) {
            if (clienteTemporario?.codigo == "000000") {
                val nomeEditado = cadastroProdutoViewModel.nomeClienteDiversosEditado.value
                nomeClienteDiversos = nomeEditado ?: clienteTemporario!!.nome ?: ""
            }
        }

        LaunchedEffect(nomeClienteDiversos) {
            if (nomeClienteDiversos.isNotBlank() && clienteTemporario?.codigo == "000000") {
                cadastroProdutoViewModel.setNomeClienteDiversosEditado(nomeClienteDiversos)
            }
        }

        LaunchedEffect(Unit) {
            cadastroProdutoViewModel.buscarObservacaoPadrao()
            cadastroProdutoViewModel.buscarParametroFormaPagamento()
        }

        LaunchedEffect(observacaoPadrao, tipoVenda) {
            val obsAtual = cadastroProdutoViewModel.observacoesPedido.value

            if (tipoVenda == "2") {
                if (obsAtual.isBlank() && !observacaoPadrao.isNullOrBlank()) {
                    cadastroProdutoViewModel.setObservacoesPedido(observacaoPadrao!!)
                }
            } else {
                if (obsAtual == observacaoPadrao) {
                    cadastroProdutoViewModel.setObservacoesPedido("")
                }
            }
        }

        fun getPriceForProduct(
            produto: Produto,
            locCodi: String,
            precos: List<Preco>,
            quantidade: Double,
            parPrecoQt: String
        ): Double {
            val proCodi = produto.proCodi
            if (proCodi.isNullOrBlank()) return 0.0
            val precoPadrao = cadastroProdutoViewModel.getPriceForProduct(
                proCodi = proCodi,
                locCodi = locCodi,
                precos = precos,
                quantidade = quantidade,
                parPrecoQt = parPrecoQt
            )
            return cadastroProdutoViewModel.calcularPrecoProdutoParaCarrinho(produto, precoPadrao)
        }

        val totalSelecionados = selectedProducts.size
        val totalValor = selectedProducts.sumOf { produto ->
            val preco = produto.precoBaseSelecionado
                ?: produto.prodPreco?.replace(",", ".")?.toDoubleOrNull()
                ?: 0.0
            cadastroProdutoViewModel.calcularDesconto(
                preco, produto.quantidade, produto.descontoValor, produto.descontoTipo
            ).valorLiquido
        }

        val handleConfirmAndBack: (Boolean) -> Unit = { isConfirmation ->
            if (isConfirmation && selectedProducts.isEmpty()) {
                platform.message("Selecione ao menos um produto para continuar.", long = false)
            } else {
                navController.previousBackStackEntry?.savedStateHandle?.set(
                    "produtosSelecionados",
                    selectedProducts
                )
                navController.previousBackStackEntry?.savedStateHandle?.set("tipoVenda", tipoVenda)
                navController.popBackStack()
            }
        }

        val produtosParaExibir = if (searchText.isBlank() && lastValidResults.isNotEmpty()) {
            lastValidResults
        } else {
            produtoUiState.filteredProducts
        }

        suspend fun verificarEstoqueProduto(produto: ProdutoSelecionado): String? {
            return suspendCancellableCoroutine { continuation ->
                cadastroProdutoViewModel.verificarEstoqueDisponivel(
                    proCodi = produto.proCodi,
                    tipoVenda = tipoVenda,
                    quantidade = produto.quantidade
                ) { pode, mensagem ->
                    if (!pode && mensagem != null) continuation.resume(mensagem)
                    else continuation.resume(null)
                }
            }
        }

        suspend fun enviarPedidoComDetalhes() {
            try {
                val codigoPedidoAtual = cadastroProdutoViewModel.codigoPedidoAtual.value
                val selectedProductsAtual = cadastroProdutoViewModel.produtosSelecionados.value
                val clienteAtual = cadastroProdutoViewModel.clienteTemporario.value
                val origemNavegacao = cadastroProdutoViewModel.origemNavegacao.value

                // ── Validações ────────────────────────────────────────────────
                val parametroValidFromAPI =
                    context.preferences("user_data")
                        .getString("parametro_valid", "") ?: ""

                if (selectedProductsAtual.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        platform.message("❌ Adicione pelo menos um produto", long = false)
                    }
                    return
                }

                if (codigoPedidoAtual == null) {
                    withContext(Dispatchers.Main) {
                        platform.message("❌ Erro: Nenhum pedido em andamento", long = false)
                    }
                    return
                }

                if (clienteAtual == null) {
                    withContext(Dispatchers.Main) {
                        platform.message("❌ Cliente não selecionado", long = false)
                    }
                    return
                }

                // ── Nome final do cliente ─────────────────────────────────────
                // Evita sobrescrever uma seleção já restaurada pelo ViewModel ao abrir
                // um pedido pendente. Só define o tipo de venda a partir do parâmetro
                // da rota quando o ViewModel ainda não tiver valor definido.
                val tipoVendaVmAtual = cadastroProdutoViewModel.tipoVendaSelecionado.value
                if (tipoVendaVmAtual == null || tipoVendaVmAtual.toString().isBlank()) {
                    cadastroProdutoViewModel.setTipoVendaSelecionado(tipoVenda)
                }
                when (val validacaoCredito =
                    cadastroProdutoViewModel.validarLimiteCreditoParaFechamento()) {
                    is ResultadoValidacaoCredito.Bloqueado -> {
                        withContext(Dispatchers.Main) {
                            bloqueioCredito = validacaoCredito
                            showBloqueioCreditoDialog = true
                        }
                        return
                    }

                    ResultadoValidacaoCredito.Liberado -> Unit
                }

                val codigoClienteFinal = clienteAtual.codigoCliente
                    ?.trim()
                    .orEmpty()
                    .ifBlank { clienteAtual.cod?.trim().orEmpty() }
                    .ifBlank { codigoCliente.trim() }
                val clienteDiversos = codigoClienteFinal
                    .filter(Char::isDigit)
                    .takeIf(String::isNotEmpty)
                    ?.all { it == '0' } == true
                val clienteDetalhado = cadastroProdutoViewModel
                    .carregarClienteCompletoParaRelatorio(codigoClienteFinal)
                val nomeEditadoViewModel = cadastroProdutoViewModel.nomeClienteDiversosEditado.value
                val nomeClienteFinal =
                    if (clienteDiversos && parametroValidFromAPI.contains("000000")) {
                        val nomeEditado = (nomeEditadoViewModel ?: clienteAtual.nome ?: "").trim()
                        if (nomeEditado.isNotBlank() && nomeEditado.uppercase() != "CLIENTES DIVERSOS") {
                            nomeEditado
                        } else {
                            "CLIENTES DIVERSOS"
                        }
                    } else {
                        clienteDetalhado?.nomeCliente
                            ?.trim()
                            .orEmpty()
                            .ifBlank { clienteAtual.nome ?: "CLIENTE SEM NOME" }
                    }

                // ── Atualiza cliente temporário com nome resolvido ────────────
                cadastroProdutoViewModel.setClienteTemporario(
                    clienteAtual.copy(nome = nomeClienteFinal, cliNome = nomeClienteFinal)
                )

                // O ViewModel limpa o pedido após finalizar. O relatório precisa ser
                // fotografado antes da chamada para conservar itens, parcelas e cliente.
                val itensRelatorio = selectedProductsAtual.map { item ->
                    val valorUnitario = item.precoBaseSelecionado?.takeIf { it > 0.0 }
                        ?: item.prodPreco?.replace(",", ".")?.toDoubleOrNull()
                        ?: item.valorFinal.takeIf { item.quantidade > 0.0 }?.div(item.quantidade)
                        ?: 0.0
                    val desconto = cadastroProdutoViewModel.calcularDesconto(
                        precoUnitario = valorUnitario,
                        quantidade = item.quantidade,
                        descontoOriginal = item.descontoValor,
                        descontoTipo = item.descontoTipo
                    )
                    PedidoRelatorioItem(
                        codigo = item.proCodi,
                        eanOuReferencia = item.prodEAN?.takeIf { it.isNotBlank() }
                            ?: item.refeProduto?.takeIf { it.isNotBlank() },
                        descricao = item.proDesc.orEmpty(),
                        quantidade = item.quantidade,
                        unidade = item.embalagem.ifBlank {
                            item.tamCodiEstoque?.takeIf { it.isNotBlank() } ?: "UN"
                        },
                        valorUnitario = valorUnitario,
                        descontoPercentual = desconto.descontoPercentual,
                        descontoValor = desconto.descontoValorReais,
                        valorTotal = desconto.valorLiquido,
                        tamanho = item.tamDesr.orEmpty(),
                        cor = item.corDesr.orEmpty(),
                        codigoImpressao = item.prodEAN?.takeIf { it.isNotBlank() } ?: item.proCodi,
                        tipoCodigoImpressao = if (item.prodEAN.isNullOrBlank()) "CÓDIGO" else "EAN"
                    )
                }
                val pagamentosRelatorio = cadastroProdutoViewModel.pagamentosSelecionados.value
                    .flatMap { pagamento ->
                        pagamento.parcelas.map { parcela ->
                            val vencimento = orderDateBr(parcela.prazo)
                            PedidoRelatorioPagamento(
                                codigo = pagamento.tcbCodi,
                                descricao = pagamento.tcbDesc,
                                vencimento = vencimento,
                                valor = parcela.valor
                            )
                        }
                    }
                val valorBrutoRelatorio = itensRelatorio.sumOf {
                    it.valorUnitario * it.quantidade
                }
                val valorDescontoRelatorio = itensRelatorio.sumOf { it.descontoValor }
                val dadosRelatorio = PedidoRelatorioData(
                    codigoPedido = codigoPedidoAtual,
                    dataPedido = orderDateBr(),
                    horaPedido = orderTime(),
                    clienteCodigo = codigoClienteFinal,
                    clienteNome = nomeClienteFinal,
                    clienteNomeAlternativo = clienteDetalhado?.nomeFantasia
                        .orEmpty()
                        .ifBlank { clienteAtual.nomeFantasia.orEmpty() },
                    // CLI_FONT é o telefone principal; CLI_FONC pertence ao contato.
                    clienteTelefone = clienteDetalhado?.telefonePrincipal
                        .orEmpty()
                        .ifBlank { clienteAtual.telefone.orEmpty().ifBlank { telefoneCliente } },
                    clienteTelefoneContato = clienteDetalhado?.telefoneContato.orEmpty(),
                    vendedorCodigo = venCodi,
                    vendedorNome = userName.ifBlank { "Vendedor $venCodi" },
                    observacao = cadastroProdutoViewModel.observacoesPedido.value,
                    itens = itensRelatorio,
                    pagamentos = pagamentosRelatorio,
                    quantidadeTotal = itensRelatorio.sumOf { it.quantidade },
                    pesoTotal = selectedProductsAtual.sumOf { (it.matPeso ?: 0.0) * it.quantidade },
                    valorBruto = valorBrutoRelatorio,
                    valorDesconto = valorDescontoRelatorio,
                    valorTotal = valorBrutoRelatorio - valorDescontoRelatorio,
                    empresaNome = locNomeFantasia,
                    localizacaoCodigo = locCodi,
                    operadorNome = userName,
                    clienteEndereco = clienteDetalhado?.endereco
                        .orEmpty()
                        .ifBlank { clienteAtual.endereco.orEmpty() },
                    clienteNumero = clienteDetalhado?.clienteNume
                        .orEmpty()
                        .ifBlank { clienteAtual.numero.orEmpty() },
                    clienteComplemento = clienteDetalhado?.codComp.orEmpty(),
                    clienteBairro = clienteDetalhado?.clienteBair
                        .orEmpty()
                        .ifBlank { clienteAtual.bairro.orEmpty() },
                    clienteCep = clienteDetalhado?.codCep
                        .orEmpty()
                        .ifBlank { clienteAtual.cep.orEmpty() },
                    clienteMunicipio = clienteDetalhado?.municipio
                        .orEmpty()
                        .ifBlank { clienteAtual.municipio.orEmpty() },
                    clienteUf = clienteDetalhado?.unidadeCodNac
                        .orEmpty()
                        .ifBlank { clienteDetalhado?.uf.orEmpty().ifBlank { clienteAtual.uf.orEmpty() } },
                    clienteDocumento = clienteDetalhado?.cpf
                        .orEmpty()
                        .ifBlank { clienteAtual.cpfOuCnpj },
                    clienteContato = clienteDetalhado?.contato
                        .orEmpty()
                        .ifBlank { clienteAtual.contato.orEmpty() },
                    clienteInscricaoEstadual = clienteDetalhado?.inscricaoEstadual
                        .orEmpty()
                        .ifBlank { clienteAtual.inscricaoEstadual.orEmpty() },
                    cobrancaCodigo = clienteDetalhado?.tcbCodi
                        .orEmpty()
                        .ifBlank { clienteAtual.tcbCodi.orEmpty() },
                    cobrancaDescricao = clienteDetalhado?.tcbDesc
                        .orEmpty()
                        .ifBlank { clienteAtual.tcbDesc.orEmpty() }
                )

                // ── Envia ao servidor (atualiza cabeçalho como FINALIZADO = 1) ─
                val resultado = cadastroProdutoViewModel.finalizarCabecalhoDoPedido()

                withContext(Dispatchers.Main) {
                    if (resultado.isSuccess) {

                        // ── 1. Salvar pedido localmente no histórico ──────────
                        coroutineScope.launch(ioDispatcher) {
                            val saveResult = CacheManager.salvarPedidoFinalizado(
                                codigoPedido = codigoPedidoAtual.toLong(),
                                clienteCodigo = codigoClienteFinal,
                                clienteNome = nomeClienteFinal,
                                clienteCpfCnpj = clienteAtual.cpfOuCnpj,
                                tipoVenda = tipoVenda,
                                tabelaPreco = cadastroProdutoViewModel.tabelaPrecoSelecionada.value,
                                locCodi = cadastroProdutoViewModel.locCodi.value,
                                empCodi = cadastroProdutoViewModel.empCodi.value,
                                cxaCodi = cadastroProdutoViewModel.cxaCodi.value,
                                venCodi = cadastroProdutoViewModel.venCodi.value,
                                usCD = cadastroProdutoViewModel.usCD.value,
                                produtos = selectedProductsAtual,
                                observacao = if (tipoVenda == "2") {
                                    cadastroProdutoViewModel.observacoesPedido.value.ifBlank { null }
                                } else {
                                    null
                                },
                                codigoNaturezaOperacao = naturezaOperacaoSelecionada?.codigo,
                                nopDesc = naturezaOperacaoSelecionada?.descricao,
                                nopEstq = naturezaOperacaoSelecionada?.nopEstq,
                                cfoCodi = naturezaOperacaoSelecionada?.cfoCodi,
                                codigoLocalizacaoDestino = localizacaoDestinoSelecionada?.codigo
                            )
                            if (saveResult.isFailure) {
                                // Não bloqueia o fluxo — pedido já foi confirmado no servidor
                                Log.w(
                                    "CACHE_PEDIDO",
                                    "⚠️ Pedido enviado mas não salvo localmente: " +
                                            "${saveResult.exceptionOrNull()?.message}"
                                )
                            }
                        }

                        // ── 2. Toast de confirmação ───────────────────────────
                        platform.message("✅ Pedido #${codigoPedidoAtual.toString().padStart(9, '0')} " +
                                    "finalizado com cliente: $nomeClienteFinal", long = true)

                        // A limpeza do pedido no ViewModel já ocorreu. Mantemos apenas o
                        // snapshot necessário até o usuário responder sobre a impressão.
                        origemAposFinalizacao = origemNavegacao
                        pedidoRelatorioPendente = dadosRelatorio

                    } else {
                        val errorMsg = resultado.exceptionOrNull()?.message
                            ?: "Erro desconhecido ao finalizar pedido"
                        if (errorMsg.isMensagemDialogoTransferencia()) {
                            mensagemDialogoTransferencia = errorMsg
                            cadastroProdutoViewModel.limparMensagens()
                        } else {
                            platform.message("❌ $errorMsg", long = true)
                        }
                        Log.e("FINALIZAR_PEDIDO", "Erro ao atualizar cabeçalho: $errorMsg")
                    }
                }
            } catch (e: Exception) {
                Log.e("FINALIZAR_PEDIDO", "Erro inesperado ao finalizar pedido", e)
                withContext(Dispatchers.Main) {
                    platform.message("❌ Erro inesperado: ${e.message}", long = true)
                }
            }
        }

        pedidoRelatorioPendente?.let { pedidoRelatorio ->
            AlertDialog(
                onDismissRequest = {},
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false
                ),
                icon = {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = null,
                        tint = Color(0xFF027DB8)
                    )
                },
                title = {
                    Text(
                        text = "Pedido finalizado",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Deseja imprimir o relatório do pedido?")
                        Text(
                            text = "Pedido #${pedidoRelatorio.codigoPedido.toString().padStart(9, '0')}",
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF027DB8)
                        )
                        Text(
                            text = "Layout do pedido",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        PedidoRelatorioLayout.entries.forEach { layout ->
                            val selecionado = layoutRelatorioSelecionado == layout
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (selecionado) 2.dp else 1.dp,
                                        color = if (selecionado) Color(0xFF027DB8) else Color(0xFFD5DEE5),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .background(
                                        if (selecionado) Color(0xFFE9F6FC) else Color.Transparent
                                    )
                                    .clickable(enabled = !atualizandoOpcaoImpressao) {
                                        layoutRelatorioSelecionado = layout
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selecionado,
                                    enabled = !atualizandoOpcaoImpressao,
                                    onClick = { layoutRelatorioSelecionado = layout },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = Color(0xFF027DB8)
                                    )
                                )
                                Spacer(Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = "${layout.colunas} colunas",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (layout == PedidoRelatorioLayout.COLUNAS_42) {
                                            "Layout compacto para bobina térmica."
                                        } else {
                                            "Layout amplo com dados e itens em colunas."
                                        },
                                        fontSize = 12.sp,
                                        color = Color(0xFF607D8B)
                                    )
                                }
                            }
                        }
                        if (atualizandoOpcaoImpressao) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Text("Atualizando pedido...", fontSize = 13.sp)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !atualizandoOpcaoImpressao,
                        onClick = {
                            coroutineScope.launch {
                                atualizandoOpcaoImpressao = true
                                val atualizacao = cadastroProdutoViewModel.atualizarStatusImpressao(
                                    codPedido = pedidoRelatorio.codigoPedido,
                                    imprimir = true
                                )
                                if (atualizacao.isFailure) {
                                    atualizandoOpcaoImpressao = false
                                    platform.message("Não foi possível confirmar a impressão: ${atualizacao.exceptionOrNull()?.message}", long = true)
                                    return@launch
                                }

                                val impressao = platform.printReport(report = pedidoRelatorio,
                                    layout = layoutRelatorioSelecionado
                                )
                                atualizandoOpcaoImpressao = false
                                if (impressao.isSuccess) {
                                    preferenciasImpressao.edit()
                                        .putInt(
                                            "layout_pedido_colunas",
                                            layoutRelatorioSelecionado.colunas
                                        )
                                        .apply()
                                    navegarAposFinalizacao()
                                } else {
                                    platform.message("Erro ao gerar relatório: ${impressao.exceptionOrNull()?.message}", long = true)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF027DB8))
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Imprimir")
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        enabled = !atualizandoOpcaoImpressao,
                        onClick = {
                            coroutineScope.launch {
                                atualizandoOpcaoImpressao = true
                                val atualizacao = cadastroProdutoViewModel.atualizarStatusImpressao(
                                    codPedido = pedidoRelatorio.codigoPedido,
                                    imprimir = false
                                )
                                atualizandoOpcaoImpressao = false
                                if (atualizacao.isSuccess) {
                                    navegarAposFinalizacao()
                                } else {
                                    platform.message("Não foi possível concluir: ${atualizacao.exceptionOrNull()?.message}", long = true)
                                }
                            }
                        }
                    ) {
                        Text("Não imprimir")
                    }
                }
            )
        }

        if (showBloqueioCreditoDialog && bloqueioCredito != null) {
            val bloqueioAtual = bloqueioCredito!!
            DialogBloqueioLimiteCredito(
                bloqueio = bloqueioAtual,
                mensagem = cadastroProdutoViewModel.mensagemBloqueioLimiteCredito(bloqueioAtual),
                onDismiss = {
                    showBloqueioCreditoDialog = false
                    bloqueioCredito = null
                    cadastroProdutoViewModel.limparBloqueioCreditoAtual()
                }
            )
        }

        /*
         * Autorizacao de limite por supervisor guardada para reativacao futura:
         *
         * - abrir dialogo "Autorizar limite";
         * - solicitar e-mail e senha do supervisor;
         * - chamar cadastroProdutoViewModel.autorizarLimiteCredito(...);
         * - se autorizado, executar enviarPedidoComDetalhes(autorizacao).
         *
         * Por enquanto o fluxo correto e bloquear e exibir apenas
         * DialogBloqueioLimiteCredito, igual a validacao por item.
         */

        mensagemDialogoTransferencia?.let { mensagem ->
            MensagemTransferenciaDialog(
                mensagem = mensagem,
                onDismiss = { mensagemDialogoTransferencia = null }
            )
        }

        if (showFinalizarDialog) {
            AlertDialog(
                onDismissRequest = { showFinalizarDialog = false },
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false
                ),
                containerColor = Color.White,
                tonalElevation = 0.dp,

                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SaveAlt,
                                contentDescription = null,
                                tint = Color(0xFF027DB8),
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                "Finalizar pedido",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = { showFinalizarDialog = false },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFEEEEEE)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Fechar",
                                    tint = Color(0xFF757575),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "O que deseja fazer com este pedido?",
                            fontSize = 14.sp,
                            color = Color.Gray
                        )
                        Text(
                            "${selectedProducts.size} produto(s) — Total: ${
                                formatCacheCurrency(
                                    totalValor
                                )
                            }",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !isRestaurando,
                        onClick = {
                            showFinalizarDialog = false
                            // Regra 21.1 — quando exigido, é preciso lançar ao menos uma forma
                            // de pagamento; o valor pode ficar acima ou abaixo do total.
                            // Venda PDV segue o PAR_FORPAGFZDPED (formaPagamentoObrigatoria);
                            // Orçamento (tipoVenda=0) SEMPRE solicita, independente do parâmetro.
                            val exigeFormaPagamento = formaPagamentoObrigatoria || tipoVenda == "0"
                            if (exigeFormaPagamento && pagamentosSelecionados.isEmpty()) {
                                cadastroProdutoViewModel.carregarFormasPagamento()
                                showFormaPagamentoDialog = true
                            } else {
                                coroutineScope.launch { enviarPedidoComDetalhes() }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF2E7D32)
                        ),
                        shape = RoundedCornerShape(8.dp)
                         ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Finalizar", color = Color.White, fontWeight = FontWeight.Medium)
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                showFinalizarDialog = false
                                coroutineScope.launch {
                                    val resultado = cadastroProdutoViewModel.deixarPedidoPendente()
                                    withContext(Dispatchers.Main) {
                                        if (resultado.isSuccess) {
                                            // ✅ Limpa igual ao cancelar
                                            cadastroProdutoViewModel.limparAposCancelamento()
                                            platform.message("Pedido salvo como pendente", long = false)
                                            navController.popBackStack()
                                        } else {
                                            platform.message("Erro: ${resultado.exceptionOrNull()?.message}", long = true)
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFE65100)
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Backup,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pendente", color = Color.White, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            )
        }

        // ── Regra 21.1 — Lançamento dos pagamentos (forma + valor + parcelas) ─
        if (showFormaPagamentoDialog) {
            val totalAplicado = pagamentosSelecionados.sumOf { it.valor }
            val restante = (totalValor - totalAplicado).coerceAtLeast(0.0)

            var formaEscolhida by remember { mutableStateOf<com.example.pondovenda.model.FormaPagamento?>(null) }
            var dropdownExpanded by remember { mutableStateOf(false) }
            var valorText by remember { mutableStateOf("") }
            // Modo EDITÁVEL (N): o caixa escolhe a quantidade, os vencimentos e o
            // valor individual de cada parcela. Nenhum valor é preenchido pelo app.
            var qtdParcelasN by remember { mutableStateOf(1) }
            var parcelasTextN by remember { mutableStateOf("1") }
            var parcelasEditaveis by remember {
                mutableStateOf(listOf(LinhaParcelaEditavel("0", "")))
            }
            fun parseValor(texto: String): Double =
                texto.trim().replace(",", ".").toDoubleOrNull() ?: 0.0

            val valorDigitado = parseValor(valorText)
            val ehEditavel = formaEscolhida?.parcelasFixas == false

            // Ao trocar a forma ou a quantidade, recria linhas vazias para preenchimento.
            // Alterar o valor total não apaga valores de parcelas já digitados.
            LaunchedEffect(formaEscolhida?.codigo, ehEditavel, qtdParcelasN) {
                if (ehEditavel) {
                    parcelasEditaveis = gerarParcelasParaPreenchimento(qtdParcelasN)
                }
            }

            // Modo FIXO (S): parcelas vêm do plano da forma (percentuais + prazos).
            val parcelasFixasPlano = formaEscolhida
                ?.takeIf { it.parcelasFixas }
                ?.let { forma ->
                    com.example.pondovenda.model.CalculadoraParcelas.calcular(
                        plano = forma.planoParcelas,
                        valorTotal = if (valorDigitado > 0.0) valorDigitado else 0.0,
                        quantidade = forma.planoParcelas.size
                    )
                }
                .orEmpty()

            // Modo EDITÁVEL (N): a soma das parcelas deve bater com o total da forma.
            val somaParcelasEditaveis = parcelasEditaveis.sumOf { parseValor(it.valor) }
            val diasValidos = parcelasEditaveis.all {
                (it.dias.trim().toIntOrNull() ?: -1) >= 0
            }
            val parcelasEditaveisOk = valorDigitado > 0.0 && diasValidos &&
                parcelasEditaveis.all { parseValor(it.valor) > 0.0 } &&
                kotlin.math.abs(somaParcelasEditaveis - valorDigitado) < 0.01

            val parcelasFinais: List<com.example.pondovenda.model.ParcelaPagamento> =
                if (ehEditavel) {
                    parcelasEditaveis.mapIndexed { i, linha ->
                        com.example.pondovenda.model.ParcelaPagamento(
                            numParcela = i + 1,
                            prazo = linha.dias.trim().toIntOrNull() ?: 0,
                            valor = parseValor(linha.valor)
                        )
                    }
                } else {
                    parcelasFixasPlano
                }

            // Ajuste — o valor lançado não pode ultrapassar o restante do pedido:
            // não se aceita pagar mais do que o total (ex.: R$ 20 num pedido de R$ 10).
            val excedeRestante = valorDigitado > restante + 0.009
            val podeAdicionar = formaEscolhida != null && valorDigitado > 0.0 &&
                !excedeRestante &&
                (if (ehEditavel) parcelasEditaveisOk else parcelasFixasPlano.isNotEmpty())

            AlertDialog(
                onDismissRequest = {
                    // Back = cancelar o lançamento (mesmo comportamento do "Voltar").
                    cadastroProdutoViewModel.limparPagamentosSelecionados()
                    showFormaPagamentoDialog = false
                },
                modifier = Modifier.fillMaxWidth(0.96f),
                properties = DialogProperties(
                    dismissOnBackPress = true,
                    dismissOnClickOutside = false,
                    usePlatformDefaultWidth = false
                ),
                containerColor = Color.White,
                tonalElevation = 0.dp,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Payments,
                            contentDescription = null,
                            tint = Color(0xFF027DB8),
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            "Adicionar pagamento",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                },
                text = {
                    when {
                        isLoadingFormasPagamento -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color(0xFF027DB8),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Carregando formas...", color = Color.Gray, fontSize = 14.sp)
                            }
                        }

                        formasPagamentoDisponiveis.isEmpty() -> {
                            Text(
                                "Nenhuma forma de pagamento disponível.",
                                color = Color(0xFF757575),
                                fontSize = 14.sp
                            )
                        }

                        else -> {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // ── Resumo: total do pedido × restante ────────
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (restante > 0.009) Color(0xFFFFF3E0)
                                            else Color(0xFFE8F5E9)
                                        )
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            "Total do pedido",
                                            fontSize = 13.sp,
                                            color = Color(0xFF757575)
                                        )
                                        Text(
                                            formatCacheCurrency(totalValor),
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF424242)
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            "Restante",
                                            fontSize = 13.sp,
                                            color = Color(0xFF757575)
                                        )
                                        Text(
                                            formatCacheCurrency(restante),
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (restante > 0.009) Color(0xFFE65100)
                                            else Color(0xFF2E7D32)
                                        )
                                    }
                                }

                                // ── Forma de pagamento ────────────────────────
                                ExposedDropdownMenuBox(
                                    expanded = dropdownExpanded,
                                    onExpandedChange = { dropdownExpanded = !dropdownExpanded },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        readOnly = true,
                                        value = formaEscolhida?.descricaoComCodigo()
                                            ?: "Selecione a forma",
                                        onValueChange = {},
                                        textStyle = LocalTextStyle.current.copy(fontSize = 16.sp),
                                        label = { Text("Forma de pagamento") },
                                        trailingIcon = {
                                            Icon(
                                                Icons.Filled.ArrowDropDown,
                                                contentDescription = "Expandir menu"
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(),
                                        shape = RoundedCornerShape(8.dp),
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Color(0xFF027DB8),
                                            unfocusedBorderColor = Color(0xFFB0BEC5),
                                            focusedLabelColor = Color(0xFF027DB8),
                                            unfocusedLabelColor = Color(0xFF90A4AE),
                                            focusedTextColor = Color.Black,
                                            unfocusedTextColor = Color.Black,
                                            cursorColor = Color(0xFF027DB8)
                                        )
                                    )
                                    ExposedDropdownMenu(
                                        expanded = dropdownExpanded,
                                        onDismissRequest = { dropdownExpanded = false },
                                        modifier = Modifier.exposedDropdownSize()
                                    ) {
                                        formasPagamentoDisponiveis.forEach { forma ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = forma.descricaoComCodigo(),
                                                        color = Color.Black,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                onClick = {
                                                    dropdownExpanded = false
                                                    formaEscolhida = forma
                                                    // Forma editável (N) começa 1x à vista.
                                                    qtdParcelasN = 1
                                                    parcelasTextN = "1"
                                                    // Regenera aqui direto (não só via LaunchedEffect):
                                                    // reselecionar a MESMA forma não muda nenhuma key
                                                    // do efeito (código/qtd iguais), então sem isso a
                                                    // lista antiga (com edições manuais) ficaria presa.
                                                    if (!forma.parcelasFixas) {
                                                        parcelasEditaveis =
                                                            gerarParcelasParaPreenchimento(1)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }

                                // ── Valor ──────────────────────────────────────
                                OutlinedTextField(
                                    value = valorText,
                                    onValueChange = { valorText = it },
                                    label = { Text("Valor") },
                                    placeholder = { Text("0,00") },
                                    textStyle = LocalTextStyle.current.copy(fontSize = 17.sp),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal
                                    ),
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF027DB8),
                                        unfocusedBorderColor = Color(0xFFB0BEC5),
                                        focusedLabelColor = Color(0xFF027DB8),
                                        unfocusedLabelColor = Color(0xFF90A4AE),
                                        cursorColor = Color(0xFF027DB8)
                                    )
                                )

                                // Ajuste — avisa quando o valor passa do restante.
                                if (excedeRestante) {
                                    Text(
                                        text = "O valor não pode ser maior que o restante " +
                                            "(${formatCacheCurrency(restante)}).",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFFD32F2F)
                                    )
                                }

                                // ══ Modo FIXO (TCB_PRDF='S'): prévia travada do plano ══
                                if (formaEscolhida != null && !ehEditavel &&
                                    parcelasFixasPlano.size > 1 && valorDigitado > 0.0
                                ) {
                                    Text(
                                        text = "Parcelas (fixas): " +
                                            parcelasFixasPlano.joinToString("   ") { p ->
                                                "${p.numParcela}ª " +
                                                    "${formatCacheCurrency(p.valor)} " +
                                                    "(${p.prazo}d)"
                                            },
                                        fontSize = 13.sp,
                                        color = Color(0xFF027DB8),
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                // ══ Modo EDITÁVEL (TCB_PRDF='N'): caixa escolhe a qtd ══
                                if (formaEscolhida != null && ehEditavel) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        // Quantidade de parcelas → cria campos de valor vazios.
                                        OutlinedTextField(
                                            value = parcelasTextN,
                                            onValueChange = { novo ->
                                                if (novo.all { it.isDigit() } && novo.length <= 2) {
                                                    parcelasTextN = novo
                                                    val novaQtd =
                                                        novo.toIntOrNull()?.coerceAtLeast(1) ?: 1
                                                    qtdParcelasN = novaQtd
                                                    // Regenera direto: redigitar a MESMA quantidade
                                                    // (ex.: já é "1", caixa aperta "1" de novo) não
                                                    // muda a key do LaunchedEffect, então sem isso a
                                                    // lista antiga ficaria presa (mesmo furo do onClick
                                                    // de forma, mesma correção).
                                                    parcelasEditaveis =
                                                        gerarParcelasParaPreenchimento(novaQtd)
                                                }
                                            },
                                            label = { Text("Quantidade de parcelas") },
                                            textStyle = LocalTextStyle.current.copy(fontSize = 16.sp),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Number
                                            ),
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = Color(0xFF027DB8),
                                                unfocusedBorderColor = Color(0xFFB0BEC5),
                                                focusedLabelColor = Color(0xFF027DB8),
                                                unfocusedLabelColor = Color(0xFF90A4AE),
                                                cursorColor = Color(0xFF027DB8)
                                            )
                                        )
                                        // Linhas geradas (dias + valor), ainda editáveis.
                                        parcelasEditaveis.forEachIndexed { index, linha ->
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "${index + 1}ª",
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color(0xFF424242),
                                                    modifier = Modifier.width(28.dp)
                                                )
                                                OutlinedTextField(
                                                    value = linha.dias,
                                                    onValueChange = { novo ->
                                                        if (novo.all { it.isDigit() } &&
                                                            novo.length <= 4
                                                        ) {
                                                            parcelasEditaveis =
                                                                parcelasEditaveis.toMutableList()
                                                                    .also {
                                                                        it[index] =
                                                                            linha.copy(dias = novo)
                                                                    }
                                                        }
                                                    },
                                                    label = { Text("Dias") },
                                                    textStyle = LocalTextStyle.current
                                                        .copy(fontSize = 16.sp),
                                                    keyboardOptions = KeyboardOptions(
                                                        keyboardType = KeyboardType.Number
                                                    ),
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.weight(0.9f),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = Color(0xFF027DB8),
                                                        unfocusedBorderColor = Color(0xFFB0BEC5),
                                                        focusedLabelColor = Color(0xFF027DB8),
                                                        unfocusedLabelColor = Color(0xFF90A4AE),
                                                        cursorColor = Color(0xFF027DB8)
                                                    )
                                                )
                                                OutlinedTextField(
                                                    value = linha.valor,
                                                    onValueChange = { novo ->
                                                        parcelasEditaveis =
                                                            parcelasEditaveis.toMutableList()
                                                                .also {
                                                                    it[index] =
                                                                        linha.copy(valor = novo)
                                                                }
                                                    },
                                                    label = { Text("Valor") },
                                                    textStyle = LocalTextStyle.current
                                                        .copy(fontSize = 16.sp),
                                                    keyboardOptions = KeyboardOptions(
                                                        keyboardType = KeyboardType.Decimal
                                                    ),
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.weight(1.4f),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = Color(0xFF027DB8),
                                                        unfocusedBorderColor = Color(0xFFB0BEC5),
                                                        focusedLabelColor = Color(0xFF027DB8),
                                                        unfocusedLabelColor = Color(0xFF90A4AE),
                                                        cursorColor = Color(0xFF027DB8)
                                                    )
                                                )
                                            }
                                        }
                                        // Indicador soma × total.
                                        if (valorDigitado > 0.0) {
                                            val bate = kotlin.math.abs(
                                                somaParcelasEditaveis - valorDigitado
                                            ) < 0.01
                                            Text(
                                                text = "Soma das parcelas: " +
                                                    "${formatCacheCurrency(somaParcelasEditaveis)}" +
                                                    " / ${formatCacheCurrency(valorDigitado)}",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (bate) Color(0xFF2E7D32)
                                                else Color(0xFFD32F2F)
                                            )
                                        }
                                    }
                                }

                                // ── Usar restante ──────────────────────────────
                                OutlinedButton(
                                    onClick = {
                                        valorText = formatOrderNumber(restante, 2)
                                            .replace('.', ',')
                                    },
                                    enabled = restante > 0.009,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text(
                                        "Usar restante",
                                        color = if (restante > 0.009) Color(0xFF027DB8)
                                        else Color.Gray,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                // ── Botão adicionar ───────────────────────────
                                Button(
                                    onClick = {
                                        formaEscolhida?.let { forma ->
                                            cadastroProdutoViewModel.adicionarPagamento(
                                                forma = forma,
                                                valor = valorDigitado,
                                                parcelas = parcelasFinais
                                            )
                                            formaEscolhida = null
                                            valorText = ""
                                            qtdParcelasN = 1
                                            parcelasTextN = "1"
                                            parcelasEditaveis =
                                                listOf(LinhaParcelaEditavel("0", ""))
                                        }
                                    },
                                    enabled = podeAdicionar,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF027DB8),
                                        disabledContainerColor = Color(0xFFB0BEC5)
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        "Adicionar pagamento",
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                // ── Tabela de pagamentos lançados ─────────────
                                if (pagamentosSelecionados.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(
                                                1.dp,
                                                Color(0xFFE0E0E0),
                                                RoundedCornerShape(8.dp)
                                            )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFF027DB8))
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "FORMA", modifier = Modifier.weight(1.4f),
                                                color = Color.White, fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                "PARCELA", modifier = Modifier.weight(0.8f),
                                                color = Color.White, fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                "VALOR", modifier = Modifier.weight(1f),
                                                color = Color.White, fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.End
                                            )
                                            Spacer(modifier = Modifier.width(36.dp))
                                        }
                                        pagamentosSelecionados.forEachIndexed { index, pagamento ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(
                                                        horizontal = 12.dp,
                                                        vertical = 6.dp
                                                    ),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    when {
                                                        pagamento.tcbDesc.isBlank() -> pagamento.tcbCodi
                                                        pagamento.tcbCodi.isBlank() -> pagamento.tcbDesc
                                                        else -> "${pagamento.tcbCodi} - ${pagamento.tcbDesc}"
                                                    },
                                                    modifier = Modifier.weight(1.4f),
                                                    fontSize = 15.sp,
                                                    color = Color(0xFF424242),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "${pagamento.parcelas.size}x",
                                                    modifier = Modifier.weight(0.8f),
                                                    fontSize = 15.sp,
                                                    color = Color(0xFF424242),
                                                    textAlign = TextAlign.Center
                                                )
                                                Text(
                                                    formatCacheCurrency(pagamento.valor),
                                                    modifier = Modifier.weight(1f),
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color(0xFF424242),
                                                    textAlign = TextAlign.End
                                                )
                                                IconButton(
                                                    onClick = {
                                                        cadastroProdutoViewModel
                                                            .removerPagamento(index)
                                                    },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "Remover",
                                                        tint = Color(0xFFD32F2F),
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = Color(0xFFE0E0E0))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                "Total recebido",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF424242)
                                            )
                                            Text(
                                                formatCacheCurrency(totalAplicado),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF2E7D32)
                                            )
                                        }
                                        if (restante > 0.009) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(
                                                        horizontal = 12.dp,
                                                        vertical = 4.dp
                                                    )
                                                    .padding(bottom = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    "Faltando",
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFE65100)
                                                )
                                                Text(
                                                    formatCacheCurrency(restante),
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFE65100)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (restante > 0.009) {
                                platform.message("Faltam ${formatCacheCurrency(restante)} " +
                                        "para quitar o pedido.", long = true)
                            }
                            showFormaPagamentoDialog = false
                            coroutineScope.launch { enviarPedidoComDetalhes() }
                        },
                        enabled = pagamentosSelecionados.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF2E7D32),
                            disabledContainerColor = Color(0xFF2E7D32).copy(alpha = 0.4f)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Finalizar",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        // Voltar = cancelar o lançamento: descarta os pagamentos já
                        // lançados para que um novo "Finalizar" volte a exigir a tela
                        // de forma de pagamento (evita finalizar direto com pagamento parcial).
                        cadastroProdutoViewModel.limparPagamentosSelecionados()
                        showFormaPagamentoDialog = false
                    }) {
                        Text("Voltar", color = Color(0xFF757575), fontSize = 15.sp)
                    }
                }
            )
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },

            topBar = {

                TopAppBar(

                    title = {
                        Text(
                            "Catálogo",
                            fontSize = 18.sp,
                            color = Color.White
                        )
                    },

                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF027DB8)
                    ),

                    navigationIcon = {

                        IconButton(
                            onClick = {
                                if (selectedProducts.isNotEmpty()) {
                                    showCancelDialog = true
                                } else {
                                    navController.popBackStack()
                                }
                            }
                        ) {

                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(
                                        color = Color.White.copy(alpha = 0.50f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {

                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Voltar",
                                    tint = Color.White
                                )
                            }
                        }
                    },

                    actions = {

                        TextButton(
                            onClick = { showFilterDialog = true }
                        ) {

                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {

                                Icon(
                                    Icons.Default.FilterList,
                                    contentDescription = "Filtro",
                                    tint = Color.White
                                )

                                Spacer(modifier = Modifier.width(4.dp))

                                Text(
                                    "Filtro",
                                    color = Color.White,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(horizontal = 20.dp, vertical = 30.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "ITEM(S): $totalSelecionados",  // era "$totalSelecionados selecionado(s)"
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF424242)
                        )
                        Text(
                            text = "Total: ${formatCacheCurrency(totalValor)}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E7D32)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Button(
                            onClick = { showBottomSheet = true },
                            modifier = Modifier.weight(1f).padding(end = 4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF027DB8)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.ShoppingCart,
                                    contentDescription = "Carrinho",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Carrinho",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (selectedProducts.isEmpty()) {
                                    platform.message("Adicione pelo menos um produto", long = false)
                                    return@Button
                                }
                                showFinalizarDialog = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF027DB8),
                                disabledContainerColor = Color(0xFF027DB8).copy(alpha = 0.4f)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            enabled = selectedProducts.isNotEmpty()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.SaveAlt,
                                    contentDescription = "Finalizar",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Finalizar",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            },
            content = { paddingValues ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .background(Color.White)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF027DB8))
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        ProdutoSearchBar(
                            query = searchText,
                            onQueryChange = { query -> produtoViewModel.updateSearch(query) },
                            onScanClick = {
                                requestCamera()
                            },
                            modifier = Modifier.fillMaxWidth(0.95f),
                            isSearchingPrice = isSearchingPrice || isLoadingPrecos
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    when {
                        produtoUiState.isLoading && produtoUiState.filteredProducts.isEmpty() -> {
                            ProdutoListSkeleton(itemCount = 8)
                        }

                        produtosParaExibir.isEmpty() && !produtoUiState.isLoading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (searchText.isNotBlank()) "Nenhum produto encontrado para '$searchText'" else "Nenhum produto encontrado.",
                                    color = Color(0xFF757575),
                                    fontSize = 16.sp
                                )
                            }
                        }

                        else -> {
                            LazyColumn(
                                state = listState,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(12.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(items = produtosParaExibir, key = { it.proCodi }) { produto ->
                                    val proCodiNorm = normalizarProCodi(produto.proCodi)
                                    val quantidadeAtual = selectedProducts.find {
                                        normalizarProCodi(it.proCodi) == proCodiNorm
                                    }?.quantidade ?: 0.0
                                    ProdutoCardItem(
                                        produto = produto,
                                        locCodi = locCodi,
                                        precos = precos,
                                        parPrecoQt = parPrecoQt,
                                        quantidadeAtual = quantidadeAtual.toDouble(),
                                        produtoViewModel = produtoViewModel,
                                        cadastroProdutoViewModel = cadastroProdutoViewModel,
                                        platform = platform,
                                        navController = navController,
                                        getPriceForProduct = ::getPriceForProduct,
                                        aplicarPrecoTransferencia = aplicarPrecoTransferencia,
                                        tipoVenda = tipoVenda,
                                        tabelaPrecoInt = tabelaPrecoInt,
                                        normalizarProCodi = ::normalizarProCodi,
                                        coroutineScope = coroutineScope
                                    )
                                }
                                if (produtoUiState.isLoadingMore) {
                                    item {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(20.dp),
                                                    color = Color(0xFF027DB8),
                                                    strokeWidth = 2.dp
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    "Carregando mais produtos...",
                                                    color = Color.Gray,
                                                    fontSize = 14.sp
                                                )
                                            }
                                        }
                                    }
                                }
                                if (!produtoUiState.hasMoreData && produtosParaExibir.isNotEmpty() && searchText.isBlank()) {
                                    item {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                "Todos os produtos foram carregados",
                                                color = Color.Gray,
                                                fontSize = 14.sp,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        )
        LaunchedEffect(listState) {
            snapshotFlow {
                val layoutInfo = listState.layoutInfo
                val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull()
                val totalItems = layoutInfo.totalItemsCount
                Triple(
                    lastVisibleItem?.index,
                    totalItems,
                    listState.layoutInfo.visibleItemsInfo.size
                )
            }
                .distinctUntilChanged()
                .collect { (lastVisibleIndex, totalItems, visibleCount) ->
                    Log.d(
                        "SCROLL_DEBUG",
                        "Último visível: $lastVisibleIndex | Total: $totalItems | Visíveis: $visibleCount"
                    )

                    if (lastVisibleIndex != null && totalItems > 0) {
                        val threshold = 3  // Trigger quando faltar 3 itens para o fim
                        val itemsRemaining = totalItems - lastVisibleIndex - 1

                        Log.d(
                            "SCROLL_DEBUG",
                            "Itens restantes: $itemsRemaining | Threshold: $threshold"
                        )

                        if (itemsRemaining <= threshold &&
                            !produtoUiState.isLoadingMore &&
                            produtoUiState.hasMoreData
                        ) {
                            Log.d("PAGINACAO_TRIGGER", "✅ Trigger de paginação acionado!")
                            produtoViewModel.requestNextPageIfNeeded(
                                lastVisibleIndex = lastVisibleIndex,
                                totalItems = totalItems
                            )
                        }
                    }
                }
        }

        if (showScanner) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                platform.scanner(
                    onBarcode = { codigo ->
                        produtoViewModel.updateBarcodeSearch(codigo)
                        showScanner = false
                    },
                    onClose = { showScanner = false }
                )
            }
        }

        if (showFilterDialog) {
            FilterDialog(
                selectedFilter = selectedFilter,
                filterOptions = filterOptions,
                onFilterSelected = { selectedFilter = it },
                onDismiss = { showFilterDialog = false },
                onApply = {
                    produtoViewModel.setFilterType(selectedFilter)
                    showFilterDialog = false
                }
            )
        }

        if (showBottomSheet) {
            val dataAtual = remember {
                "${orderDateBr()} ${orderTime().take(5)}"
            }

            BottomSheetProdutos(
                selectedProducts = selectedProducts,
                onDismiss = { showBottomSheet = false },
                onRemoveProduto = { },
                onEditarProduto = { produto ->
                    showBottomSheet = false
                    cadastroProdutoViewModel.iniciarEdicao(produto)
                    val proFracaoValor =
                        if (produto.proFracao?.trim().equals("S", ignoreCase = true)) "S" else "N"
                    navController.navigate(
                        "editar_produto_selecionado/$locCodi/$parPrecoQt/${produto.proCodi}/$tipoVenda/$proFracaoValor"
                    )
                },
                coroutineScope = coroutineScope,
                cadastroProdutoViewModel = cadastroProdutoViewModel,
                platform = platform,
                onCarrinhoEsvaziado = {
                    showBottomSheet = false
                    showCarrinhoVazioDialog = true
                },
                locNomeFantasia = locNomeFantasia,
                userName = userName,
                tipoVenda = tipoVenda,
                venCodi = venCodi,
                clienteNome = nomeClienteDiversos.ifBlank { clienteTemporario?.nome ?: "" },
                dataPedido = dataAtual,
                codigoPedido = codigoPedidoAtual?.toString() ?: "",
                // ✅ Lê direto do clienteTemporario, que já tem os dados do cliente selecionado
                telefoneCliente = clienteTemporario?.telefone?.trim() ?: telefoneCliente,
                cpfOuCnpj = clienteTemporario?.codigoCliente?.trim() ?: codigoCliente
            )
        }
    }



    // ═══════════════════════════════════════════════════════════
    // COMPONENTES UI (inalterados)
    // ═══════════════════════════════════════════════════════════

    @Composable
    fun ShimmerEffect(): Brush {
        val shimmerColors = listOf(Color(0xFFE0E0E0), Color(0xFFF0F0F0), Color(0xFFE0E0E0))
        val transition = rememberInfiniteTransition(label = "shimmer")
        val translateAnimation by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1000f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "translate"
        )
        return Brush.linearGradient(
            colors = shimmerColors,
            start = androidx.compose.ui.geometry.Offset(translateAnimation - 200, 0f),
            end = androidx.compose.ui.geometry.Offset(translateAnimation, 0f)
        )
    }

    @Composable
    fun ProdutoCardItemSkeleton() {
        Card(
            modifier = Modifier.fillMaxWidth().height(140.dp),
            shape = RoundedCornerShape(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(64.dp).padding(end = 12.dp).background(ShimmerEffect(), shape = CircleShape))
                Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                    Box(modifier = Modifier.fillMaxWidth(0.7f).height(18.dp).background(ShimmerEffect(), shape = RoundedCornerShape(4.dp)))
                    Row(modifier = Modifier.fillMaxWidth().height(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Box(modifier = Modifier.weight(0.4f).height(12.dp).background(ShimmerEffect(), shape = RoundedCornerShape(4.dp)))
                        Box(modifier = Modifier.weight(0.4f).height(12.dp).background(ShimmerEffect(), shape = RoundedCornerShape(4.dp)))
                    }
                    Box(modifier = Modifier.fillMaxWidth(0.5f).height(12.dp).background(ShimmerEffect(), shape = RoundedCornerShape(4.dp)))
                }
            }
        }
    }

    @Composable
    fun ProdutoListSkeleton(itemCount: Int = 6) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(itemCount) { ProdutoCardItemSkeleton() }
        }
    }

    @Composable
    fun ProdutoCardItem(
        produto: Produto,
        locCodi: String,
        precos: List<Preco>,
        parPrecoQt: String,
        quantidadeAtual: Double,
        produtoViewModel: ProdutoViewModel,
        cadastroProdutoViewModel: CadastroProdutoViewModel,
        platform: OrderPlatform,
        navController: OrderNavigation,
        getPriceForProduct: (Produto, String, List<Preco>, Double, String) -> Double,
        aplicarPrecoTransferencia: Boolean,
        tipoVenda: String,
        tabelaPrecoInt: Int = 1,
        normalizarProCodi: (String?) -> String,
        coroutineScope: CoroutineScope
    ) {
        val uiState by produtoViewModel.uiState.collectAsState()
        val isLoadingPrecos by cadastroProdutoViewModel.isLoadingPrecos.collectAsState()
        val produtoAtualizado = uiState.detalhesCache[produto.proCodi] ?: produto

        var imageBitmap: ImageBitmap? by remember(produto.proCodi) { mutableStateOf<ImageBitmap?>(null) }
        var isLoadingImage by remember(produto.proCodi) { mutableStateOf(false) }
        var isCheckingStock by remember { mutableStateOf(false) }
        var isDetailsLoaded by remember(produto.proCodi) { mutableStateOf(false) }

        var estoqueCardAtualizado by remember(produto.proCodi) {
            mutableStateOf<Double?>(produtoAtualizado.estoques?.firstOrNull()?.estQuan)
        }

        var showEstoqueDialog by remember { mutableStateOf(false) }
        var estoquesDetalhados by remember { mutableStateOf<List<Any>>(emptyList()) }
        var isLoadingEstoques by remember { mutableStateOf(false) }

        LaunchedEffect(produto.proCodi) {
            try {
                val response = cadastroProdutoViewModel.apiService.getEstoquePorProduto(produto.proCodi)
                if (response.isSuccessful && response.body() != null) {
                    val item = response.body()!!.data
                        .firstOrNull { it.LOC_CODI.trim() == locCodi.trim() }
                        ?: response.body()!!.data.firstOrNull()
                    withContext(Dispatchers.Default) { estoqueCardAtualizado = item?.EST_QUAN }
                } else {
                    estoqueCardAtualizado = estoqueCardAtualizado ?: 0.0
                }
            } catch (e: Exception) {
                estoqueCardAtualizado = estoqueCardAtualizado ?: 0.0
            }
        }

        LaunchedEffect(produto.proCodi) {
            if (uiState.detalhesCache[produto.proCodi] != null) {
                isDetailsLoaded = true
                return@LaunchedEffect
            }
            produtoViewModel.fetchProdutoDetalhes(produto.proCodi)
            isDetailsLoaded = true
        }

        val temPrecoCarregado = remember(precos, produtoAtualizado.proCodi, locCodi, parPrecoQt) {
            val proCodiNorm = normalizarProCodi(produtoAtualizado.proCodi)
            val precosProduto = precos.filter { p ->
                normalizarProCodi(p.matCodi) == proCodiNorm &&
                    p.locCodi.trim() == locCodi.trim()
            }
            if (parPrecoQt == "S") {
                (1..4).all { tabela -> precosProduto.any { it.tabela == tabela } }
            } else {
                precosProduto.isNotEmpty()
            }
        }

        val prontoParaInteragir = isDetailsLoaded &&
                estoqueCardAtualizado != null &&
                temPrecoCarregado &&
                !isCheckingStock

        val eanPrincipal = remember(produtoAtualizado.eans) {
            produtoAtualizado.eans?.find { it.nota?.trim()?.equals("S", ignoreCase = true) == true }?.codigo
                ?: produtoAtualizado.eans?.firstOrNull()?.codigo
        }

        LaunchedEffect(produtoAtualizado.mftFoto) {
            produtoAtualizado.mftFoto?.let { foto ->
                if (foto.isNotEmpty() && !isLoadingImage) {
                    isLoadingImage = true
                    withContext(ioDispatcher) {
                        try {
                            withContext(Dispatchers.Main) { imageBitmap = decodeCatalogImage(foto) }
                        } catch (e: Exception) {
                            imageBitmap = null
                        } finally {
                            isLoadingImage = false
                        }
                    }
                }
            }
        }

        DisposableEffect(produto.proCodi) { onDispose { imageBitmap = null } }

        val preco by remember(precos, produtoAtualizado.proCodi, quantidadeAtual, locCodi, parPrecoQt, aplicarPrecoTransferencia) {
            derivedStateOf { getPriceForProduct(produtoAtualizado, locCodi, precos, quantidadeAtual, parPrecoQt) }
        }

        val quantidadeExibida = remember(quantidadeAtual, produtoAtualizado.proFracao) {
            val ehFracionado = produtoAtualizado.proFracao?.trim()?.uppercase() == "S"
            val temParteFracionaria = quantidadeAtual % 1 != 0.0
            when {
                !ehFracionado -> quantidadeAtual.toLong().toString()
                ehFracionado && !temParteFracionaria -> quantidadeAtual.toLong().toString()
                else -> formatOrderNumberPt(3, quantidadeAtual)
                    .removeSuffix("0").removeSuffix(",").ifEmpty { "0" }
            }
        }

        if (!isDetailsLoaded) {
            Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF027DB8), strokeWidth = 2.dp)
            }
        } else {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 0.dp)
                    .shadow(1.dp, RoundedCornerShape(12.dp))
                    .clickable {
                        if (!prontoParaInteragir) {
                            val msg = when {
                                !isDetailsLoaded              -> "Carregando produto..."
                                estoqueCardAtualizado == null -> "Verificando estoque..."
                                !temPrecoCarregado            -> "Buscando preço..."
                                else                          -> "Aguarde..."
                            }
                            platform.message(msg, long = false)
                            return@clickable
                        }

                        val proCodiOriginal = produtoAtualizado.proCodi ?: ""
                        val proCodiNorm = normalizarProCodi(proCodiOriginal)
                        val produtoExistente = cadastroProdutoViewModel.produtosSelecionados.value
                            .find { normalizarProCodi(it.proCodi) == proCodiNorm }
                        val ehFracionado = produtoAtualizado.proFracao?.trim()?.uppercase() == "S"
                        val quantidadeParaAdicionar = produtoExistente?.quantidade ?: if (ehFracionado) 0.001 else 1.0

                        isCheckingStock = true
                        cadastroProdutoViewModel.verificarEstoqueDisponivel(
                            proCodi = proCodiOriginal,
                            quantidade = quantidadeParaAdicionar,
                            tipoVenda = tipoVenda
                        ) { estoqueDisponivel, mensagemErro ->
                            isCheckingStock = false
                            if (estoqueDisponivel) {
                                val precoUnitario = getPriceForProduct(produtoAtualizado, locCodi, precos, quantidadeParaAdicionar, parPrecoQt)
                                val tamCodiEstoqueCorreto = produtoAtualizado.estoques
                                    ?.firstOrNull { it.locCodi?.trim() == locCodi.trim() }
                                    ?.tamCodiEstoque?.trim()?.takeIf { it.isNotBlank() }
                                    ?: produtoAtualizado.estoques
                                        ?.firstOrNull { it.tamCodiEstoque?.isNotBlank() == true }
                                        ?.tamCodiEstoque?.trim()?.takeIf { it.isNotBlank() }
                                val quantidadeInicial = produtoExistente?.quantidade ?: 1.0
                                val produtoSelecionado = ProdutoSelecionado(
                                    proCodi = proCodiOriginal,
                                    proDesc = produtoAtualizado.proDesc,
                                    prodPreco = formatOrderNumber(2, precoUnitario),
                                    quantidade = quantidadeInicial,
                                    mftFoto = produtoAtualizado.mftFoto,
                                    prodEAN = eanPrincipal,
                                    estoqueMaximo = estoqueCardAtualizado,
                                    precoBaseSelecionado = precoUnitario,
                                    valorFinal = precoUnitario * quantidadeInicial,
                                    tamCodiEstoque = tamCodiEstoqueCorreto,
                                    descontoValor = 0.0,
                                    descontoTipo = "",
                                    proFracao = produtoAtualizado.proFracao,
                                    proVdtp = produtoAtualizado.proVdtp,
                                    matPeso = produtoAtualizado.matPeso?.replace(",", ".")?.toDoubleOrNull(),
                                    refeProduto = produtoAtualizado.refeProduto,
                                    corCodi = produtoAtualizado.corCodi,
                                    corDesr = produtoAtualizado.corProduto,
                                    tamCodi = produtoAtualizado.tamCodi,
                                    tamDesr = produtoAtualizado.prodTamanho,
                                )
                                val proFracaoValor = if (produtoAtualizado.proFracao?.trim().equals("S", ignoreCase = true)) "S" else "N"
                                cadastroProdutoViewModel.iniciarEdicao(produtoSelecionado)
                                navController.navigate("editar_produto_selecionado/$locCodi/$parPrecoQt/$proCodiOriginal/$tipoVenda/$proFracaoValor")
                            } else {
                                platform.message(mensagemErro ?: "Estoque insuficiente", long = true)
                            }
                        }
                    },
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // 🖼️ Imagem
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF2F4F7)),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isLoadingImage -> CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.Gray, strokeWidth = 2.dp)
                            imageBitmap != null -> Image(bitmap = imageBitmap!!, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else -> Icon(Icons.Default.ImageNotSupported, contentDescription = null, tint = Color.Gray.copy(alpha = 0.5f), modifier = Modifier.size(28.dp))
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // 📝 Informações
                    Column(modifier = Modifier.weight(1f)) {

                        // Nome + botão Lojas
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = produtoAtualizado.proDesc ?: "(sem nome)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1A1C1E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    coroutineScope.launch {
                                        showEstoqueDialog = true
                                        isLoadingEstoques = true
                                        try {
                                            val response = cadastroProdutoViewModel.apiService.getEstoqueSeparadoPorProduto(produto.proCodi)
                                            if (response.isSuccessful) estoquesDetalhados = response.body()?.ESTOQUES ?: emptyList()
                                        } catch (e: Exception) {
                                            Log.e("ESTOQUE_CARD", "Erro: ${e.message}")
                                        } finally {
                                            isLoadingEstoques = false
                                        }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(22.dp)
                            ) {
                                Icon(Icons.Default.Inventory, contentDescription = null, tint = Color(0xFF027DB8), modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Lojas", fontSize = 11.sp, color = Color(0xFF027DB8))
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        // Referência | EAN
                        Row(Modifier.fillMaxWidth()) {
                            InfoItemCompact(
                                modifier = Modifier.weight(1f),
                                titulo = "Referência",
                                valor = produtoAtualizado.refeProduto?.trim()?.ifBlank { "-" } ?: "-"
                            )

                            InfoItemCompact(
                                modifier = Modifier.weight(1f),
                                titulo = "EAN",
                                valor = eanPrincipal
                                    ?.trim()
                                    ?.removePrefix("00")
                                    ?.ifBlank { "-" } ?: "-"
                            )
                        }

                        Spacer(modifier = Modifier.height(1.dp))

                        val corExibida = produtoAtualizado.corProduto?.trim()?.takeIf { it.isNotBlank() }
                        val tamanhoExibido = produtoAtualizado.prodTamanho?.trim()?.takeIf { it.isNotBlank() }
                        if (corExibida != null || tamanhoExibido != null) {
                            // Cor | Tamanho
                            Row(Modifier.fillMaxWidth()) {
                                corExibida?.let {
                                    InfoItemCompact(
                                        modifier = Modifier.weight(1f),
                                        titulo = "Cor",
                                        valor = it
                                    )
                                }
                                tamanhoExibido?.let {
                                    InfoItemCompact(
                                        modifier = Modifier.weight(1f),
                                        titulo = "Tamanho",
                                        valor = it
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(1.dp))
                        }

                        // Código | Estoque
                        Row(Modifier.fillMaxWidth()) {
                            InfoItemCompact(
                                modifier = Modifier.weight(1f),
                                titulo = "Código",
                                valor = produtoAtualizado.proCodi?.trim()?.ifBlank { "-" } ?: "-"
                            )
                            InfoItemCompact(
                                modifier = Modifier.weight(1f),
                                titulo = "Estoque",
                                valor = run {
                                    val estoque = estoqueCardAtualizado ?: 0.0
                                    val proFracao = produtoAtualizado.proFracao?.trim()?.uppercase()
                                    when {
                                        proFracao == "S" && estoque > 0 -> formatCatalogNumber(estoque, 3)
                                        estoque > 0 -> formatCatalogNumber(estoque, 0)
                                        else -> "0"
                                    }
                                },
                                valorColor = if ((estoqueCardAtualizado ?: 0.0) > 0) Color(0xFF44474E) else Color.Red
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            thickness = 1.dp,
                            color = Color(0xFFF2F4F7)
                        )

                        // Preço + Quantidade
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(text = "Preço", fontSize = 10.sp, color = Color.Gray)
                                when {
                                    preco > 0.0 -> Text(
                                        text = formatCacheCurrency(preco),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.Black
                                    )
                                    !temPrecoCarregado -> Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.5.dp, color = Color(0xFF027DB8))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Carregando...", fontSize = 11.sp, color = Color.Gray)
                                    }
                                    // Sem preço (inclusive transferência): mostra zerado (R$ 0,00),
                                    // sem mensagem de "sem dados", e permite adicionar o produto.
                                    else -> Text(
                                        text = formatCacheCurrency(0.0),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.Red
                                    )
                                }
                            }

                            Text(
                                text = quantidadeExibida,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF212121),
                                modifier = Modifier
                                    .background(Color(0xFF525252).copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Dialog de estoques por loja
            if (showEstoqueDialog) {
                AlertDialog(
                    onDismissRequest = { showEstoqueDialog = false },
                    containerColor = Color.White,
                    tonalElevation = 0.dp,
                    text = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth().background(Color(0xFF027DB8)).padding(8.dp)) {
                                Text("Código: ${produto.proCodi}", color = Color.White, fontSize = 14.sp)
                                Text("Produto: ${produtoAtualizado.proDesc ?: ""}", color = Color.White, fontSize = 14.sp)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth().background(Color(0xFF027DB8)).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Localização", color = Color.White, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 14.sp)
                                Box(Modifier.width(1.dp).height(20.dp).background(Color.White))
                                Text("Estoque", color = Color.White, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 14.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            when {
                                isLoadingEstoques -> Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color(0xFF027DB8), strokeWidth = 2.dp)
                                }
                                estoquesDetalhados.isNotEmpty() -> {
                                    estoquesDetalhados.forEachIndexed { index, estoqueAny ->
                                        val estoqueItem = estoqueAny as com.example.pondovenda.model.EstoqueSeparadoItem
                                        val bg = if (index % 2 == 0) Color(0xFFC0E0FF) else Color.White
                                        Row(modifier = Modifier.fillMaxWidth().background(bg).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(estoqueItem.LOC_CODI.trim(), modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 14.sp)
                                            Box(Modifier.width(1.dp).height(20.dp).background(Color.Gray))
                                            val proFracaoDialog = produtoAtualizado.proFracao?.trim()?.uppercase()
                                            val estoqueDialogFormatado = when {
                                                proFracaoDialog == "S" && estoqueItem.EST_QUAN > 0 -> formatCatalogNumber(estoqueItem.EST_QUAN, 3)
                                                estoqueItem.EST_QUAN > 0 -> formatCatalogNumber(estoqueItem.EST_QUAN, 0)
                                                else -> "0"
                                            }
                                            Text(estoqueDialogFormatado, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 14.sp, color = if (estoqueItem.EST_QUAN > 0) Color.Black else Color.Red)
                                        }
                                    }
                                }
                                else -> Text("Sem dados de estoque.", modifier = Modifier.fillMaxWidth().padding(8.dp), textAlign = TextAlign.Center, color = Color.Gray, fontSize = 14.sp)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showEstoqueDialog = false }) {
                            Text("Fechar", color = Color(0xFF027DB8), fontSize = 14.sp)
                        }
                    }
                )
            }
        }
    }



    @Composable
    fun ProdutoSearchBar(
        query: String,
        onQueryChange: (String) -> Unit,
        onScanClick: () -> Unit,
        modifier: Modifier = Modifier,
        isSearchingPrice: Boolean = false
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = modifier
                .background(Color.White, shape = RoundedCornerShape(50.dp)),
            leadingIcon = {
                if (isSearchingPrice)
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF027DB8)
                    )
                else
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Buscar",
                        tint = Color.Gray
                    )
            },
            trailingIcon = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    if (query.isNotBlank()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Limpar",
                                tint = Color(0xFF757575),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = onScanClick) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "Ler código",
                            tint = Color.Black
                        )
                    }
                }
            },
            placeholder = {
                Text(
                    if (isSearchingPrice) "Buscando preço..." else "Pesquisar...",
                    color = Color.Gray,
                    fontSize = 14.sp
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFF027DB8),
                unfocusedBorderColor = Color(0xFFB0BEC5),
                focusedLeadingIconColor = Color(0xFF027DB8),
                unfocusedLeadingIconColor = Color(0xFF90A4AE),
                focusedTrailingIconColor = Color(0xFF027DB8),
                unfocusedTrailingIconColor = Color(0xFF90A4AE),
                focusedTextColor = Color.Black,
                unfocusedTextColor = Color.Black,
                cursorColor = Color(0xFF027DB8)
            ),
            singleLine = true,
            shape = RoundedCornerShape(50.dp),
            textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
        )
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun FilterDialog(
        selectedFilter: String,
        filterOptions: List<String>,
        onFilterSelected: (String) -> Unit,
        onDismiss: () -> Unit,
        onApply: () -> Unit
    ) {
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = Modifier.widthIn(max = 300.dp).wrapContentWidth().shadow(16.dp, RoundedCornerShape(20.dp)).background(Color.White, RoundedCornerShape(20.dp)),
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(shape = RoundedCornerShape(20.dp), color = Color.White, tonalElevation = 8.dp) {
                Column(modifier = Modifier.padding(24.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(imageVector = Icons.Default.FilterList, contentDescription = null, tint = Color(0xFF027DB8), modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("FILTRO", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color(0xFF027DB8), letterSpacing = 1.5.sp)
                    Text("Selecionar tipo", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF212121), modifier = Modifier.padding(top = 4.dp, bottom = 24.dp))
                    filterOptions.forEach { option ->
                        val isSelected = selectedFilter == option
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onFilterSelected(option) }
                                .padding(vertical = 6.dp)
                                .background(color = if (isSelected) Color(0xFFE3F2FD) else Color(0xFFF5F5F5), shape = RoundedCornerShape(12.dp))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(selectedColor = Color(0xFF027DB8), unselectedColor = Color(0xFF757575)),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(text = option, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = if (isSelected) Color(0xFF027DB8) else Color(0xFF424242))
                        }
                    }
                    Spacer(modifier = Modifier.height(28.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF757575)), shape = RoundedCornerShape(12.dp)) {
                            Text("Cancelar", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(onClick = onApply, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF027DB8), contentColor = Color.White), shape = RoundedCornerShape(12.dp), elevation = ButtonDefaults.buttonElevation(4.dp)) {
                            Text("Aplicar", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
    @Composable
    fun BottomSheetProdutos(
        selectedProducts: List<ProdutoSelecionado>,
        onDismiss: () -> Unit,
        onRemoveProduto: (ProdutoSelecionado) -> Unit,
        onEditarProduto: ((ProdutoSelecionado) -> Unit)? = null,
        coroutineScope: CoroutineScope,
        cadastroProdutoViewModel: CadastroProdutoViewModel,
        platform: OrderPlatform,
        onCarrinhoEsvaziado: (() -> Unit)? = null,
        locNomeFantasia: String = "",
        userName: String = "",
        tipoVenda: String = "",
        venCodi: String = "",
        clienteNome: String = "",
        dataPedido: String = "",
        codigoPedido: String = "",
        telefoneCliente: String = "",
        cpfOuCnpj: String = "",
    ) {
        val tipoVendaLabel = when (tipoVenda) {
            "0" -> "Orçamento"
            "1" -> "Faturamento"
            "2" -> "Venda PDV"
            else -> tipoVenda
        }

        
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .imePadding()
            ) {
                // ====================== HEADER FIXO ======================
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF027DB8)
                    ) {
                        Text(
                            text = tipoVendaLabel,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (locNomeFantasia.isNotBlank()) {
                    Text(
                        text = locNomeFantasia.uppercase(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF212121),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "FONE: ${telefoneCliente.ifBlank { "-" }}",
                        fontSize = 12.sp,
                        color = Color(0xFF424242)
                    )
                    if (codigoPedido.isNotBlank()) {
                        Text(
                            text = "PEDIDOº ${codigoPedido.padStart(9, '0')}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF027DB8)
                        )
                    }
                }

                if (cpfOuCnpj.isNotBlank() && cpfOuCnpj != "-" || clienteNome.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (cpfOuCnpj.isNotBlank() && cpfOuCnpj != "-") {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFF027DB8).copy(alpha = 0.08f)
                            ) {
                                Text(
                                    text = "CLIE: $cpfOuCnpj",
                                    fontSize = 11.sp,
                                    color = Color(0xFF027DB8),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (clienteNome.isNotBlank()) {
                            Text(
                                text = clienteNome,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF212121),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (venCodi.isNotBlank()) {
                            Text("Vend: $venCodi", fontSize = 12.sp, color = Color(0xFF424242))
                        }
                        if (userName.isNotBlank()) {
                            Text(userName, fontSize = 12.sp, color = Color(0xFF424242))
                        }
                    }
                    if (dataPedido.isNotBlank()) {
                        Text(dataPedido, fontSize = 12.sp, color = Color(0xFF424242))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(thickness = 1.dp, color = Color(0xFFE0E0E0))
                Spacer(modifier = Modifier.height(8.dp))

                // ====================== CONTEÚDO SCROLLABLE ======================
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(bottom = 20.dp)
                    ) {
                        stickyHeader {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFFF5F5F5))
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "COD/EAN/REF",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF757575),
                                        modifier = Modifier.weight(1.5f)
                                    )
                                    Text(
                                        "DESCRIÇÃO",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF757575),
                                        modifier = Modifier.weight(2f)
                                    )
                                }

                                // ✅ Cabeçalho ajustado com weights iguais às linhas
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFFF5F5F5))
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    listOf("QTD", "UND", "VL UNIT", "DES%", "DESC R$", "VL TOTAL")
                                        .zip(listOf(0.8f, 0.8f, 1.2f, 0.8f, 1.2f, 1.4f))
                                        .forEachIndexed { index, (header, weight) ->
                                            Text(
                                                text = header,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF757575),
                                                modifier = Modifier.weight(weight),
                                                textAlign = if (index >= 2) TextAlign.End else TextAlign.Start
                                            )
                                        }
                                }

                                HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFBDBDBD))
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }

                        if (selectedProducts.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.Default.ShoppingCart,
                                            contentDescription = null,
                                            tint = Color(0xFFBDBDBD),
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            "Nenhum produto selecionado",
                                            color = Color(0xFF757575),
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                            }
                        } else {
                            items(
                                selectedProducts,
                                key = { it.proCodi + (it.corCodi ?: "") + (it.tamCodi ?: "") }
                            ) { produto ->
                                val precoDouble = produto.prodPreco?.replace(",", ".")?.toDoubleOrNull() ?: 0.0

                                val desc = cadastroProdutoViewModel.calcularDesconto(
                                    precoUnitario  = precoDouble,
                                    quantidade     = produto.quantidade,
                                    descontoOriginal = produto.descontoValor,
                                    descontoTipo   = produto.descontoTipo
                                )

                                val subtotal      = desc.valorLiquido
                                val descontoReais = desc.descontoValorReais
                                val percExibido   = desc.descontoPercentual

                                val ehFracionado = produto.proFracao?.trim()?.uppercase() == "S"
                                val qtdFormatada = if (!ehFracionado || produto.quantidade % 1 == 0.0)
                                    produto.quantidade.toLong().toString()
                                else
                                    formatOrderNumberPt(3, produto.quantidade)
                                        .removeSuffix("0").removeSuffix(",")

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 1.dp)
                                ) {
                                    // COD + DESCRIÇÃO
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = produto.refeProduto?.takeIf { it.isNotBlank() } ?: produto.proCodi ?: "-",
                                            fontSize = 13.sp,
                                            color = Color(0xFF757575),
                                            modifier = Modifier.weight(1.5f)
                                        )
                                        Text(
                                            text = produto.proDesc ?: "(sem nome)",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF212121),
                                            modifier = Modifier.weight(2f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(1.dp))

                                    // QTD | UND | VL UNIT | DES% | DESC R$ | VL TOTAL
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = qtdFormatada,
                                            fontSize = 11.sp,
                                            color = Color(0xFF212121),
                                            modifier = Modifier.weight(0.8f),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = produto.proVdtp ?: "-",
                                            fontSize = 11.sp,
                                            color = Color(0xFF212121),
                                            modifier = Modifier.weight(0.8f),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = formatCacheCurrency(precoDouble),
                                            fontSize = 11.sp,
                                            color = Color(0xFF212121),
                                            modifier = Modifier.weight(1.2f),
                                            textAlign = TextAlign.End,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = if (percExibido > 0) "${formatDefaultNumber(percExibido, 1)}%" else "0%",
                                            fontSize = 11.sp,
                                            color = if (percExibido > 0) Color(0xFFE53935) else Color(0xFF757575),
                                            modifier = Modifier.weight(0.8f),
                                            textAlign = TextAlign.End,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = formatCacheCurrency(descontoReais),
                                            fontSize = 11.sp,
                                            color = if (descontoReais > 0) Color(0xFFE53935) else Color(0xFF757575),
                                            modifier = Modifier.weight(1.2f),
                                            textAlign = TextAlign.End,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = formatCacheCurrency(subtotal),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF2E7D32),
                                            modifier = Modifier.weight(1.4f),
                                            textAlign = TextAlign.End,
                                            maxLines = 1,
                                            overflow = TextOverflow.Visible
                                        )
                                    }
                                    // COR e TAMANHO
                                    val corExibida = produto.corDesr?.takeIf { it.isNotBlank() }
                                    val tamExibido = produto.tamDesr?.takeIf { it.isNotBlank() }
                                    if (corExibida != null || tamExibido != null) {
                                        Spacer(modifier = Modifier.height(1.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Start,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            corExibida?.let {
                                                Text("COR: $it", fontSize = 12.sp, color = Color(0xFF757575), modifier = Modifier.padding(end = 12.dp))
                                            }
                                            tamExibido?.let {
                                                Text("TAM: $it", fontSize = 12.sp, color = Color(0xFF757575))
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (onEditarProduto != null) {
                                            TextButton(
                                                onClick = { onDismiss(); onEditarProduto(produto) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp)
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "Editar", tint = Color(0xFF027DB8), modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Editar", fontSize = 12.sp, color = Color(0xFF027DB8))
                                            }
                                        }

                                        TextButton(
                                            onClick = {
                                                coroutineScope.launch {
                                                    try {
                                                        cadastroProdutoViewModel.cancelarReservasEstoque(listOf(produto))
                                                        val resultado = cadastroProdutoViewModel.deletarItemDoPedido(produto.proCodi)
                                                        withContext(Dispatchers.Main) {
                                                            if (resultado.isSuccess) {
                                                                platform.message("✅ ${produto.proDesc} removido", long = false)
                                                                if (cadastroProdutoViewModel.produtosSelecionados.value.isEmpty()) {
                                                                    onCarrinhoEsvaziado?.invoke()
                                                                }
                                                            } else {
                                                                platform.message("❌ Erro: ${resultado.exceptionOrNull()?.message}", long = true)
                                                            }
                                                        }
                                                    } catch (e: Exception) {
                                                        withContext(Dispatchers.Main) {
                                                            platform.message("❌ Erro: ${e.message}", long = true)
                                                        }
                                                    }
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remover", tint = Color(0xFFE53935), modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Remover", fontSize = 12.sp, color = Color(0xFFE53935))
                                        }
                                    }

                                    HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFEEEEEE))
                                }
                            }
                        }
                    }
                }

                // ====================== FOOTER FIXO (TOTAIS) ======================
                if (selectedProducts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(thickness = 1.dp, color = Color(0xFFE0E0E0))
                    Spacer(modifier = Modifier.height(12.dp))

                    val (valorBruto, valorDesconto, valorTotal) =
                        cadastroProdutoViewModel.calcularTotaisPedido(selectedProducts)
                    val totalItens = selectedProducts.sumOf { it.quantidade }
                    val pesoTotal = selectedProducts.sumOf { (it.matPeso ?: 0.0) * it.quantidade }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (selectedProducts.size == 1) "ITEM:" else "ITENS:",
                                fontSize = 14.sp,
                                color = Color(0xFF424242)
                            )
                            Text(
                                text = "${selectedProducts.size}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF424242)
                            )
                        }
                        Text(
                            text = "QUANT: ${formatOrderInteger(totalItens)}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF424242)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Peso:", fontSize = 14.sp, color = Color(0xFF424242))
                        Text(
                            text = if (pesoTotal == 0.0) "0"
                            else if (pesoTotal % 1 == 0.0) pesoTotal.toLong().toString()
                            else formatOrderNumberPt(3, pesoTotal).trimEnd('0').trimEnd(','),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF424242)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("VR. Produto:", fontSize = 14.sp, color = Color(0xFF424242))
                        Text(
                            text = formatCacheCurrency(valorBruto),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF424242)
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "VR. Desconto:",
                            fontSize = 14.sp,
                            color = if (valorDesconto > 0) Color(0xFFE53935) else Color(0xFF424242)
                        )
                        Text(
                            text = if (valorDesconto > 0) "- ${formatCacheCurrency(valorDesconto)}"
                            else formatCacheCurrency(0.0),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (valorDesconto > 0) Color(0xFFE53935) else Color(0xFF424242)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "VALOR TOTAL:",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF212121)
                        )
                        Text(
                            formatCacheCurrency(valorTotal),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E7D32),
                            maxLines = 1,
                            overflow = TextOverflow.Visible // ✅ nunca corta o valor total
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

package com.example.pondovenda.screen

import com.example.pondovenda.shared.order.OrderNavigation
import com.example.pondovenda.shared.order.OrderPlatform
import com.example.pondovenda.shared.platform.*
import com.example.pondovenda.shared.platform.CacheLog as Log
import com.example.pondovenda.shared.ui.CatalogPullRefresh
import com.example.pondovenda.shared.ui.decodeCatalogImage
import com.example.pondovenda.shared.ui.formatCatalogNumber
import com.example.pondovenda.shared.ui.formatDefaultNumber
import org.jetbrains.compose.ui.tooling.preview.Preview



import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties

import com.example.pondovenda.model.ClienteSelecionado
import com.example.pondovenda.model.LocalizationUser
import com.example.pondovenda.model.NaturezaOperacao
import com.example.pondovenda.model.ProdutoSelecionado
import com.example.pondovenda.viewmodel.CadastroProdutoViewModel
import com.example.pondovenda.AppDatabase.Preco
import com.example.pondovenda.AppDatabase.TabelaPreco
import com.example.pondovenda.CacheManager
import com.example.pondovenda.model.PedidoHistoricoComItens
import kotlinx.coroutines.Dispatchers

import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement




private const val MENSAGEM_ORIGEM_SEM_TABELA_TRANSFERENCIA =
    "A localização de origem não possui tabela de preço de transferência configurada (LOC_TABPRECTRANSF)."


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaAdicionarProduto(
    navController: OrderNavigation,
    platform: OrderPlatform,
    cadastroProdutoViewModel: CadastroProdutoViewModel
) {
    val locCodi by cadastroProdutoViewModel.locCodi.collectAsState()
    val clienteTemporario by cadastroProdutoViewModel.clienteTemporario.collectAsState()
    val isClienteTemporarioLocked by cadastroProdutoViewModel.isClienteTemporarioLocked.collectAsState()
    val selectedProducts by cadastroProdutoViewModel.produtosSelecionados.collectAsState()
    val mensagemErro by cadastroProdutoViewModel.mensagemErro.collectAsState()
    val tabelaPrecoSelecionada by cadastroProdutoViewModel.tabelaPrecoSelecionada.collectAsState()
    val tipoVendaSelecionado by cadastroProdutoViewModel.tipoVendaSelecionadoTexto.collectAsState()
    val tipoVendaSelecionadoCodigo by cadastroProdutoViewModel.tipoVendaSelecionado.collectAsState()
    val naturezasOperacaoDisponiveis by cadastroProdutoViewModel.naturezasFiltradas.collectAsState()
    val naturezaOperacaoSelecionada by cadastroProdutoViewModel.naturezaOperacaoSelecionada.collectAsState()
    val localizacaoOrigemSelecionada by cadastroProdutoViewModel.localizacaoOrigemSelecionada.collectAsState()
    val localizacoesDestinoDisponiveis by cadastroProdutoViewModel.localizacoesDestinoFiltradas.collectAsState()
    val localizacaoDestinoSelecionada by cadastroProdutoViewModel.localizacaoDestinoSelecionada.collectAsState()
    val clienteSemLocalizacaoDestino by cadastroProdutoViewModel.clienteSemLocalizacaoDestino.collectAsState()
    val clienteTemDestinoTransferencia by cadastroProdutoViewModel.clienteTemDestinoTransferencia.collectAsState()
    val isRestaurando by cadastroProdutoViewModel.isRestaurandoPendente.collectAsState()
    val locUF by cadastroProdutoViewModel.locUF.collectAsState()
    val tabelaPreco by cadastroProdutoViewModel.tabelaPreco.collectAsState()
    val tabelaPrecoTransferenciaSelecionada by cadastroProdutoViewModel.tabelaPrecoTransferenciaSelecionada.collectAsState()
    val isTabelaPrecoEnabled by cadastroProdutoViewModel.isTabelaPrecoEnabled.collectAsState()
    val parPrecoQt by cadastroProdutoViewModel.parPrecoQt.collectAsState()
    val precos by cadastroProdutoViewModel.precos.collectAsState()
    val isLoadingPrecos by cadastroProdutoViewModel.isLoadingPrecos.collectAsState()

    val context = platform.context
    val today = remember { orderDateBr() }
    val nowTime = remember { orderTime().take(5) }
    var dataSelecionada by rememberSaveable {
        mutableStateOf(today)
    }
    var showBottomSheet by rememberSaveable { mutableStateOf(false) }
    var descontoPercentual by rememberSaveable { mutableStateOf(0.0) }
    var observacoes by rememberSaveable { mutableStateOf("") }

    val nomeClienteDiversosEditado by cadastroProdutoViewModel.nomeClienteDiversosEditado.collectAsState()
    var nomeClienteDiversos by rememberSaveable {
        mutableStateOf(nomeClienteDiversosEditado ?: clienteTemporario?.nome ?: "")
    }

    val coroutineScope = rememberCoroutineScope()
    val tipoVendaFromAPI = remember {
        context.preferences("user_data")
            .getString("tipo_venda", "").orEmpty()
    }
    val parametroValidFromAPI = remember {
        context.preferences("user_data")
            .getString("parametro_valid", "") ?: ""
    }
    val snackbarHostState = remember { SnackbarHostState() }
            val canChangeConfig = selectedProducts.isEmpty()
    val tipoVendaCodigoParaRegra = tipoVendaSelecionadoCodigo ?: tipoVendaSelecionado.toIntOrNull()
    val tiposNaturezaDisponiveis = remember(tipoVendaCodigoParaRegra, clienteTemDestinoTransferencia) {
        if (tipoVendaCodigoParaRegra in listOf(0, 1)) {
            // Sem localização de destino vinculada ao cliente, a transferência nunca poderia ser
            // concluída — nem oferece a opção; o tipo de operação vai direto para Saída.
            if (clienteTemDestinoTransferencia) listOf(2, 4) else listOf(2)
        } else {
            emptyList()
        }
    }
    var nopEstqSelecionado by rememberSaveable { mutableStateOf<Int?>(null) }
    var mostrarDialogTipoNatureza by rememberSaveable { mutableStateOf(false) }
    val naturezasDoTipoSelecionado = remember(
        naturezasOperacaoDisponiveis,
        nopEstqSelecionado
    ) {
        // Saída e Transferência usam a MESMA lista já filtrada por UF/CFOP (naturezasFiltradas):
        // só aparece CFOP 5 (dentro do estado) OU CFOP 6 (fora), conforme a UF do cliente.
        nopEstqSelecionado?.let { selecionado ->
            naturezasOperacaoDisponiveis.filter { it.nopEstq == selecionado }
        }.orEmpty()
    }
    // Verdadeiro assim que o usuário escolhe "Transferência" no seletor de tipo, mesmo antes
    // de escolher a natureza específica (naturezaOperacaoSelecionada só é preenchida depois).
    // Usar os dois (OR) fecha a brecha de exibir/exigir Tabela de Preço durante esse intervalo.
    val isTransferenciaSelecionada =
        nopEstqSelecionado == 4 || naturezaOperacaoSelecionada?.nopEstq == 4
    val transferenciaSemDestino =
        isTransferenciaSelecionada && localizacaoDestinoSelecionada == null
    val naturezaDerivavel = naturezaOperacaoSelecionada?.nopEstq?.let { it in tiposNaturezaDisponiveis } ?: false

    val tipoVendaPendente = tipoVendaCodigoParaRegra == null
    val naturezaObrigatoriaPendente =
        (tipoVendaCodigoParaRegra in listOf(0, 1) &&
                ((nopEstqSelecionado == null && !naturezaDerivavel) || naturezaOperacaoSelecionada == null)) ||
                transferenciaSemDestino
    // Mesma regra da Natureza de Operação: fora da transferência (lá a tabela é automática
    // pela origem), se o campo está habilitado o usuário precisa escolher uma tabela.
    val tabelaPrecoObrigatoriaPendente =
        !isTransferenciaSelecionada &&
                isTabelaPrecoEnabled &&
                tabelaPrecoSelecionada == null
    val pedidoConfiguracaoPendente =
        tipoVendaPendente || naturezaObrigatoriaPendente || tabelaPrecoObrigatoriaPendente
    // Documento 20.3, item 2: na transferência de saída a localização de destino é obrigatória
    // para prosseguir. A mensagem de destino tem prioridade sobre a de natureza/tabela.
    val mensagemPedidoPendente =
        if (tipoVendaPendente)
            "Selecione o Tipo de Venda antes de adicionar produtos."
        else if (transferenciaSemDestino && clienteSemLocalizacaoDestino)
            "O cliente selecionado não possui localização de destino vinculada para transferência."
        else if (transferenciaSemDestino && clienteTemporario != null)
            "Carregando a localização de destino do cliente..."
        else if (transferenciaSemDestino)
            "Selecione um cliente para definir a localização de destino da transferência."
        else if (naturezaObrigatoriaPendente)
            "Natureza de Operação é obrigatória para o tipo de venda selecionado."
        else
            "Selecione a Tabela de Preço para o tipo de venda selecionado."
    // O dropdown já vem pré-filtrado por UF/CFOP (naturezasFiltradas); a finalização revalida.
    val mensagemValidacaoCliente = remember(clienteTemporario, parametroValidFromAPI) {
        if (clienteTemporario?.codigo == "000000") {
            if (isClienteTemporarioLocked) "Cliente validado - Nome personalizável"
            else "Cliente não válido para este usuário"
        } else ""
    }

    // Verifica pedido pendente ao entrar na tela


    var mostrarDialogPendente by remember { mutableStateOf(false) }
    var fontePendente by remember { mutableStateOf("") }
    var mostrarDialogListaPendentes by remember { mutableStateOf(false) }
    var isCarregandoPendentes by remember { mutableStateOf(false) }
    var listaPedidosPendentes by remember {
        mutableStateOf<List<com.example.pondovenda.model.PedidoResponse>>(
            emptyList()
        )
    }

    val venCodi = remember {
        context.preferences("user_data")
            .getString("ven_codi", "") ?: ""
    }

    // Adicione junto com as outras variáveis remember no início do composable
    val locNomeFantasia = remember {
        context.preferences("user_data")
            .getString("loc_nome_fantasia", "") ?: ""
    }
    val userName = remember {
        context.preferences("user_data")
            .getString("nome", "") ?: ""
    }

    var emailCliente by rememberSaveable { mutableStateOf("") }
    var telefoneCliente by rememberSaveable { mutableStateOf("") }


    val empCodi = remember {
        context.preferences("user_data")
            .getString("emp_codi", "") ?: ""
    }
    val cxaCodi = remember {
        context.preferences("user_data")
            .getString("cxa_codi", "") ?: ""
    }

    var mostrarDialogCaixaFechado by remember { mutableStateOf(false) }

    //vall de do caixa aberto e fechado
    val caixaAberto by cadastroProdutoViewModel.caixaAberto.collectAsState()
    val caixaFechada = tipoVendaSelecionado == "2" && caixaAberto != true
    val codigoCliente = clienteTemporario?.codigoCliente ?: "-"

    var mensagemCaixaFechado by remember { mutableStateOf<String?>(null) }
    var verificacaoPendentesConcluida by remember { mutableStateOf(false) }
    var mensagemDialogoTransferencia by rememberSaveable { mutableStateOf<String?>(null) }

    val observacaoPadrao by cadastroProdutoViewModel.observacaoPadrao.collectAsState()
    val observacoesPedido by cadastroProdutoViewModel.observacoesPedido.collectAsState()




    LaunchedEffect(Unit) {
        cadastroProdutoViewModel.verificarCaixaAberto()
        cadastroProdutoViewModel.carregarTiposPreco()
        cadastroProdutoViewModel.carregarParametroPreco()
        cadastroProdutoViewModel.buscarObservacaoPadrao()
        cadastroProdutoViewModel.buscarNaturezasOperacao()
        cadastroProdutoViewModel.buscarLocalizacoesDestino()
    }


    LaunchedEffect(parPrecoQt) {
        if (parPrecoQt != null) {
            Log.d("TelaAdicionarProduto", "parPrecoQt carregado: $parPrecoQt")
        }
    }

    LaunchedEffect(tipoVendaCodigoParaRegra, tiposNaturezaDisponiveis) {
        Log.d(
            "NATUREZA_VALIDACAO",
            "efeito tiposNaturezaDisponiveis: tipoVendaCodigoParaRegra=$tipoVendaCodigoParaRegra " +
                "tiposNaturezaDisponiveis=$tiposNaturezaDisponiveis nopEstqSelecionadoAtual=$nopEstqSelecionado"
        )
        if (tipoVendaCodigoParaRegra !in listOf(0, 1)) {
            Log.d("NATUREZA_VALIDACAO", "efeito tiposNaturezaDisponiveis: tipoVenda fora de [0,1] → zerando")
            nopEstqSelecionado = null
            cadastroProdutoViewModel.setNaturezaOperacaoSelecionada(null)
            return@LaunchedEffect
        }

        when {
            tiposNaturezaDisponiveis.size == 1 -> {
                Log.d("NATUREZA_VALIDACAO", "efeito tiposNaturezaDisponiveis: único tipo disponível → nopEstqSelecionado=${tiposNaturezaDisponiveis.first()}")
                nopEstqSelecionado = tiposNaturezaDisponiveis.first()
            }
            nopEstqSelecionado !in tiposNaturezaDisponiveis -> {
                // Pedido pendente restaurado: a natureza já vem selecionada no ViewModel,
                // mas o nopEstqSelecionado (estado da tela) nasce nulo. Deriva o tipo de
                // operação dela em vez de apagá-la — com produtos no pedido a config fica
                // travada e o usuário não conseguiria re-selecionar.
                val nopEstqRestaurado = naturezaOperacaoSelecionada?.nopEstq
                if (nopEstqRestaurado in tiposNaturezaDisponiveis) {
                    Log.d("NATUREZA_VALIDACAO", "efeito tiposNaturezaDisponiveis: derivando de naturezaRestaurada=$nopEstqRestaurado")
                    nopEstqSelecionado = nopEstqRestaurado
                } else {
                    Log.d("NATUREZA_VALIDACAO", "efeito tiposNaturezaDisponiveis: nopEstqRestaurado=$nopEstqRestaurado NÃO está em $tiposNaturezaDisponiveis → zerando tudo")
                    nopEstqSelecionado = null
                    cadastroProdutoViewModel.setNaturezaOperacaoSelecionada(null)
                }
            }
        }
    }

    LaunchedEffect(tipoVendaCodigoParaRegra, tiposNaturezaDisponiveis, nopEstqSelecionado, canChangeConfig) {
        if (
            tipoVendaCodigoParaRegra in listOf(0, 1) &&
            canChangeConfig &&
            tiposNaturezaDisponiveis.size > 1 &&
            nopEstqSelecionado == null
        ) {
            mostrarDialogTipoNatureza = true
        }
    }

    LaunchedEffect(nopEstqSelecionado, naturezaOperacaoSelecionada) {
        val selecionada = naturezaOperacaoSelecionada
        val tipoNatureza = nopEstqSelecionado
        Log.d(
            "NATUREZA_VALIDACAO",
            "derivação nopEstqSelecionado=$tipoNatureza naturezaSelecionada=${selecionada?.codigo}/${selecionada?.nopEstq} " +
                "tiposDisponiveis=$tiposNaturezaDisponiveis clienteTemDestinoTransferencia=$clienteTemDestinoTransferencia"
        )
        if (selecionada != null && tipoNatureza != null && selecionada.nopEstq != tipoNatureza) {
            Log.d("NATUREZA_VALIDACAO", "zerando natureza: nopEstq da tela ($tipoNatureza) != nopEstq da natureza (${selecionada.nopEstq})")
            cadastroProdutoViewModel.setNaturezaOperacaoSelecionada(null)
        }
        // Restore assíncrono de pendente: a natureza chega depois da composição com o
        // tipo de operação da tela ainda nulo — deriva dele para não bloquear o avanço.
        if (selecionada != null && tipoNatureza == null &&
            selecionada.nopEstq in tiposNaturezaDisponiveis
        ) {
            Log.d("NATUREZA_VALIDACAO", "derivando nopEstqSelecionado=${selecionada.nopEstq} a partir da natureza restaurada")
            nopEstqSelecionado = selecionada.nopEstq
        } else if (selecionada != null && tipoNatureza == null) {
            Log.d("NATUREZA_VALIDACAO", "⚠️ natureza restaurada (nopEstq=${selecionada.nopEstq}) NÃO está em tiposDisponiveis=$tiposNaturezaDisponiveis — fica bloqueada")
        }
    }

    // Observa retorno de produtos selecionados de outras telas
    LaunchedEffect(navController) {
        navController.currentBackStackEntry?.savedStateHandle
            ?.getStateFlow<List<ProdutoSelecionado>?>("produtosSelecionados", null)
            ?.collect { produtos ->
                if (produtos != null && produtos.isNotEmpty()) {
                    Log.d("TELA_ADICIONAR_FRACAO", "📦 Produtos recebidos: ${produtos.size}")
                    cadastroProdutoViewModel.setProdutosSelecionados(produtos)
                    navController.currentBackStackEntry?.savedStateHandle
                        ?.set<List<ProdutoSelecionado>>("produtosSelecionados", null)
                }
            }
    }

    // Observa retorno de cliente selecionado
    LaunchedEffect(navController) {
        navController.currentBackStackEntry?.savedStateHandle
            ?.getStateFlow<ClienteSelecionado?>("clienteSelecionado", null)
            ?.collect { cliente ->
                if (cliente != null) {
                    Log.d(
                        "TELA_ADICIONAR_PRODUTO",
                        "Cliente recebido: ${cliente.nome} | Email: ${cliente.email} | Tel: ${cliente.telefone}"
                    )

                    cadastroProdutoViewModel.setClienteTemporario(cliente)

                    // Atualiza nome (já existia)
                    nomeClienteDiversos = cliente.nome ?: cliente.cliNome ?: ""

                    // === NOVO: Atualiza email e telefone ===
                    emailCliente = cliente.email?.trim() ?: ""
                    telefoneCliente = cliente.telefone?.trim() ?: ""

                    // Remove do savedStateHandle para evitar duplicação
                    navController.currentBackStackEntry?.savedStateHandle
                        ?.set<ClienteSelecionado>("clienteSelecionado", null)
                }
            }
    }

    // O ViewModel já zera Natureza/Destino/Tabela de Preço quando o cliente muda
    // (setClienteTemporario); nopEstqSelecionado é estado local da tela e precisa
    // ser zerado aqui também, senão o "Tipo de Operação" continua marcado com o
    // valor do cliente anterior (ex.: Transferência) mesmo após o reset.
    LaunchedEffect(clienteTemporario?.codigoCliente) {
        Log.d("NATUREZA_VALIDACAO", "cliente mudou (codigoCliente='${clienteTemporario?.codigoCliente}') -> isRestaurando=$isRestaurando")
        // Se estamos no meio de restaurar um pedido pendente, não limpar o estado local
        // de tipo de operação: a restauração cuidará de derivar/ajustar nopEstqSelecionado.
        if (isRestaurando) {
            Log.d("NATUREZA_VALIDACAO", "Ignorando limpeza de nopEstqSelecionado durante restauração de pendente")
            return@LaunchedEffect
        }
        Log.d("NATUREZA_VALIDACAO", "cliente mudou -> zerando nopEstqSelecionado")
        nopEstqSelecionado = null
    }

    // Mostra snackbar de erro quando houver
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

    // Limpa estado após envio bem-sucedido vindo de outra tela
    LaunchedEffect(navController.currentBackStackEntry) {
        val fromScreen =
            navController.previousBackStackEntry?.savedStateHandle?.get<String>("fromScreen")
        val pedidoEnviado =
            navController.previousBackStackEntry?.savedStateHandle?.get<Boolean>("pedidoEnviado")
                ?: false
        if (fromScreen == "TelaAdicionarProduto" && pedidoEnviado) {
            cadastroProdutoViewModel.limparParaNovoPedido()
            navController.previousBackStackEntry?.savedStateHandle?.set<String>("fromScreen", null)
            navController.previousBackStackEntry?.savedStateHandle?.set<Boolean>("pedidoEnviado", null)
        }
    }

    // Atualiza nome editado de cliente diversos
    LaunchedEffect(nomeClienteDiversos) {
        if (nomeClienteDiversos.isNotBlank()) {
            cadastroProdutoViewModel.setNomeClienteDiversosEditado(nomeClienteDiversos)
        }
    }

    // Limpa campos quando cliente e produtos são zerados
    LaunchedEffect(clienteTemporario, selectedProducts) {
        if (clienteTemporario == null && selectedProducts.isEmpty() && tipoVendaSelecionado != "2") {
            nomeClienteDiversos = ""
            observacoes = ""
            descontoPercentual = 0.0
            dataSelecionada = orderDateBr()
        }
    }

    LaunchedEffect(observacaoPadrao, tipoVendaSelecionado) {
        if (tipoVendaSelecionado == "2") {
            if (observacoes.isBlank()) {
                observacaoPadrao?.let { obs ->
                    observacoes = obs
                }
            }
        } else {
            if (observacoes == observacaoPadrao) {
                observacoes = ""
                cadastroProdutoViewModel.setObservacoesPedido("")
            }
        }
    }

    LaunchedEffect(observacoes) {
        if (cadastroProdutoViewModel.observacoesPedido.value != observacoes) {
            cadastroProdutoViewModel.setObservacoesPedido(observacoes)
        }
    }

    LaunchedEffect(observacoesPedido) {
        if (observacoesPedido != observacoes) {
            observacoes = observacoesPedido
        }
    }





    fun podeEditarNomeCliente(): Boolean {
        val nomeEhDiversos = clienteTemporario?.nome?.trim()?.uppercase() == "CLIENTES DIVERSOS"
        val parametroValido = parametroValidFromAPI.contains("000000")
        return nomeEhDiversos && parametroValido
    }

    fun getTotalPriceForProduct(
        produto: ProdutoSelecionado,
        parPrecoQt: String?,
        precos: List<Preco>,
        locCodi: String
    ): Double {
        val precoUnitario = produto.prodPreco?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
        val quantidade = produto.quantidade
        if (parPrecoQt != "S") return precoUnitario * quantidade
        val precoPorFaixa = cadastroProdutoViewModel.getPriceForProduct(
            proCodi = produto.proCodi,
            locCodi = locCodi,
            precos = precos,
            quantidade = quantidade,
            parPrecoQt = parPrecoQt
        )
        return (precoPorFaixa.takeIf { it > 0.0 } ?: precoUnitario) * quantidade
    }

    fun getSubtotalComDesconto(
        produto: ProdutoSelecionado,
        parPrecoQt: String?,
        precos: List<Preco>,
        locCodi: String
    ): Double {
        val totalBruto = getTotalPriceForProduct(produto, parPrecoQt, precos, locCodi)
        val desconto = produto.descontoValor ?: 0.0
        val tipoDesconto = produto.descontoTipo ?: ""
        return when {
            desconto > 0 && tipoDesconto == "Percentual" -> totalBruto * (1 - desconto / 100)
            desconto > 0 -> totalBruto - desconto
            else -> totalBruto
        }
    }

    val totalOriginal = remember(selectedProducts, parPrecoQt, precos) {
        selectedProducts.sumOf { produto ->
            getTotalPriceForProduct(
                produto,
                parPrecoQt,
                precos,
                locCodi
            )
        }
    }

    val totalComDesconto = remember(totalOriginal, descontoPercentual) {
        totalOriginal * (1 - descontoPercentual / 100)
    }


// ── Verificar pendente ao abrir a tela ───────────────────────────────

    LaunchedEffect(mensagemCaixaFechado) {
        mensagemCaixaFechado?.let {
            snackbarHostState.showSnackbar(
                message = it,
                duration = SnackbarDuration.Long
            )
            mensagemCaixaFechado = null
        }
    }

    // 1. Verifica pendentes PRIMEIRO — Room local antes da API, pois um pendente
    // criado pelo auto-save de ON_STOP (app morto/fechado sem sincronizar) só existe
    // localmente até o caixa reabrir o app.
    LaunchedEffect(Unit) {
        try {
            if (CacheManager.isInitialized()) {
                val pendenteLocal = withContext(ioDispatcher) {
                    CacheManager.getPedidoPendenteByLocCodi(locCodi)
                }
                if (pendenteLocal != null) {
                    cadastroProdutoViewModel.restaurarDePendente(pendenteLocal)
                    fontePendente = "local"
                    mostrarDialogPendente = true
                    verificacaoPendentesConcluida = true
                    return@LaunchedEffect
                }
            }

            val androidId = context.deviceIdentifier() ?: run {
                verificacaoPendentesConcluida = true
                return@LaunchedEffect
            }

            val response = cadastroProdutoViewModel.apiService
                .getPedidosPorAndroid(
                    androidId = androidId,
                    situacao = 0,
                    empCodi = empCodi,
                    locCodi = locCodi,
                    cxaCodi = cxaCodi
                )

            if (response.isSuccessful && !response.body().isNullOrEmpty()) {
                val pedidoApi = response.body()!!.maxByOrNull { it.codPedido }
                if (pedidoApi != null) {
                    // ✅ Garante locCodi antes de restaurar
                    cadastroProdutoViewModel.setLocCodi(locCodi)
                    cadastroProdutoViewModel.restaurarDeRespostaApi(pedidoApi)
                    fontePendente = "api"
                    mostrarDialogPendente = true  // ← não esqueça esse
                }
            } else if (response.code() == 403) {
                Log.w("TELA_PENDENTE", "Caixa fechado, restauração ignorada")
                mensagemCaixaFechado = "⚠️ Pedido em VENDA PDV não restaurado: caixa fechado"
            }

        } catch (e: Exception) {
            Log.e("TELA_PENDENTE", "Erro ao verificar pendente na API: ${e.message}")
        } finally {
            // Só libera a verificação de caixa após pendentes concluir
            verificacaoPendentesConcluida = true
        }
    }

// 2. Verifica caixa SOMENTE após pendentes concluir e dialog de pendente fechado
    LaunchedEffect(
        verificacaoPendentesConcluida,
        mostrarDialogPendente,
        caixaAberto,
        tipoVendaSelecionado
    ) {
        if (!verificacaoPendentesConcluida) return@LaunchedEffect
        if (mostrarDialogPendente) return@LaunchedEffect // aguarda fechar dialog de pendente

        if (tipoVendaSelecionado == "2" && caixaAberto == false) {
            mostrarDialogCaixaFechado = true
        }
    }


    // ── DIALOG DE PEDIDO PENDENTE (corrigido smart cast) ────────────────────────
    if (mostrarDialogPendente) {
        val codigoPedido by cadastroProdutoViewModel.codigoPedidoAtual.collectAsState()
        val clienteNome = clienteTemporario?.nome ?: "Cliente não identificado"
        val totalItens = selectedProducts.size
        val valorTotal = selectedProducts.sumOf { produto ->
            val preco = produto.prodPreco?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
            val totalBruto = preco * produto.quantidade
            val desconto = produto.descontoValor ?: 0.0
            when (produto.descontoTipo) {
                "Percentual" -> totalBruto * (1 - desconto / 100)
                "Valor" -> totalBruto - desconto
                else -> totalBruto
            }
        }

        // ✅ Data e hora formatadas a partir do clienteTemporario.dataHora
        val dataHoraFormatada = remember(clienteTemporario?.dataHora) {
            val raw = clienteTemporario?.dataHora ?: ""
            formatOrderTimestamp(raw)
        }

        AlertDialog(
            onDismissRequest = { /* bloqueia fechar clicando fora */ },
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            ),
            containerColor = Color.White,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Restore,
                        contentDescription = null,
                        tint = Color(0xFF027DB8),
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Pedido não finalizado",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Encontramos um pedido em andamento neste aparelho:",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Pedido nº: ${codigoPedido ?: "-"}",
                                fontSize = 13.sp,
                                color = Color(0xFF424242)
                            )
                            Text(
                                text = "Cliente: $clienteNome",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF212121)
                            )
                            Text(
                                text = "Itens: $totalItens produto(s)",
                                fontSize = 13.sp,
                                color = Color(0xFF424242)
                            )
// ✅ ADICIONA AQUI
                            val tipoVendaLabel = when (clienteTemporario?.tipoVenda) {
                                "0" -> "Orçamento"
                                "1" -> "Faturamento"
                                "2" -> "Venda PDV"
                                else -> "Não informado"
                            }
                            Text(
                                text = "Tipo: $tipoVendaLabel",
                                fontSize = 13.sp,
                                color = Color(0xFF424242)
                            )
                            Text(
                                text = "Total: ${formatCacheCurrency(valorTotal)}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2E7D32)
                            )
                            // ✅ Data e hora do pedido
                            if (dataHoraFormatada.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccessTime,
                                        contentDescription = null,
                                        tint = Color.Gray,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Iniciado em: $dataHoraFormatada",
                                        fontSize = 12.sp,
                                        color = Color.Gray
                                    )
                                }
                            }
                            if (fontePendente == "api") {
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Cloud,
                                        contentDescription = null,
                                        tint = Color(0xFF1565C0),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Recuperado do servidor",
                                        fontSize = 11.sp,
                                        color = Color(0xFF1565C0)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Deseja continuar com o pedido?",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        mostrarDialogPendente = false
                        Log.d(
                            "NATUREZA_VALIDACAO",
                            "clique Continuar pedido: pedidoConfiguracaoPendente=$pedidoConfiguracaoPendente " +
                                "naturezaObrigatoriaPendente=$naturezaObrigatoriaPendente tabelaPrecoObrigatoriaPendente=$tabelaPrecoObrigatoriaPendente " +
                                "nopEstqSelecionado=$nopEstqSelecionado naturezaOperacaoSelecionada=${naturezaOperacaoSelecionada?.codigo}/${naturezaOperacaoSelecionada?.nopEstq} " +
                                "tipoVendaCodigoParaRegra=$tipoVendaCodigoParaRegra transferenciaSemDestino=$transferenciaSemDestino"
                        )
                        if (pedidoConfiguracaoPendente) {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    message = mensagemPedidoPendente,
                                    duration = SnackbarDuration.Long
                                )
                            }
                            return@Button
                        }
                        val tabelaIdx = cadastroProdutoViewModel.tabelaPrecoSelecionada.value ?: 1
                        val parPrecoQtAtual = parPrecoQt ?: ""

                        // ✅ Lê direto do .value já atualizado pelo restaurarDeRespostaApi
                        val tipoVendaDoPendente =
                            cadastroProdutoViewModel.tipoVendaSelecionadoTexto.value

                        val telefone = telefoneCliente.ifBlank { "-" }
                        val cpfCnpj = (clienteTemporario?.cpfOuCnpj?.ifBlank { "-" } ?: "-")
                            .replace("/", "|")
                        val nomeCliente = (clienteTemporario?.nome ?: "-")
                            .replace("/", "|")
                        val locNomeFantasiaSeguro = locNomeFantasia
                            .replace("/", "|")
                            .replace(" ", "_")
                        val codigoCliente =
                            (clienteTemporario?.codigoCliente?.ifBlank { "-" } ?: "-")
                                .replace("/", "|")

                        navController.navigate(
                            "selecionar_produto/$locCodi/$tabelaIdx/$parPrecoQtAtual/$tipoVendaDoPendente/$venCodi/$locNomeFantasiaSeguro/$userName/$telefone/$codigoCliente/$nomeCliente"
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF027DB8))
                ) {
                    Icon(
                        imageVector = Icons.Default.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Continuar pedido")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        mostrarDialogPendente = false
                        coroutineScope.launch {
                            try {
                                val resultado = cadastroProdutoViewModel.cancelarPedido()
                                withContext(Dispatchers.Main) {
                                    if (resultado.isSuccess) {
                                        cadastroProdutoViewModel.limparAposCancelamento()
                                        platform.message("Pedido cancelado", long = false)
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
                    }
                ) {
                    Text("Cancelar", color = Color.Red)
                }
            }
        )
    }

    // permisao de venda em pdv

    if (mostrarDialogCaixaFechado) {
        AlertDialog(
            onDismissRequest = { },
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            ),
            containerColor = Color.White,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color.Red,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Caixa Fechado",
                        fontWeight = FontWeight.Bold,
                        color = Color.Red
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "O caixa está fechado. Não é possível realizar uma Venda PDV.",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                    Text(
                        text = "Abra o caixa ou selecione outro tipo de venda.",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { mostrarDialogCaixaFechado = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF027DB8))
                ) {
                    Text("Entendido")
                }
            }
        )
    }

    if (mostrarDialogTipoNatureza) {
        TipoNaturezaOperacaoDialog(
            tiposDisponiveis = tiposNaturezaDisponiveis,
            onSelecionar = { nopEstq ->
                nopEstqSelecionado = nopEstq
                cadastroProdutoViewModel.setNaturezaOperacaoSelecionada(null)
                // Troca de TIPO (Saída/Transferência): nunca deixar uma Tabela de Preço de um
                // modo vazar pro outro — sempre volta pra "Selecione".
                cadastroProdutoViewModel.limparTabelaPrecoSelecionada()
                mostrarDialogTipoNatureza = false
                coroutineScope.launch {
                    cadastroProdutoViewModel.buscarNaturezasOperacao()
                }
            },
            onDismiss = { mostrarDialogTipoNatureza = false }
        )
    }

    fun abrirSelecaoProdutos() {
        coroutineScope.launch {
            val tipoVendaParaNavegacao = tipoVendaCodigoParaRegra
            if (tipoVendaParaNavegacao == null) {
                snackbarHostState.showSnackbar(
                    message = "Selecione o Tipo de Venda antes de adicionar produtos.",
                    duration = SnackbarDuration.Long
                )
                return@launch
            }

            if (!cadastroProdutoViewModel.validarRegrasLogisticaFaturamento()) {
                cadastroProdutoViewModel.mensagemErro.value?.let { erro ->
                    if (erro.isMensagemDialogoTransferencia()) {
                        mensagemDialogoTransferencia = erro
                    } else {
                        snackbarHostState.showSnackbar(
                            message = erro,
                            duration = SnackbarDuration.Long
                        )
                    }
                    cadastroProdutoViewModel.limparMensagens()
                }
                return@launch
            }

            val isTransferencia = naturezaOperacaoSelecionada?.nopEstq == 4
            val tabelaPrecoIndex = if (isTransferencia) {
                cadastroProdutoViewModel.tabelaPrecoTransferenciaSelecionada.value
                    ?: run {
                        mensagemDialogoTransferencia = MENSAGEM_ORIGEM_SEM_TABELA_TRANSFERENCIA
                        return@launch
                    }
            } else {
                cadastroProdutoViewModel.tabelaPrecoSelecionada.value ?: 1
            }

            if (!isTransferencia) {
                if (cadastroProdutoViewModel.precos.value.isEmpty() && !isLoadingPrecos) {
                    cadastroProdutoViewModel.loadFirstBatch(tabelaPrecoIndex)
                }

                var tentativas = 0
                while (cadastroProdutoViewModel.precos.value.isEmpty() && tentativas < 50) {
                    kotlinx.coroutines.delay(100)
                    tentativas++
                }

                val erroPrecos = cadastroProdutoViewModel.mensagemErroPrecos.value
                if (erroPrecos != null) {
                    platform.message(erroPrecos, long = false)
                    return@launch
                }

                cadastroProdutoViewModel.startBackgroundLoading(tabelaPrecoIndex)
            }

            val parPrecoQtAtual = parPrecoQt ?: ""
            val telefone = telefoneCliente.ifBlank { "-" }
            val codigoCliente =
                (clienteTemporario?.codigoCliente?.ifBlank { "-" } ?: "-").replace("/", "|")
            val nomeCliente = (clienteTemporario?.nome ?: "-").replace("/", "|")
            val locNomeFantasiaSeguro =
                locNomeFantasia.replace("/", "|").replace(" ", "_")

            navController.navigate(
                "selecionar_produto/$locCodi/$tabelaPrecoIndex/$parPrecoQtAtual/$tipoVendaParaNavegacao/$venCodi/$locNomeFantasiaSeguro/$userName/$telefone/$codigoCliente/$nomeCliente"
            ) { launchSingleTop = true; restoreState = true }
        }
    }

    mensagemDialogoTransferencia?.let { mensagem ->
        MensagemTransferenciaDialog(
            mensagem = mensagem,
            onDismiss = { mensagemDialogoTransferencia = null }
        )
    }

    // ── RESTANTE DA TELA (Scaffold, Cards, etc.) ────────────────────────────────
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },

        topBar = {

            TopAppBar(

                title = {
                    Text(
                        "Criar Pedido",
                        fontSize = 18.sp,
                        color = Color.White
                    )
                },

                navigationIcon = {

                    IconButton(
                        onClick = {
                            cadastroProdutoViewModel.clearClienteTemporario()
                            cadastroProdutoViewModel.clearProdutosSelecionados()
                            navController.popBackStack()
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

                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF027DB8)
                )
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color(0xFFF2F4F7))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── CARD CLIENTE ─────────────────────────────────
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PeopleAlt, "Cliente", tint = Color(0xFF027DB8))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Informações do Cliente",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = if (clienteTemporario != null) nomeClienteDiversos else "",
                        onValueChange = { newValue ->
                            if (podeEditarNomeCliente()) {
                                nomeClienteDiversos = newValue
                                cadastroProdutoViewModel.updateClienteTemporarioNome(newValue)
                                cadastroProdutoViewModel.setNomeClienteDiversosEditado(newValue)
                            }
                        },
                        readOnly = !podeEditarNomeCliente(),
                        label = {
                            Text(
                                if (clienteTemporario == null) "Nenhum cliente selecionado"
                                else if (podeEditarNomeCliente()) "Nome do Cliente (editável)"
                                else "Cliente Selecionado"
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (podeEditarNomeCliente()) Color(0xFF027DB8) else Color.Gray,
                            unfocusedBorderColor = if (podeEditarNomeCliente()) Color(0xFF027DB8) else Color(
                                0xFFB0BEC5
                            ),
                            focusedLabelColor = Color(0xFF027DB8),
                            unfocusedLabelColor = Color(0xFF90A4AE),
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = if (podeEditarNomeCliente()) Color.Black else Color.Gray,
                            cursorColor = Color(0xFF027DB8)
                        ),
                        placeholder = {
                            if (clienteTemporario == null) Text(
                                "Selecione um cliente primeiro",
                                color = Color.Gray
                            )
                            else if (podeEditarNomeCliente()) Text(
                                "Digite o nome do cliente",
                                color = Color.Gray
                            )
                        }
                    )
                    if (mensagemValidacaoCliente.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = mensagemValidacaoCliente,
                            color = if (podeEditarNomeCliente()) Color(0xFF4CAF50) else Color.Red,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                        if (podeEditarNomeCliente()) Text(
                            text = "Você pode editar o nome do cliente acima",
                            color = Color(0xFF2196F3),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            navController.navigate("selecionar_cliente/$locCodi") {
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        enabled = !isClienteTemporarioLocked && canChangeConfig,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isClienteTemporarioLocked || !canChangeConfig) Color.Gray else Color(
                                0xFF027DB8
                            )
                        ),
                        border = BorderStroke(
                            1.5.dp,
                            if (isClienteTemporarioLocked || !canChangeConfig) Color.Gray else Color(
                                0xFF027DB8
                            )
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            "Selecionar Cliente",
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Medium
                        )
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // ── CARD DETALHES DA VENDA ───────────────────────
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CalendarToday,
                            "Data e Configurações",
                            tint = Color(0xFF027DB8)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Detalhes da Venda", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = dataSelecionada,
                        onValueChange = {},
                        label = { Text("Data da Venda") },
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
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
                    Spacer(modifier = Modifier.height(8.dp))
                    TipoVendaDropdown(
                        onTipoVendaChange = { cadastroProdutoViewModel.setTipoVendaSelecionado(it) },
                        tipoAtual = tipoVendaSelecionado,
                        tipoVendaFromAPI = tipoVendaFromAPI,
                        cadastroProdutoViewModel = cadastroProdutoViewModel,
                        isEnabled = canChangeConfig
                    )
                    if (tipoVendaCodigoParaRegra in listOf(0, 1)) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TipoNaturezaOperacaoSelector(
                            tipoSelecionado = nopEstqSelecionado,
                            tiposDisponiveis = tiposNaturezaDisponiveis,
                            isEnabled = canChangeConfig,
                            onClick = {
                                if (tiposNaturezaDisponiveis.size > 1) {
                                    mostrarDialogTipoNatureza = true
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        NaturezaOperacaoDropdown(
                            naturezas = naturezasDoTipoSelecionado,
                            naturezaAtual = naturezaOperacaoSelecionada,
                            onNaturezaOperacaoChange = {
                                cadastroProdutoViewModel.setNaturezaOperacaoSelecionada(it)
                            },
                            isEnabled = canChangeConfig && nopEstqSelecionado != null
                        )
                    }
                    if (naturezaOperacaoSelecionada?.nopEstq == 4) {
                        // Origem é a própria sessão (já conhecida) e continua sendo definida
                        // internamente — só não é exibida. Mostra apenas a localização de Destino.
                        if (localizacaoOrigemSelecionada != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LocalizacaoDestinoDropdown(
                                localizacoes = localizacoesDestinoDisponiveis,
                                localizacaoAtual = localizacaoDestinoSelecionada,
                                onLocalizacaoDestinoChange = {
                                    cadastroProdutoViewModel.setLocalizacaoDestinoSelecionada(it)
                                },
                                isEnabled = false,
                                label = "Localizacao de Destino"
                            )
                        }
                    }
                    // Tabela de Preço só aparece FORA da transferência. Na transferência (20.3,
                    // regras 4/5) a tabela é automática (LOC_TABPRECTRANSF da origem) — fica oculta
                    // assim que o usuário escolhe o TIPO Transferência, mesmo antes de escolher a
                    // natureza específica (isTransferenciaSelecionada cobre os dois casos).
                    if (!isTransferenciaSelecionada) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TabelaPrecoDropdown(
                            onTabelaPrecoChange = { tabela ->
                                cadastroProdutoViewModel.setTabelaPreco(tabela)
                            },
                            tabelaAtual = tabelaPreco,
                            cadastroProdutoViewModel = cadastroProdutoViewModel,
                            isEnabled = canChangeConfig && isTabelaPrecoEnabled
                        )
                    }
                }
            }

            // ── CARD PRODUTOS ────────────────────────────────
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ShoppingCart, "Produtos", tint = Color(0xFF027DB8))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Produtos do Pedido", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (selectedProducts.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.ShoppingCart,
                                contentDescription = null,
                                tint = Color(0xFFB0BEC5),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Nenhum produto selecionado",
                                color = Color(0xFFB0BEC5),
                                fontSize = 14.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(selectedProducts) { produto ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = Color(
                                            0xFFF5F5F5
                                        )
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = produto.proDesc ?: "(sem nome)",
                                                fontWeight = FontWeight.Medium, fontSize = 14.sp,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis
                                            )
                                            produto.tamCodiEstoque?.let { tam ->
                                                if (tam.isNotBlank()) Text(
                                                    text = "Tamanho: ${tam.trim()}",
                                                    fontSize = 12.sp, color = Color.Gray,
                                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = "Preço: ${
                                                    formatCacheCurrency(
                                                        produto.prodPreco?.replace(
                                                            ",",
                                                            "."
                                                        )?.toDoubleOrNull() ?: 0.0
                                                    )
                                                }",
                                                fontSize = 12.sp, color = Color.Gray
                                            )
                                            Text(
                                                text = "Qtd: ${formatOrderQuantity(produto.quantidade)}",
                                                fontSize = 12.sp, color = Color.Gray
                                            )
                                            val desconto = produto.descontoValor ?: 0.0
                                            val tipoDesconto = produto.descontoTipo ?: ""
                                            if (desconto > 0.0) {
                                                val precoUnitario =
                                                    produto.prodPreco?.replace(",", ".")
                                                        ?.toDoubleOrNull() ?: 0.0
                                                val descontoValor =
                                                    if (tipoDesconto == "Percentual")
                                                        (precoUnitario * produto.quantidade) * (desconto / 100) else desconto
                                                Text(
                                                    text = if (tipoDesconto == "Percentual") "Desconto: $desconto%"
                                                    else "Desconto: ${
                                                        formatCacheCurrency(
                                                            descontoValor
                                                        )
                                                    }",
                                                    fontSize = 12.sp, color = Color(0xFF4CAF50),
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                            Text(
                                                text = "Subtotal: ${
                                                    formatCacheCurrency(
                                                        getSubtotalComDesconto(
                                                            produto,
                                                            parPrecoQt,
                                                            precos,
                                                            locCodi
                                                        )
                                                    )
                                                }",
                                                fontSize = 12.sp,
                                                color = Color.Black,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(onClick = {
                                                val proCodi =
                                                    produto.proCodi.takeIf { it.isNotBlank() }
                                                        ?: run {
                                                            platform.message("Produto sem código", long = false)
                                                            return@IconButton
                                                        }
                                                cadastroProdutoViewModel.iniciarEdicao(produto)
                                                navController.navigate(
                                                    "editar_produto_selecionado/$locCodi/${parPrecoQt ?: "N"}/$proCodi/$tipoVendaSelecionado/${produto.proFracao ?: "N"}"
                                                ) { launchSingleTop = true }
                                            }) {
                                                Icon(
                                                    Icons.Default.Edit,
                                                    contentDescription = "Editar",
                                                    tint = Color(0xFF027DB8)
                                                )
                                            }
                                            IconButton(onClick = {
                                                cadastroProdutoViewModel.removerProdutoSelecionado(
                                                    produto
                                                )
                                                platform.message("Produto removido: ${produto.proDesc}", long = false)
                                            }) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Remover",
                                                    tint = Color.Red
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Total Original:",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                formatCacheCurrency(totalOriginal),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (descontoPercentual > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Desconto (${descontoPercentual}%):",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    formatCacheCurrency(totalComDesconto),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Red
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            if (pedidoConfiguracaoPendente) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        message = mensagemPedidoPendente,
                                        duration = SnackbarDuration.Long
                                    )
                                }
                                return@OutlinedButton
                            }
                            if (naturezaOperacaoSelecionada?.nopEstq == 4 &&
                                tabelaPrecoTransferenciaSelecionada == null
                            ) {
                                mensagemDialogoTransferencia = MENSAGEM_ORIGEM_SEM_TABELA_TRANSFERENCIA
                                return@OutlinedButton
                            }
                            abrirSelecaoProdutos()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        enabled = clienteTemporario != null && !isLoadingPrecos && !caixaFechada && !pedidoConfiguracaoPendente,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = when {
                                clienteTemporario == null -> Color.Gray
                                caixaFechada -> Color.Gray
                                pedidoConfiguracaoPendente -> Color.Gray
                                else -> Color(0xFF027DB8)
                            }
                        ),
                        border = BorderStroke(
                            1.5.dp,
                            when {
                                clienteTemporario == null -> Color.Gray
                                caixaFechada -> Color.Gray
                                pedidoConfiguracaoPendente -> Color.Gray
                                else -> Color(0xFF027DB8)
                            }
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        if (isLoadingPrecos) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF027DB8)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Carregando...", modifier = Modifier.weight(1f))
                        } else {
                            Text(
                                "Selecionar Produto",
                                modifier = Modifier.weight(1f),
                                fontWeight = FontWeight.Medium
                            )
                            Icon(
                                Icons.Default.ChevronRight,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (tipoVendaSelecionado == "2" && caixaAberto == false) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "⚠️ Caixa fechado — abra o caixa para selecionar produtos",
                            color = Color.Red,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    } else if (pedidoConfiguracaoPendente) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (transferenciaSemDestino && clienteSemLocalizacaoDestino)
                                "Cliente sem localização de destino vinculada para transferência"
                            else if (tipoVendaPendente)
                                "Selecione o Tipo de Venda para adicionar produtos"
                            else if (transferenciaSemDestino && clienteTemporario != null)
                                "Carregando a localização de destino do cliente..."
                            else if (transferenciaSemDestino)
                                "Selecione um cliente para definir a localização de destino"
                            else if (naturezaObrigatoriaPendente)
                                "Selecione a Natureza de Operação para adicionar produtos"
                            else
                                "Selecione a Tabela de Preço para adicionar produtos",
                            color = Color.Red,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    } else if (tipoVendaSelecionado == "2" && caixaAberto == null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Verificando status do caixa...",
                            color = Color.Gray,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }

            // ── CARD OBSERVAÇÕES ────────────────────────────
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Notes, "Observações", tint = Color(0xFF027DB8))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Observações", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = observacoes,
                        onValueChange = { observacoes = it },
                        placeholder = {
                            Text(
                                "Digite observações sobre o pedido...",
                                color = Color(0xFFB0BEC5)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 80.dp),
                        minLines = 3,
                        shape = RoundedCornerShape(8.dp),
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
                }
            }
        }
    }

    // Bottom Sheet (mantido igual, sem alterações necessárias aqui)
    if (showBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBottomSheet = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Produtos Selecionados",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color(0xFF027DB8)
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (selectedProducts.isEmpty()) {
                    Text("Nenhum produto selecionado.", color = Color.Gray)
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(selectedProducts) { produto ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = produto.proDesc ?: "(sem nome)",
                                            fontWeight = FontWeight.Medium, fontSize = 14.sp,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        val precoUnitario = produto.precoBaseSelecionado
                                            ?: (produto.prodPreco?.replace(",", ".")
                                                ?.toDoubleOrNull() ?: 0.0)
                                        Text(
                                            "Preço: ${formatCacheCurrency(precoUnitario)}",
                                            fontSize = 12.sp,
                                            color = Color.Gray
                                        )
                                        Text(
                                            "Qtd: ${formatOrderQuantity(produto.quantidade)}",
                                            fontSize = 12.sp,
                                            color = Color.Gray
                                        )
                                        val totalBase = precoUnitario * produto.quantidade
                                        val desconto = produto.descontoValor ?: 0.0
                                        val tipoDesconto = produto.descontoTipo ?: ""
                                        if (desconto > 0.0) {
                                            Text(
                                                text = if (tipoDesconto == "Percentual") "Desconto: ${desconto}%" else "Desconto: ${
                                                    formatCacheCurrency(
                                                        desconto
                                                    )
                                                }",
                                                color = Color.Green, fontSize = 12.sp
                                            )
                                        }
                                        val subtotal = when {
                                            desconto > 0.0 && tipoDesconto == "Percentual" -> totalBase * (1 - desconto / 100)
                                            desconto > 0.0 -> totalBase - desconto
                                            else -> totalBase
                                        }
                                        Text(
                                            "Subtotal: ${formatCacheCurrency(subtotal)}",
                                            fontSize = 12.sp,
                                            color = Color.Black,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = {
                                            val proCodi =
                                                produto.proCodi.takeIf { it.isNotBlank() } ?: run {
                                                    platform.message("Produto sem código", long = false)
                                                    return@IconButton
                                                }
                                            cadastroProdutoViewModel.iniciarEdicao(produto)
                                            navController.navigate(
                                                "editar_produto_selecionado/$locCodi/${parPrecoQt ?: "N"}/$proCodi/$tipoVendaSelecionado/${produto.proFracao ?: "N"}"
                                            ) { launchSingleTop = true }
                                        }) {
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = "Editar",
                                                tint = Color(0xFF027DB8)
                                            )
                                        }
                                        IconButton(onClick = {
                                            cadastroProdutoViewModel.updateProdutoSelecionado(
                                                produto.copy(quantidade = 1.0)
                                            )
                                        }) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Remover",
                                                tint = Color.Red
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Original:", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            formatCacheCurrency(totalOriginal),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedTextField(
                            value = if (descontoPercentual > 0) "$descontoPercentual%" else "",
                            onValueChange = { newValue ->
                                val percent = newValue.replace("%", "").toDoubleOrNull() ?: 0.0
                                descontoPercentual =
                                    if (percent in 0.0..100.0) percent else descontoPercentual
                            },
                            label = { Text("Desconto (%)") },
                            modifier = Modifier.width(120.dp),
                            shape = RoundedCornerShape(8.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF027DB8),
                                unfocusedBorderColor = Color(0xFFB0BEC5),
                                focusedLabelColor = Color(0xFF027DB8),
                                unfocusedLabelColor = Color(0xFF90A4AE),
                                focusedTextColor = Color.Black,
                                unfocusedTextColor = Color.Black
                            )
                        )
                        Text(
                            text = "Total com Desconto: ${formatCacheCurrency(totalComDesconto)}",
                            fontSize = 16.sp, fontWeight = FontWeight.Bold,
                            color = if (descontoPercentual > 0) Color.Red else Color.Black
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { showBottomSheet = false },
                    modifier = Modifier.align(Alignment.End),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF027DB8))
                ) { Text("Fechar") }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════
// DROPDOWNS
// ═══════════════════════════════════════════════════════════
private fun NaturezaOperacao.textoNaturezaOperacao(): String {
    val codigoLimpo = codigo.trim()
    val descricaoLimpa = descricao.trim()
    val tipo = when (nopEstq) {
        2 -> "Saida"
        4 -> "Transferencia"
        else -> ""
    }
    val textoBase = when {
        codigoLimpo.isNotBlank() && descricaoLimpa.isNotBlank() -> "$codigoLimpo - $descricaoLimpa"
        descricaoLimpa.isNotBlank() -> descricaoLimpa
        else -> codigoLimpo
    }
    val cfop = cfoCodi?.trim().orEmpty()
    val textoComCfop = if (nopEstq == 4 && cfop.isNotBlank()) {
        "$textoBase - CFOP $cfop"
    } else {
        textoBase
    }
    return if (tipo.isBlank() || textoComCfop.isBlank()) textoComCfop else "$textoComCfop ($tipo)"
}

private fun labelTipoNaturezaOperacao(nopEstq: Int?): String {
    return when (nopEstq) {
        2 -> "Saida"
        4 -> "Transferencia de Saida"
        else -> "Selecione o tipo de operacao"
    }
}

@Composable
fun TipoNaturezaOperacaoDialog(
    tiposDisponiveis: List<Int>,
    onSelecionar: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(
                text = "Tipo de operacao",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tiposDisponiveis.forEach { nopEstq ->
                    OutlinedButton(
                        onClick = { onSelecionar(nopEstq) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        border = BorderStroke(1.5.dp, Color(0xFF027DB8)),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF027DB8))
                    ) {
                        Text(
                            text = labelTipoNaturezaOperacao(nopEstq),
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Medium
                        )
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun TipoNaturezaOperacaoSelector(
    tipoSelecionado: Int?,
    tiposDisponiveis: List<Int>,
    isEnabled: Boolean = true,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        enabled = isEnabled && tiposDisponiveis.size > 1,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.5.dp,
            if (isEnabled) Color(0xFFB0BEC5) else Color.Gray
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = if (isEnabled) Color.Black else Color.Gray
        )
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Tipo de operacao",
                color = if (isEnabled) Color(0xFF90A4AE) else Color.Gray,
                fontSize = 12.sp
            )
            Text(
                text = when {
                    tiposDisponiveis.isEmpty() -> "Nenhum tipo disponivel"
                    tipoSelecionado == null -> "Selecione"
                    else -> labelTipoNaturezaOperacao(tipoSelecionado)
                },
                color = if (isEnabled) Color.Black else Color.Gray,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (tiposDisponiveis.size > 1) {
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Selecionar tipo de operacao"
            )
        }
    }
}

private fun LocalizationUser.textoLocalizacaoDestino(): String {
    val codigoLimpo = codigo.trim()
    val nomeLimpo = nomeFantasia.trim().ifBlank { nome.trim() }
    return when {
        codigoLimpo.isNotBlank() && nomeLimpo.isNotBlank() -> "$codigoLimpo - $nomeLimpo"
        nomeLimpo.isNotBlank() -> nomeLimpo
        else -> codigoLimpo
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NaturezaOperacaoDropdown(
    naturezas: List<NaturezaOperacao>,
    naturezaAtual: NaturezaOperacao?,
    onNaturezaOperacaoChange: (NaturezaOperacao) -> Unit,
    isEnabled: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    val textoSelecionado = naturezaAtual?.textoNaturezaOperacao()
        ?: if (naturezas.isEmpty()) "Selecione" else "Selecione"

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (isEnabled && naturezas.isNotEmpty()) expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            readOnly = true,
            value = textoSelecionado,
            onValueChange = {},
            label = { Text("Natureza de Operação") },
            trailingIcon = {
                Icon(Icons.Filled.ArrowDropDown, contentDescription = "Expandir menu")
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(),
            shape = RoundedCornerShape(8.dp),
            singleLine = true,
            enabled = isEnabled && naturezas.isNotEmpty(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = if (isEnabled) Color(0xFF027DB8) else Color.Gray,
                unfocusedBorderColor = if (isEnabled) Color(0xFFB0BEC5) else Color.Gray,
                focusedLabelColor = if (isEnabled) Color(0xFF027DB8) else Color.Gray,
                unfocusedLabelColor = if (isEnabled) Color(0xFF90A4AE) else Color.Gray,
                focusedTextColor = if (isEnabled) Color.Black else Color.Gray,
                unfocusedTextColor = if (isEnabled) Color.Black else Color.Gray,
                cursorColor = if (isEnabled) Color(0xFF027DB8) else Color.Gray
            )
        )
        if (naturezas.isNotEmpty() && isEnabled) {
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.exposedDropdownSize()
            ) {
                naturezas.forEach { natureza ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = natureza.textoNaturezaOperacao(),
                                color = Color.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        onClick = {
                            expanded = false
                            onNaturezaOperacaoChange(natureza)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalizacaoDestinoDropdown(
    localizacoes: List<LocalizationUser>,
    localizacaoAtual: LocalizationUser?,
    onLocalizacaoDestinoChange: (LocalizationUser) -> Unit,
    isEnabled: Boolean = true,
    label: String = "Localização de Destino"
) {
    var expanded by remember { mutableStateOf(false) }
    val textoSelecionado = localizacaoAtual?.textoLocalizacaoDestino()
        ?: if (localizacoes.isEmpty()) "Nenhuma localização disponível" else ""

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (isEnabled && localizacoes.isNotEmpty()) expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            readOnly = true,
            value = textoSelecionado,
            onValueChange = {},
            label = { Text(label) },
            trailingIcon = {
                Icon(Icons.Filled.ArrowDropDown, contentDescription = "Expandir menu")
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(),
            shape = RoundedCornerShape(8.dp),
            singleLine = true,
            enabled = isEnabled && localizacoes.isNotEmpty(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = if (isEnabled) Color(0xFF027DB8) else Color.Gray,
                unfocusedBorderColor = if (isEnabled) Color(0xFFB0BEC5) else Color.Gray,
                focusedLabelColor = if (isEnabled) Color(0xFF027DB8) else Color.Gray,
                unfocusedLabelColor = if (isEnabled) Color(0xFF90A4AE) else Color.Gray,
                focusedTextColor = if (isEnabled) Color.Black else Color.Gray,
                unfocusedTextColor = if (isEnabled) Color.Black else Color.Gray,
                cursorColor = if (isEnabled) Color(0xFF027DB8) else Color.Gray
            )
        )
        if (localizacoes.isNotEmpty() && isEnabled) {
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.exposedDropdownSize()
            ) {
                localizacoes.forEach { localizacao ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = localizacao.textoLocalizacaoDestino(),
                                color = Color.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        onClick = {
                            expanded = false
                            onLocalizacaoDestinoChange(localizacao)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabelaPrecoDropdown(
    onTabelaPrecoChange: (String) -> Unit,
    tabelaAtual: String,
    cadastroProdutoViewModel: CadastroProdutoViewModel,
    isEnabled: Boolean = true
) {
    val tiposPreco by cadastroProdutoViewModel.tiposPreco.collectAsState()
    val isLoadingTiposPreco by cadastroProdutoViewModel.isLoadingTiposPreco.collectAsState()
    var expanded by remember { mutableStateOf(false) }

    // ✅ CORREÇÃO: se tabelaAtual for um índice numérico, tenta resolver o nome da lista
    val tabelaExibida = remember(tabelaAtual, tiposPreco) {
        when {
            isLoadingTiposPreco -> "Carregando..."
            // Ainda não escolhida → mesmo padrão da Natureza de Operação
            tabelaAtual.isBlank() -> "Selecione"
            // Já é um nome válido dentro da lista → usa direto
            tiposPreco.contains(tabelaAtual) -> tabelaAtual
            // É um índice numérico → resolve pelo índice (1-based)
            tabelaAtual.toIntOrNull() != null -> {
                val idx = tabelaAtual.toInt() - 1
                tiposPreco.getOrNull(idx) ?: tabelaAtual
            }

            else -> tabelaAtual
        }
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (!isLoadingTiposPreco && isEnabled) expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            readOnly = true,
            value = tabelaExibida,  // ← usa tabelaExibida em vez de tabelaAtual direto
            onValueChange = {},
            label = { Text("Tabela de Preço") },
            trailingIcon = {
                if (isLoadingTiposPreco) CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = Color(0xFF027DB8)
                )
                else Icon(Icons.Filled.ArrowDropDown, contentDescription = "Expandir menu")
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(),
            shape = RoundedCornerShape(8.dp),
            enabled = isEnabled && !isLoadingTiposPreco && tiposPreco.isNotEmpty(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = if (isEnabled) Color(0xFF027DB8) else Color.Gray,
                unfocusedBorderColor = if (isEnabled) Color(0xFFB0BEC5) else Color.Gray,
                focusedLabelColor = if (isEnabled) Color(0xFF027DB8) else Color.Gray,
                unfocusedLabelColor = if (isEnabled) Color(0xFF90A4AE) else Color.Gray,
                focusedTextColor = if (isEnabled) Color.Black else Color.Gray,
                unfocusedTextColor = if (isEnabled) Color.Black else Color.Gray,
                cursorColor = if (isEnabled) Color(0xFF027DB8) else Color.Gray
            )
        )
        if (tiposPreco.isNotEmpty() && isEnabled) {
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.exposedDropdownSize()
            ) {
                tiposPreco.forEach { descricao ->
                    DropdownMenuItem(
                        text = { Text(descricao, color = Color.Black) },
                        onClick = {
                            expanded = false
                            onTabelaPrecoChange(descricao)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TipoVendaDropdown(
    onTipoVendaChange: (String) -> Unit,
    tipoAtual: String,
    tipoVendaFromAPI: String,
    cadastroProdutoViewModel: CadastroProdutoViewModel,
    isEnabled: Boolean = true
) {
    val allOptions = mapOf("0" to "Orçamento", "2" to "Venda PDV")
    val tipoLimpo = tipoVendaFromAPI.trim()
    val parPrecoQt by cadastroProdutoViewModel.parPrecoQt.collectAsState()
    val codes = if (tipoLimpo.all { it.isDigit() })
        tipoLimpo.toCharArray().map { it.toString() }.filter { allOptions.containsKey(it) }
            .distinct()
    else allOptions.filterValues { it.equals(tipoLimpo, ignoreCase = true) }.keys.toList()
    val finalOptions = allOptions.filterKeys { codes.contains(it) }
    var expanded by remember { mutableStateOf(false) }
    var selectedOptionText by rememberSaveable {
        mutableStateOf(
            if (finalOptions.isNotEmpty()) finalOptions[tipoAtual]
                ?: "Selecione"
            else "Nenhuma opção disponível"
        )
    }
    LaunchedEffect(tipoAtual) {
        selectedOptionText = if (finalOptions.isNotEmpty()) finalOptions[tipoAtual]
            ?: "Selecione"
        else "Nenhuma opção disponível"
    }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (isEnabled) expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            readOnly = true, value = selectedOptionText, onValueChange = {},
            label = { Text("Tipo de venda") },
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
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = if (isEnabled) Color(0xFF027DB8) else Color.Gray,
                unfocusedBorderColor = if (isEnabled) Color(0xFFB0BEC5) else Color.Gray,
                focusedLabelColor = if (isEnabled) Color(0xFF027DB8) else Color.Gray,
                unfocusedLabelColor = if (isEnabled) Color(0xFF90A4AE) else Color.Gray,
                focusedTextColor = if (isEnabled) Color.Black else Color.Gray,
                unfocusedTextColor = if (isEnabled) Color.Black else Color.Gray,
                cursorColor = if (isEnabled) Color(0xFF027DB8) else Color.Gray
            ),
            enabled = isEnabled && finalOptions.isNotEmpty()
        )
        if (finalOptions.isNotEmpty() && isEnabled) {
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.exposedDropdownSize()
            ) {
                finalOptions.forEach { (key, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            selectedOptionText = label
                            onTipoVendaChange(key)
                            if (parPrecoQt != "S") {
                                cadastroProdutoViewModel.carregarParPrv2()
                                Log.d(
                                    "TELA_ADICIONAR",
                                    "Tipo de venda: $label, key=$key → carregarParPrv2()"
                                )
                            }
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

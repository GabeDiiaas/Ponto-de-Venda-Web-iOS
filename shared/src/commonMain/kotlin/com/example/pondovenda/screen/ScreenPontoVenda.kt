package com.example.pondovenda.screen

import com.example.pondovenda.shared.platform.CacheEnvironment
import com.example.pondovenda.shared.platform.CacheLog as Log
import com.example.pondovenda.shared.platform.deviceIdentifier
import com.example.pondovenda.shared.platform.formatCacheCurrency
import com.example.pondovenda.shared.platform.formatOrderTimestamp
import com.example.pondovenda.shared.ui.CatalogPullRefresh

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.pondovenda.model.ClienteSelecionado
import com.example.pondovenda.model.PedidoResponse
import com.example.pondovenda.viewmodel.CadastroProdutoViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TabTitle(title: String, count: Int) {
    if (count > 0) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = title, color = Color.Black)
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.Red),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = count.toString(),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    } else {
        Text(text = title, color = Color.Black)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadastroProductoContent(
    drawerState: DrawerState,
    scope: CoroutineScope,
    context: CacheEnvironment,
    viewModel: CadastroProdutoViewModel,
    drawerOpenedOnce: Boolean,
    locNomeFantasia: String,
    usNome: String,
    onDrawerOpened: () -> Unit,
    onMessage: (String, Boolean) -> Unit,
    onNewOrder: (() -> Unit)?,
    onContinueOrder: ((String) -> Unit)?,
    drawer: @Composable () -> Unit,
) {
    val locCodi by viewModel.locCodi.collectAsState()
    val empCodi by viewModel.empCodi.collectAsState()
    val cxaCodi by viewModel.cxaCodi.collectAsState()
    val venCodi by viewModel.venCodi.collectAsState()
    val usCD by viewModel.usCD.collectAsState()
    val parPrecoQt by viewModel.parPrecoQt.collectAsState()
    val tipoVendaSelecionado by viewModel.tipoVendaSelecionadoTexto.collectAsState()

    // ── Aba única: Pendentes ──────────────────────────────────────────────
    var pedidosPendentes by remember { mutableStateOf<List<PedidoResponse>>(emptyList()) }
    var isLoadingPendentes by remember { mutableStateOf(false) }
    var erroPendentes by remember { mutableStateOf<String?>(null) }

    val coroutineScope = rememberCoroutineScope()

    // ── Função de busca reutilizável ──────────────────────────────────────
    suspend fun buscarPendentes() {
        isLoadingPendentes = true
        erroPendentes = null
        try {
            val androidId = context.deviceIdentifier() ?: return

            val response = viewModel.apiService.getPedidosPorAndroid(
                androidId = androidId,
                situacao  = 4,
                empCodi   = empCodi,
                locCodi   = locCodi,
                cxaCodi   = cxaCodi
            )

            pedidosPendentes = if (response.isSuccessful && !response.body().isNullOrEmpty()) {
                response.body()!!.sortedByDescending { it.codPedido }
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            erroPendentes = "Erro ao buscar pendentes: ${e.message}"
            Log.e("PENDENTES_ABA", "Erro: ${e.message}")
        } finally {
            isLoadingPendentes = false
        }
    }

    // ── Busca ao entrar na tela ───────────────────────────────────────────
    LaunchedEffect(Unit) {
        buscarPendentes()
    }

    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val mensagemErro by viewModel.mensagemErro.collectAsState()
    val mensagemSucesso by viewModel.mensagemSucesso.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(mensagemErro) {
        mensagemErro?.let {
            snackbarHostState.showSnackbar(message = it, duration = SnackbarDuration.Long)
        }
    }

    LaunchedEffect(mensagemSucesso) {
        mensagemSucesso?.let {
            snackbarHostState.showSnackbar(message = it, duration = SnackbarDuration.Short)
            kotlinx.coroutines.delay(3000)
            viewModel.limparMensagens()
        }
    }

    LaunchedEffect(Unit) {
        if (!drawerOpenedOnce) {
            drawerState.open()
            onDrawerOpened()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = drawer
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Pedidos Pendentes", fontSize = 18.sp, color = Color.White)
                            if (pedidosPendentes.isNotEmpty()) {
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color.Red),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = pedidosPendentes.size.toString(),
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu", tint = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF027DB8))
                )
            },
            floatingActionButton = {
                if (onNewOrder != null) FloatingActionButton(
                    onClick = {
                        viewModel.limparParaNovoPedido()
                        onNewOrder()
                    },
                    containerColor = Color(0xFF027DB8),
                    contentColor = Color.White,
                    shape = CircleShape
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Novo pedido")
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize()
            ) {
                when {
                    // ── Carregando ────────────────────────────────────────
                    isLoadingPendentes -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = Color(0xFF027DB8))
                                Text(
                                    "Buscando pedidos pendentes...",
                                    color = Color.Gray,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }

                    // ── Erro ──────────────────────────────────────────────
                    erroPendentes != null -> {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = Color.Red,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(erroPendentes ?: "", color = Color.Red, fontSize = 14.sp)
                                Button(
                                    onClick = { coroutineScope.launch { buscarPendentes() } },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF027DB8))
                                ) {
                                    Text("Tentar novamente")
                                }
                            }
                        }
                    }

                    // ── Vazio ─────────────────────────────────────────────
                    pedidosPendentes.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.CloudDone,
                                    contentDescription = null,
                                    tint = Color(0xFF027DB8),
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    "Nenhum pedido pendente",
                                    color = Color.Gray,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Todos os pedidos foram enviados",
                                    color = Color.Gray,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    // ── Lista de pendentes ────────────────────────────────
                    else -> {
                        CatalogPullRefresh(
                            refreshing = isLoadingPendentes,
                            onRefresh = { coroutineScope.launch { buscarPendentes() } },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(pedidosPendentes, key = { it.codPedido }) { pedido ->
                                    PedidoPendenteCard(
                                        pedido = pedido,
                                        onContinuar = onContinueOrder?.let { open -> { 
                                            coroutineScope.launch {
                                                viewModel.restaurarDeRespostaApi(pedido) // agora suspend — aguarda terminar
                                                val tabelaIdx = viewModel.tabelaPrecoSelecionada.value ?: 1
                                                val parPrecoQtAtual = parPrecoQt ?: ""
                                                val tipoVendaDoPedido = pedido.tipoVenda ?: viewModel.tipoVendaSelecionado.value
                                                val nomeCliente = pedido.cliNome.replace("/", "|")
                                                val locNomeFantasiaSeguro = locNomeFantasia
                                                    .replace("/", "|")
                                                    .replace(" ", "_")
                                                val codigoCliente = (pedido.cliCodi?.ifBlank { "-" } ?: "-")
                                                    .replace("/", "|")

                                                open(
                                                    "selecionar_produto/$locCodi/$tabelaIdx/$parPrecoQtAtual/$tipoVendaDoPedido/$venCodi/$locNomeFantasiaSeguro/$usNome/-/$codigoCliente/$nomeCliente"
                                                )
                                            }
                                        } },
                                        onCancelar = {
                                            coroutineScope.launch {
                                                try {
                                                    viewModel.restaurarDeRespostaApi(pedido) // agora suspend — aguarda terminar
                                                    val resultado = viewModel.cancelarPedido()
                                                    withContext(Dispatchers.Main) {
                                                        if (resultado.isSuccess) {
                                                            onMessage("Pedido #${pedido.codPedido} cancelado", false)
                                                            buscarPendentes()
                                                        } else {
                                                            onMessage("Erro ao cancelar: ${resultado.exceptionOrNull()?.message}", true)
                                                        }
                                                    }
                                                } catch (e: Exception) {
                                                    withContext(Dispatchers.Main) {
                                                        onMessage("Erro inesperado: ${e.message}", true)
                                                    }
                                                    Log.e("CANCELAR_PENDENTE", "Erro: ${e.message}")
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
// ── CARD DO PEDIDO PENDENTE ──────────────────────────────────────────────────
@Composable
fun PedidoPendenteCard(
    pedido: PedidoResponse,
    onContinuar: (() -> Unit)?,
    onCancelar: () -> Unit  // ✅ NOVO
) {
    var showCancelarDialog by remember { mutableStateOf(false) }

    val dataFormatada = remember(pedido.dataPedido) { formatOrderTimestamp(pedido.dataPedido) }

    // ── Dialog de confirmação de cancelamento ────────────────────────────
    if (showCancelarDialog) {
        AlertDialog(
            onDismissRequest = { showCancelarDialog = false },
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
                    Text("Cancelar pedido?", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Pedido #${pedido.codPedido} — ${pedido.cliNome}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        "Ao cancelar, este pedido pendente será removido permanentemente.",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelarDialog = false
                        onCancelar()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                    shape = RoundedCornerShape(8.dp)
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
                TextButton(onClick = { showCancelarDialog = false }) {
                    Text("Não, voltar", color = Color(0xFF027DB8))
                }
            }
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pedido #${pedido.codPedido}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF212121)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // ── Tipo de venda ─────────────────────────────────
                    val (tipoLabel, tipoColor) = when (pedido.tipoVenda?.trim()) {
                        "0" -> "ORÇAMENTO" to Color(0xFF1565C0)
                        "1" -> "FATURAMENTO" to Color(0xFF2E7D32)
                        "2" -> "VENDA PDV" to Color(0xFF6A1B9A)
                        else -> "VENDA" to Color.Gray
                    }
                    Surface(
                        color = tipoColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = tipoLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = tipoColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    // ── Badge PENDENTE ────────────────────────────────
                    Surface(
                        color = Color(0xFFE65100).copy(alpha = 0.12f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "PENDENTE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE65100),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Cliente
            Text(
                text = pedido.cliNome,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF424242),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Data
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AccessTime,
                    contentDescription = null,
                    tint = Color.Gray,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(text = dataFormatada, fontSize = 12.sp, color = Color.Gray)
            }

            // Itens e valor
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${pedido.itens.size} produto(s)",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
                Text(
                    text = formatCacheCurrency(pedido.valorPedido),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2E7D32)
                )
            }

            Divider(color = Color(0xFFEEEEEE), thickness = 0.5.dp)

            // ── Botões ───────────────────────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Cancelar
                Button(
                    onClick = { showCancelarDialog = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Cancelar", fontSize = 13.sp)
                }

                // Continuar
                if (onContinuar != null) Button(
                    onClick = onContinuar,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF027DB8)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    Icon(
                        Icons.Default.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Continuar", fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun ClienteSelecionadoCard(cliente: ClienteSelecionado, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .clickable { onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .fillMaxWidth()
        ) {
            Text(text = cliente.nome, fontSize = 16.sp, color = Color.Black, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Código: ${cliente.codigo}", fontSize = 14.sp, color = Color.Gray, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(text = "CPF/CNPJ: ${cliente.cpfOuCnpj}", fontSize = 14.sp, color = Color.Gray, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
            Text(text = "Tipo de Venda: ${cliente.tipoVenda}", fontSize = 14.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = "Data/Hora: ${cliente.dataHora}", fontSize = 14.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (cliente.selectedProducts.isNotEmpty()) {
                Text(
                    text = "Produtos: ${cliente.selectedProducts.joinToString { "${it.proDesc} x${it.quantidade}" }}",
                    fontSize = 14.sp, color = Color.Gray, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

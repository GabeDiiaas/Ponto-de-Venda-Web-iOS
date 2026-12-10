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








import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel


import com.example.pondovenda.model.ClienteSelecionado
import com.example.pondovenda.viewmodel.CadastroProdutoViewModel
import kotlinx.coroutines.launch




@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Pedido(
    navController: OrderNavigation,
    platform: OrderPlatform,
    cadastroProdutoViewModel: CadastroProdutoViewModel = viewModel(),
    codigoCliente: String
) {
    val context = platform.context
    val session = remember(context) { context.preferences("user_data") }
    val locCodi = session.getString("loc_codi", "001").orEmpty().ifBlank { "001" }
    val exportScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val today = remember { orderDateBr() }
    val nowTime = remember { orderTime().take(5) }
    val clientesSelecionados by cadastroProdutoViewModel.clientesSelecionados.collectAsState()
    val clienteTemporario by cadastroProdutoViewModel.clienteTemporario.collectAsState()
    val isClienteTemporarioLocked by cadastroProdutoViewModel.isClienteTemporarioLocked.collectAsState()
    val selectedProducts by cadastroProdutoViewModel.produtosSelecionados.collectAsState()
    val tipoVendaSelecionado by cadastroProdutoViewModel.tipoVendaSelecionadoTexto.collectAsState()
    var pedidoExistente by remember { mutableStateOf<ClienteSelecionado?>(null) }
    var isNovosPedido by remember { mutableStateOf(codigoCliente.isBlank()) }
    var dataSelecionada by remember { mutableStateOf("") }
    var horaSelecionada by remember { mutableStateOf("") }
    var showBottomSheet by remember { mutableStateOf(false) }
    var descontoPercentual by remember { mutableStateOf(0.0) }
    var observacoes by remember { mutableStateOf("") }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isEditMode by remember { mutableStateOf(false) }
    var isInitialized by remember { mutableStateOf(false) }
    var pedidoCodigo by remember { mutableStateOf<String?>(null) }
    var isMenuOpen by remember { mutableStateOf(false) }

    // Formatação para moeda
        
    // Salva o pedido em andamento como pendente se o caixa fechar o app durante a
    // revisão (mesmo mecanismo de TelaSelecionarProdutos.kt para não perder o progresso).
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

    fun exportarPedido() {
        val cliente = (clienteTemporario ?: pedidoExistente)?.copy(
            dataHora = "$dataSelecionada $horaSelecionada".trim(),
            tipoVenda = tipoVendaSelecionado,
            selectedProducts = selectedProducts,
            observacao = observacoes,
        ) ?: return
        val codigo = pedidoCodigo ?: cliente.codigo
        exportScope.launch {
            platform.shareReport(cliente, codigo).onFailure {
                platform.message(it.message ?: "Erro ao gerar PDF", long = true)
            }
        }
    }

    // Inicialização única
    if (!isInitialized) {
        Log.d("TELA_PEDIDO", "Inicializando Tela Pedido para codigoCliente: $codigoCliente")
        if (!isNovosPedido) {
            val pedidoEncontrado = clientesSelecionados.find { it.codigo == codigoCliente }
            if (pedidoEncontrado != null) {
                Log.d("TELA_PEDIDO", "Pedido existente encontrado: ${pedidoEncontrado.nome}")
                pedidoExistente = pedidoEncontrado
                pedidoCodigo = pedidoEncontrado.codigo
                cadastroProdutoViewModel.setTipoVendaSelecionado(
                    when (pedidoEncontrado.tipoVenda) {
                        "Orçamento" -> "0"
                        "Faturamento" -> "1"
                        "Venda PDV" -> "2"
                        else -> "1"
                    }
                )
                observacoes = pedidoEncontrado.observacao ?: ""
                if (pedidoEncontrado.dataHora.isNotBlank()) {
                    val partesDataHora = pedidoEncontrado.dataHora.split(" ")
                    dataSelecionada = partesDataHora.getOrNull(0) ?: ""
                    horaSelecionada = partesDataHora.getOrNull(1) ?: ""
                } else {
                    dataSelecionada = today
                    horaSelecionada = nowTime
                }
                cadastroProdutoViewModel.setProdutosSelecionados(pedidoEncontrado.selectedProducts)
            } else {
                Log.d("TELA_PEDIDO", "Nenhum pedido encontrado - criando novo")
                isNovosPedido = true
                dataSelecionada = today
                horaSelecionada = nowTime
                cadastroProdutoViewModel.clearClienteTemporario()
                cadastroProdutoViewModel.clearProdutosSelecionados()
            }
        } else {
            Log.d("TELA_PEDIDO", "Criando novo pedido")
            dataSelecionada = today
            horaSelecionada = nowTime
            cadastroProdutoViewModel.clearClienteTemporario()
            cadastroProdutoViewModel.clearProdutosSelecionados()
        }
        isInitialized = true
    }

    // Log do cliente temporário atualizado
    LaunchedEffect(clienteTemporario, isEditMode, isNovosPedido) {
        if (clienteTemporario != null && (isNovosPedido || isEditMode)) {
            Log.d("TELA_PEDIDO", "Cliente temporário atualizado: ${clienteTemporario!!.nome}")
        }
    }

    val clienteParaExibir by remember(clienteTemporario, pedidoExistente, isEditMode, isNovosPedido) {
        derivedStateOf {
            if (isNovosPedido || isEditMode) clienteTemporario ?: pedidoExistente
            else pedidoExistente
        }
    }

    val produtosParaExibir by remember(selectedProducts, isEditMode, isNovosPedido, pedidoExistente) {
        derivedStateOf {
            if (isNovosPedido || isEditMode) selectedProducts
            else pedidoExistente?.selectedProducts ?: emptyList()
        }
    }

    val totalOriginal by remember(produtosParaExibir) {
        derivedStateOf {
            produtosParaExibir.sumOf { produto ->
                val preco = produto.prodPreco?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
                preco * produto.quantidade
            }
        }
    }

    val totalComDesconto by remember(totalOriginal, descontoPercentual) {
        derivedStateOf {
            totalOriginal * (1 - descontoPercentual / 100)
        }
    }

    fun salvarPedido(createNewOrder: Boolean = false) {
        val clienteParaSalvar = clienteTemporario ?: pedidoExistente
        clienteParaSalvar?.let { clienteBase ->
            cadastroProdutoViewModel.salvarPedido(
                dataHora = "$dataSelecionada $horaSelecionada".trim(),
                tipoVenda = when (tipoVendaSelecionado) {
                    "0" -> "Orçamento"
                    "1" -> "Faturamento"
                    "2" -> "Venda PDV"
                    else -> "Faturamento"
                },
                produtos = produtosParaExibir,
                observacoes = observacoes,
                isNewOrder = createNewOrder || isNovosPedido
            )
            pedidoCodigo = if (createNewOrder || isNovosPedido) clienteBase.codigo else pedidoCodigo
            Log.d("TELA_PEDIDO", "Pedido salvo: ${clienteBase.nome}, isNewOrder: ${createNewOrder || isNovosPedido}, PedidoCodigo: $pedidoCodigo")
            pedidoExistente = if (createNewOrder || isNovosPedido) null else clienteBase
            isEditMode = false
            isMenuOpen = false
            navController.popBackStack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isNovosPedido) "Adicionar Pedido" else "Detalhes do Pedido",
                        fontSize = 18.sp,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        Log.d("TELA_PEDIDO", "Botão Voltar clicado")
                        if (isNovosPedido || isEditMode) {
                            cadastroProdutoViewModel.clearClienteTemporario()
                        }
                        navController.popBackStack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF027DB8)),
                actions = {
                    if (isNovosPedido || isEditMode) {
                        IconButton(onClick = { isMenuOpen = !isMenuOpen }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu de Ações", tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = isMenuOpen,
                            onDismissRequest = { isMenuOpen = false },
                            modifier = Modifier.background(Color.Black)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Exportar PDF", color = Color.White) },
                                onClick = { isMenuOpen = false; exportarPedido() },
                            )
                            DropdownMenuItem(
                                text = { Text(if (isEditMode) "Salvar como Novo" else "Salvar", color = Color.White) },
                                onClick = {
                                    salvarPedido(createNewOrder = true)
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Save, contentDescription = "Salvar como Novo", tint = Color.White)
                                }
                            )
                            if (isEditMode) {
                                DropdownMenuItem(
                                    text = { Text("Salvar Alterações", color = Color.White) },
                                    onClick = {
                                        salvarPedido(createNewOrder = false)
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Save, contentDescription = "Salvar Alterações", tint = Color(0xFF4CAF50))
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color.White)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PeopleAlt, "Cliente", tint = Color(0xFF027DB8))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Informações do Cliente", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val nomeCliente = clienteParaExibir?.nome ?: "Nenhum cliente selecionado"
                    OutlinedTextField(
                        value = nomeCliente,
                        onValueChange = {},
                        label = { Text("Cliente Selecionado") },
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (nomeCliente != "Nenhum cliente selecionado") Color(0xFF027DB8) else Color.Gray,
                            unfocusedBorderColor = if (nomeCliente != "Nenhum cliente selecionado") Color(0xFFB0BEC5) else Color(0xFFB0BEC5),
                            focusedLabelColor = Color(0xFF027DB8),
                            unfocusedLabelColor = Color(0xFF90A4AE),
                            focusedTextColor = if (nomeCliente != "Nenhum cliente selecionado") Color.Black else Color.Gray,
                            unfocusedTextColor = if (nomeCliente != "Nenhum cliente selecionado") Color.Black else Color.Gray,
                            cursorColor = Color(0xFF027DB8)
                        )
                    )
                    if (!isNovosPedido) {
                        Spacer(modifier = Modifier.height(8.dp))
                        clienteParaExibir?.let { cliente ->
                            Text("Código: ${cliente.codigo}", fontSize = 14.sp, color = Color.Gray)
                            if (!cliente.cpfOuCnpj.isNullOrBlank()) {
                                Text("CPF/CNPJ: ${cliente.cpfOuCnpj}", fontSize = 14.sp, color = Color.Gray)
                            }
                            if (!cliente.codigoCliente.isNullOrBlank()) {
                                Text("Código Cliente: ${cliente.codigoCliente}", fontSize = 14.sp, color = Color.Gray)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    if (isNovosPedido || isEditMode) {
                        Button(
                            onClick = {
                                Log.d("TELA_PEDIDO", "Navegando para selecionarCliente/$locCodi")
                                navController.navigate("selecionar_cliente/$locCodi")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isClienteTemporarioLocked && (isNovosPedido || isEditMode),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!isClienteTemporarioLocked && (isNovosPedido || isEditMode)) Color(0xFF027DB8) else Color.Gray
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) { Text("Selecionar Cliente") }
                    }
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CalendarToday, "Data e Hora", tint = Color(0xFF027DB8))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Detalhes da Venda", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = dataSelecionada,
                        onValueChange = { if (isNovosPedido || isEditMode) dataSelecionada = it },
                        label = { Text("Data da Venda") },
                        readOnly = !(isNovosPedido || isEditMode),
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
                    OutlinedTextField(
                        value = horaSelecionada,
                        onValueChange = { if (isNovosPedido || isEditMode) horaSelecionada = it },
                        label = { Text("Hora da Venda") },
                        readOnly = !(isNovosPedido || isEditMode),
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
                    if (isNovosPedido || isEditMode) {
                        TipoVendaDropdown(
                            onTipoVendaChange = { cadastroProdutoViewModel.setTipoVendaSelecionado(it) },
                            tipoAtual = when (tipoVendaSelecionado) {
                                "0" -> "Orçamento"
                                "1" -> "Faturamento"
                                "2" -> "Venda PDV"
                                else -> "Faturamento"
                            },
                            enabled = true
                        )
                    } else {
                        OutlinedTextField(
                            value = when (tipoVendaSelecionado) {
                                "0" -> "Orçamento"
                                "1" -> "Faturamento"
                                "2" -> "Venda PDV"
                                else -> "Faturamento"
                            },
                            onValueChange = {},
                            label = { Text("Tipo de venda") },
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
                    }
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ShoppingCart, "Produtos", tint = Color(0xFF027DB8))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Produtos do Pedido", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (produtosParaExibir.isEmpty()) {
                        Text(
                            text = "Nenhum produto selecionado",
                            color = Color.Gray,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(produtosParaExibir) { produto ->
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
                                        Column {
                                            Text(
                                                text = produto.proDesc ?: "(sem nome)",
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = "Preço: ${formatCacheCurrency(produto.prodPreco?.replace(",", ".")?.toDoubleOrNull() ?: 0.0)}",
                                                fontSize = 12.sp,
                                                color = Color.Gray
                                            )
                                            Text(
                                                text = "Qtd: ${formatOrderQuantity(produto.quantidade)}",
                                                fontSize = 12.sp,
                                                color = Color.Gray
                                            )
                                            Text(
                                                text = "Subtotal: ${formatCacheCurrency((produto.prodPreco?.replace(",", ".")?.toDoubleOrNull() ?: 0.0) * produto.quantidade)}",
                                                fontSize = 12.sp,
                                                color = Color.Black,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (isNovosPedido || isEditMode) {
                                            IconButton(
                                                onClick = {
                                                    cadastroProdutoViewModel.updateProdutoSelecionado(produto.copy(quantidade = 0.0))
                                                }
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Remover", tint = Color.Red)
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
                                text = "Total Original:",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = formatCacheCurrency(totalOriginal),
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
                                    text = "Desconto (${descontoPercentual}%):",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = formatCacheCurrency(totalComDesconto),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Red
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    if (isNovosPedido || isEditMode) {
                        Button(
                            onClick = {
                                if ((isNovosPedido && clienteTemporario != null) || isEditMode) {
                                    Log.d("TELA_PEDIDO", "Navegando para selecionar_produto/$locCodi")
                                    val cliente = clienteTemporario ?: pedidoExistente
                                    val path = listOf(
                                        "selecionar_produto", locCodi,
                                        cadastroProdutoViewModel.tabelaPrecoSelecionada.value?.toString() ?: "1",
                                        session.getString("parametro_valid", "N").orEmpty().ifBlank { "N" },
                                        tipoVendaSelecionado.ifBlank { "0" },
                                        session.getString("ven_codi", "").orEmpty(),
                                        session.getString("loc_nome_fantasia", "").orEmpty().replace(' ', '_'),
                                        session.getString("nome", "").orEmpty(), cliente?.telefone.orEmpty(),
                                        cliente?.codigoCliente ?: cliente?.codigo.orEmpty(), cliente?.nome.orEmpty(),
                                    ).joinToString("/") { it.ifBlank { "-" }.replace('/', '|') }
                                    try {
                                        navController.navigate(path)
                                    } catch (e: IllegalArgumentException) {
                                        Log.e("TELA_PEDIDO", "Erro de navegação: ${e.message}")
                                        platform.message("Erro ao navegar para selecionar produto", long = false)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = if (isNovosPedido) clienteTemporario != null else isEditMode,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if ((isNovosPedido && clienteTemporario == null) || (!isNovosPedido && !isEditMode)) Color.Gray else Color(0xFF027DB8)
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) { Text("Selecionar Produto") }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Button(
                        onClick = { showBottomSheet = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF027DB8)),
                        shape = RoundedCornerShape(8.dp)
                    ) { Text("Ver Produtos Selecionados") }
                }
            }
            OutlinedTextField(
                value = observacoes,
                onValueChange = { if (isNovosPedido || isEditMode) observacoes = it },
                label = { Text("Observações") },
                modifier = Modifier.fillMaxWidth(),
                readOnly = !(isNovosPedido || isEditMode),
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
                if (produtosParaExibir.isEmpty()) {
                    Text("Nenhum produto selecionado.", color = Color.Gray)
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(produtosParaExibir) { produto ->
                            val precoOriginal = produto.prodPreco?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
                            val subtotal = precoOriginal * produto.quantidade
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
                                    Column {
                                        Text(
                                            text = produto.proDesc ?: "(sem nome)",
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = "Preço: ${formatCacheCurrency(precoOriginal)}",
                                            fontSize = 12.sp,
                                            color = Color.Gray
                                        )
                                        Text(
                                            text = "Qtd: ${formatOrderQuantity(produto.quantidade)}",
                                            fontSize = 12.sp,
                                            color = Color.Gray
                                        )
                                        Text(
                                            text = "Subtotal: ${formatCacheCurrency(subtotal)}",
                                            fontSize = 12.sp,
                                            color = Color.Black,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (isNovosPedido || isEditMode) {
                                        IconButton(
                                            onClick = {
                                                cadastroProdutoViewModel.updateProdutoSelecionado(produto.copy(quantidade = 0.0))
                                            }
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remover", tint = Color.Red)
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
                        Text(
                            text = "Total Original:",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = formatCacheCurrency(totalOriginal),
                            fontSize = 16.sp,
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
                                text = "Desconto (${descontoPercentual}%):",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = formatCacheCurrency(totalComDesconto),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Red
                            )
                        }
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

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Confirmar Exclusão") },
            text = { Text("Tem certeza que deseja excluir este pedido?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pedidoExistente?.let {
                            cadastroProdutoViewModel.removePedido(it.codigo)
                        }
                        showDeleteDialog = false
                        navController.popBackStack()
                    }
                ) {
                    Text("Excluir", color = Color.Red)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteDialog = false }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TipoVendaDropdown(
    onTipoVendaChange: (String) -> Unit,
    tipoAtual: String,
    enabled: Boolean = true
) {
    val options = listOf("Orçamento", "Venda PDV")
    var expanded by remember { mutableStateOf(false) }
    var selectedOptionText by remember { mutableStateOf(tipoAtual) }
    LaunchedEffect(tipoAtual) {
        selectedOptionText = tipoAtual
    }
    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { if (enabled) expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            readOnly = true,
            value = selectedOptionText,
            onValueChange = {},
            label = { Text("Tipo de venda") },
            trailingIcon = {
                if (enabled) {
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Expandir menu")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(),
            shape = RoundedCornerShape(8.dp),
            enabled = enabled,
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
        if (enabled) {
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.exposedDropdownSize()
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            selectedOptionText = option
                            onTipoVendaChange(when (option) {
                                "Orçamento" -> "0"
                                "Venda PDV" -> "2"
                                else -> "0"
                            })
                            expanded = false
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

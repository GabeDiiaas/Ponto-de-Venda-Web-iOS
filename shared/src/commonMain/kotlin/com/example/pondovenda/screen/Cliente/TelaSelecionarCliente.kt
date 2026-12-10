package com.example.pondovenda.screen.Cliente

import kotlinx.datetime.Clock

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties

import com.example.pondovenda.model.Cliente
import com.example.pondovenda.model.ClienteSelecionado
import com.example.pondovenda.viewmodel.CadastroProdutoViewModel
import com.example.pondovenda.viewmodel.ClienteViewModel
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaSelecionarCliente(
    navController: OrderNavigation,
    platform: OrderPlatform,
    locCodi: String,
    clienteViewModel: ClienteViewModel,
    cadastroProdutoViewModel: CadastroProdutoViewModel
) {
    val context = platform.context
    val clienteUiState by clienteViewModel.uiState.collectAsState()
    val searchText by clienteViewModel.searchQuery.collectAsState()
    var showFilterDialog by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf(clienteUiState.filterType) }
    val filterOptions = listOf("Nome", "CPF", "Código")
    val detalhesCarregados = remember { mutableStateOf(setOf<String>()) }

    val detalhesMap by clienteViewModel.detalhesMap.collectAsState()

    // ocorrencia 18 envio

    val lazyListState = rememberLazyListState()

    LaunchedEffect(Unit) {
        clienteViewModel.initialize(context)
    }

    LaunchedEffect(locCodi) {
        clienteViewModel.loadFirstPage(locCodi, context)
    }

    LaunchedEffect(lazyListState) {
        snapshotFlow {
            lazyListState.layoutInfo.visibleItemsInfo.map { it.index }
        }
            .distinctUntilChanged()
            .debounce(200)
            .collect { visibleIndices ->
                val lastIndex = visibleIndices.lastOrNull()
                if (lastIndex != null) {
                    clienteViewModel.requestNextPageIfNeeded(
                        lastVisibleIndex = lastIndex,
                        totalItems = clienteUiState.filteredClients.size
                    )
                }

                visibleIndices.forEach { index ->
                    clienteUiState.filteredClients.getOrNull(index)?.codCliente?.let { codCliente ->
                        clienteViewModel.fetchClienteDetalhes(codCliente)
                    }
                }
            }
    }

    Scaffold(

        topBar = {

            Column {

                TopAppBar(

                    title = {

                        Text(
                            text = "Selecione um Cliente",
                            fontSize = 18.sp,
                            color = Color.White,
                        )
                    },

                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF027DB8),
                        titleContentColor = Color.White
                    ),

                    navigationIcon = {

                        IconButton(
                            onClick = { navController.popBackStack() }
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
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Voltar",
                                    tint = Color.White
                                )
                            }
                        }
                    },

                    actions = {

                        TextButton(
                            onClick = { showFilterDialog = true },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = Color.White
                            )
                        ) {

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {

                                Icon(
                                    imageVector = Icons.Default.FilterList,
                                    contentDescription = "Filtro",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )

                                Spacer(modifier = Modifier.width(4.dp))

                                Text(
                                    text = "Filtro",
                                    color = Color.White,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF027DB8))
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 6.dp,
                            bottom = 14.dp
                        ),

                    horizontalArrangement = Arrangement.Center
                ) {

                    SearchBar(
                        query = searchText,
                        onQueryChange = { clienteViewModel.updateSearch(it) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        content = { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(Color(0xFFF4F6F8))
            ) {

                when {
                    clienteUiState.isLoading && clienteUiState.filteredClients.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Color(0xFF027DB8))
                        }
                    }

                    clienteUiState.error != null -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Erro ao carregar clientes: ${clienteUiState.error}",
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    clienteUiState.filteredClients.isEmpty() && !clienteUiState.isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (searchText.isNotBlank()) {
                                    "Nenhum cliente encontrado para '$searchText'"
                                } else {
                                    "Nenhum cliente cadastrado."
                                },
                                color = Color.Gray,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = lazyListState,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = clienteUiState.filteredClients,
                                key = { it.codCliente ?: it.hashCode().toString() }
                            ) { cliente ->

                                val codCliente = cliente.codCliente

                                LaunchedEffect(codCliente) {
                                    if (codCliente != null) {
                                        clienteViewModel.fetchClienteDetalhes(codCliente)
                                    }
                                }

                                // Pega do detalhesMap diretamente — recompõe assim que o detalhe chega
                                val clienteAtualizado = if (codCliente != null) {
                                    detalhesMap[codCliente] ?: cliente
                                } else cliente

                                val jaCarregado = codCliente != null && detalhesMap.containsKey(codCliente)

                                ClienteCardContent(
                                    cliente = clienteAtualizado,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            try {
                                                // ✅ Verifica status do cliente antes de selecionar
                                                val statusResult = clienteViewModel.verificarStatusCliente(clienteAtualizado.cliSitc)

                                                if (statusResult is ClienteViewModel.ClienteStatusResult.Bloqueado) {
                                                    // Mostra toast com a mensagem de bloqueio e não prossegue
                                                    platform.message("${statusResult.mensagem}", long = true)
                                                    return@clickable
                                                }

                                                val tel = clienteAtualizado.telefone1?.trim()?.ifEmpty { null }
                                                    ?: clienteAtualizado.telefone2?.trim()?.ifEmpty { null }

                                                val clienteSelecionado = ClienteSelecionado(
                                                    codigo = "Número do Pedido ${Clock.System.now().toEpochMilliseconds()}",
                                                    codigoCliente = clienteAtualizado.codCliente ?: "",
                                                    nome = clienteAtualizado.nomeCliente ?: "",
                                                    cliNome = clienteAtualizado.nomeCliente ?: "",
                                                    nomeFantasia = clienteAtualizado.nomeFantasia ?: "",
                                                    cpfOuCnpj = clienteAtualizado.cpf ?: "",
                                                    dataHora = "",
                                                    tipoVenda = "",
                                                    selectedProducts = emptyList(),
                                                    observacao = "",
                                                    email = clienteAtualizado.email,
                                                    telefone = tel,
                                                    cod = clienteAtualizado.codCliente,
                                                    cpf = clienteAtualizado.cpf,
                                                    uf = clienteAtualizado.uf ?: clienteAtualizado.unidadeCodNac,
                                                    endereco = clienteAtualizado.endereco,
                                                    numero = clienteAtualizado.clienteNume,
                                                    bairro = clienteAtualizado.clienteBair,
                                                    cep = clienteAtualizado.codCep,
                                                    municipio = clienteAtualizado.municipio,
                                                    contato = clienteAtualizado.contato,
                                                    inscricaoEstadual = clienteAtualizado.inscricaoEstadual,
                                                    tcbCodi = clienteAtualizado.tcbCodi,
                                                    tcbDesc = clienteAtualizado.tcbDesc
                                                )

                                                navController.previousBackStackEntry
                                                    ?.savedStateHandle
                                                    ?.set("clienteSelecionado", clienteSelecionado)

                                                navController.popBackStack()
                                            } catch (e: Exception) {
                                                Log.e("TELA_SELECIONAR_CLIENTE", "Erro: ${e.message}", e)
                                            }
                                        },
                                    footer = {
                                        if (!jaCarregado) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            LinearProgressIndicator(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(2.dp),
                                                color = Color(0xFF027DB8),
                                                trackColor = Color(0xFFE3F2FD)
                                            )
                                        }
                                    }
                                )
                            }
                            if (clienteUiState.isLoadingMore) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                color = Color(0xFF027DB8)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Carregando...",
                                                color = Color.Gray,
                                                fontSize = 14.sp
                                            )
                                        }
                                    }
                                }
                            }

                            if (!clienteUiState.hasMoreData &&
                                clienteUiState.clients.isNotEmpty() &&
                                searchText.isBlank()
                            ) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Todos os clientes foram carregados",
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

    if (showFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            modifier = Modifier
                .widthIn(max = 300.dp)
                .wrapContentWidth()
                .shadow(16.dp, RoundedCornerShape(20.dp))
                .background(Color.White, RoundedCornerShape(20.dp)),
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                tonalElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = null,
                        tint = Color(0xFF027DB8),
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "FILTRO",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF027DB8),
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = "Selecionar tipo",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF212121),
                        modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
                    )

                    filterOptions.forEach { option ->
                        val isSelected = selectedFilter == option
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedFilter = option }
                                .padding(vertical = 6.dp)
                                .background(
                                    color = if (isSelected) Color(0xFFE3F2FD) else Color(0xFFF5F5F5),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = Color(0xFF027DB8),
                                    unselectedColor = Color(0xFF757575)
                                ),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = option,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isSelected) Color(0xFF027DB8) else Color(0xFF424242)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { showFilterDialog = false },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF757575)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Cancelar", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = {
                                clienteViewModel.setFilterType(selectedFilter)
                                showFilterDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF027DB8),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            elevation = ButtonDefaults.buttonElevation(4.dp)
                        ) {
                            Text("Aplicar", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

@Preview
@Composable
fun TelaSelecionarClientePreview() {
    val clientes = listOf(
        Cliente(
            nomeCliente = "CLIENTE PARA SELECAO 1",
            cpf = "000.000.000-00",
            endereco = "RUA DE TESTE",
            unidadeCodNac = "CE",
            loccalizacaoCliente = "01",
            nomeFantasia = "FANTASIA SELECAO 1",
            email = "email@teste.com",
            Status = null,
            valorLimite = null,
            saldoLimite = null,
            descCliente = null,
            ramoCliente = null,
            codCliente = "000001",
            codCep = null,
            codComp = null,
            clienteBair = null,
            clienteNume = null,
            contato = null,
            telefone1 = "85999999999",
            telefone2 = null,
            cliSitc = null
        ),
        Cliente(
            nomeCliente = "CLIENTE PARA SELECAO 2",
            cpf = "111.111.111-11",
            endereco = "OUTRA RUA",
            unidadeCodNac = "RN",
            loccalizacaoCliente = "01",
            nomeFantasia = "FANTASIA SELECAO 2",
            email = null,
            Status = null,
            valorLimite = null,
            saldoLimite = null,
            descCliente = null,
            ramoCliente = null,
            codCliente = "000002",
            codCep = null,
            codComp = null,
            clienteBair = null,
            clienteNume = null,
            contato = null,
            telefone1 = null,
            telefone2 = null,
            cliSitc = null
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F6F8))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF027DB8))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = "Selecione um Cliente",
                color = Color.White,
                fontSize = 18.sp,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.FilterList,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "Filtro", color = Color.White, fontSize = 14.sp)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF027DB8))
                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            SearchBar(
                query = "",
                onQueryChange = {},
                modifier = Modifier.fillMaxWidth()
            )
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(clientes) { cliente ->
                ClienteCardContent(cliente = cliente)
            }

        }
    }

}

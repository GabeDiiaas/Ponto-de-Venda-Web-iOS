package com.example.pondovenda.screen.Cliente

import com.example.pondovenda.shared.platform.CacheEnvironment
import com.example.pondovenda.shared.ui.formatCatalogNumber
import org.jetbrains.compose.ui.tooling.preview.Preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.pondovenda.model.Cliente
import com.example.pondovenda.viewmodel.ClienteViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenClienteDetalhesContent(
    cpf: String, locCodi: String, cliSitc: String,
    context: CacheEnvironment, clienteViewModel: ClienteViewModel,
    onBack: () -> Unit, onMessage: (String) -> Unit,
    onNewOrder: ((Cliente?) -> Unit)? = null,
    drawer: @Composable (DrawerState) -> Unit,
) {
    val clienteUiState by clienteViewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var selectedTabIndex by remember { mutableStateOf(0) }
    val tabs = listOf("DADOS", "CONTATOS")
    var isSearchingRemote by remember { mutableStateOf(false) }
    var bloqueioMensagem by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { clienteViewModel.initialize(context) }
    LaunchedEffect(locCodi) { clienteViewModel.loadFirstPage(locCodi, context) }

    fun sanitizeCpf(cpfStr: String?): String? = cpfStr?.replace(Regex("[^0-9]"), "")?.trim()?.takeIf { it.isNotEmpty() }

    val identificadorLimpo = sanitizeCpf(cpf) ?: cpf
    var clienteSelecionado by remember { mutableStateOf<Cliente?>(null) }

    LaunchedEffect(identificadorLimpo, clienteUiState.clients, clienteUiState.isLoading) {
        if (clienteUiState.isLoading) return@LaunchedEffect
        val clienteLocal = clienteUiState.clients.find { it.cpf?.let { c -> sanitizeCpf(c) } == identificadorLimpo || it.codCliente?.trim() == identificadorLimpo || it.cpf == cpf }
        if (clienteLocal != null) clienteSelecionado = clienteLocal
        else if (!isSearchingRemote) {
            isSearchingRemote = true
            scope.launch {
                val clienteRemoto = clienteViewModel.buscarClientePorIdentificador(identificadorLimpo, locCodi)
                if (clienteRemoto != null) clienteSelecionado = clienteRemoto
                else withContext(Dispatchers.Main) { onMessage("Cliente não encontrado") }
                isSearchingRemote = false
            }
        }
    }

    LaunchedEffect(clienteSelecionado?.codCliente) { clienteSelecionado?.codCliente?.let { id -> clienteViewModel.fetchClienteDetalhes(id) } }

    fun formatarValor(valor: Double?): String = valor?.let { formatCatalogNumber(it, 2) } ?: "0,00"


    bloqueioMensagem?.let { mensagem ->
        AlertDialog(
            onDismissRequest = { bloqueioMensagem = null },
            modifier = Modifier
                .widthIn(max = 300.dp)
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
                        imageVector = Icons.Default.Block,
                        contentDescription = null,
                        tint = Color(0xFFC0392B),
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Acesso Negado",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF212121)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = mensagem,
                        fontSize = 15.sp,
                        color = Color(0xFF616161),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = { bloqueioMensagem = null },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFC0392B),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Entendido", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = false,
        drawerContent = { drawer(drawerState) }
    ) {
        Scaffold(
            topBar = {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF027DB8))
                ) {

                    TopAppBar(

                        title = {

                            Text(
                                text = (clienteSelecionado?.nomeCliente?.trim()
                                    ?: "DETALHES").uppercase(),
                                color = Color.White,
                                fontSize = 18.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },

                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent
                        ),

                        navigationIcon = {

                            IconButton(
                                onClick = onBack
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
                        }
                    )

                    if (onNewOrder != null) Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = 14.dp
                            )
                    ) {

                        Button(
                            onClick = {
                                val sitc = cliSitc.ifBlank { clienteSelecionado?.cliSitc }
                                val resultado = clienteViewModel.verificarStatusCliente(sitc)
                                when (resultado) {
                                    is ClienteViewModel.ClienteStatusResult.Bloqueado -> {
                                        bloqueioMensagem = resultado.mensagem
                                    }

                                    is ClienteViewModel.ClienteStatusResult.Liberado -> {
                                        onNewOrder(clienteSelecionado)
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),

                            shape = RoundedCornerShape(24.dp),

                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White
                            ),

                            elevation = ButtonDefaults.buttonElevation(
                                defaultElevation = 4.dp
                            )
                        ) {

                            Icon(
                                Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = Color(0xFF027DB8),
                                modifier = Modifier.size(20.dp)
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = "Criar Pedido",
                                color = Color(0xFF027DB8),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    TabRow(
                        selectedTabIndex = selectedTabIndex,

                        containerColor = Color(0xFF027DB8),

                        contentColor = Color.White,

                        indicator = { tabPositions ->

                            TabRowDefaults.SecondaryIndicator(
                                Modifier.tabIndicatorOffset(
                                    tabPositions[selectedTabIndex]
                                ),
                                color = Color.White
                            )
                        },

                        divider = {}
                    ) {

                        tabs.forEachIndexed { index, title ->

                            Tab(

                                selected = selectedTabIndex == index,

                                onClick = {
                                    selectedTabIndex = index
                                },

                                text = {

                                    Text(
                                        text = title,
                                        fontWeight = if (selectedTabIndex == index)
                                            FontWeight.Bold
                                        else
                                            FontWeight.Normal,
                                        fontSize = 14.sp
                                    )
                                }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            LazyColumn(modifier = Modifier.fillMaxSize().background(Color(0xFFF4F6F8)).padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (selectedTabIndex) {
                    0 -> clienteSelecionado?.let { cliente ->
                        item {
                            SectionHeader("INFORMAÇÕES DO CLIENTE")
                            DetailCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(color = Color(0xFFE3F2FD), shape = RoundedCornerShape(8.dp), modifier = Modifier.size(36.dp)) {
                                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Business, null, tint = Color(0xFF027DB8), modifier = Modifier.size(20.dp)) }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text((cliente.nomeFantasia?.trim() ?: "NOME FANTASIA").uppercase(), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
                                        Text((cliente.nomeCliente?.trim() ?: "Razão Social").uppercase(), fontSize = 12.sp, color = Color.Gray)
                                    }
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = Color(0xFFEEEEEE))
                                RowDetail(Icons.Default.Description, "CPF/CNPJ", cliente.cpf ?: "---")
                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFEEEEEE))
                                RowDetail(Icons.Default.Info, "CÓDIGO", cliente.codCliente ?: "---")
                            }
                        }
                        item {
                            SectionHeader("SITUAÇÃO FINANCEIRA")
                            DetailCard {
                                FinanceDetail(Icons.Default.MoneyOff, "Limites de crédito", "R$ ${formatarValor(cliente.valorLimite)}")
                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFEEEEEE))
                                FinanceDetail(Icons.Default.MonetizationOn, "Saldo disponível", "R$ ${formatarValor(cliente.saldoLimite)}")
                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFEEEEEE))
                                FinanceDetail(Icons.Default.Block, "Status da conta", (cliente.descCliente ?: "---").uppercase(), valueColor = Color(0xFF027DB8))
                            }
                        }
                    }
                    1 -> clienteSelecionado?.let { cliente ->
                        item {
                            SectionHeader("LOCALIZAÇÃO E CONTATOS")
                            DetailCard {
                                RowDetail(Icons.Default.LocationOn, "ENDEREÇO COMPLETO", buildString {
                                    append(cliente.endereco?.trim() ?: "Não informado")
                                    cliente.clienteNume?.trim()?.takeIf { it.isNotEmpty() }?.let { append(", Nº $it") }
                                    cliente.clienteBair?.trim()?.takeIf { it.isNotEmpty() }?.let { append("\nBairro: $it") }
                                    cliente.codCep?.trim()?.takeIf { it.isNotEmpty() }?.let { append(" - CEP: $it") }
                                }.uppercase(), isMultiline = true)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFEEEEEE))
                                RowDetail(Icons.Default.Person, "NOME PARA CONTATO", (cliente.contato ?: "Não informado").uppercase())
                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFEEEEEE))
                                RowDetail(Icons.Default.Phone, "TELEFONES", listOfNotNull(cliente.telefone1, cliente.telefone2).filter { it.isNotBlank() }.joinToString(" / ").ifBlank { "Não informado" })
                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFEEEEEE))
                                RowDetail(Icons.Default.Email, "E-MAIL", (cliente.email ?: "Não informado").uppercase())
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(text: String) {
    Text(text, color = Color(0xFF027DB8), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
}

@Composable
fun DetailCard(content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(12.dp), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun RowDetail(icon: ImageVector, label: String, value: String, isMultiline: Boolean = false, valueColor: Color = Color.Black, valueBold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = if (isMultiline) Alignment.Top else Alignment.CenterVertically) {
        Surface(color = Color(0xFFE3F2FD), shape = RoundedCornerShape(8.dp), modifier = Modifier.size(32.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color(0xFF027DB8), modifier = Modifier.size(18.dp)) }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(label.uppercase(), fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
            Text(value, fontSize = 14.sp, fontWeight = if (valueBold) FontWeight.Bold else FontWeight.Medium, color = valueColor, lineHeight = if (isMultiline) 20.sp else 14.sp)
        }
    }
}

@Composable
fun FinanceDetail(icon: ImageVector, label: String, value: String, valueColor: Color = Color.Black) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(color = Color(0xFFE3F2FD), shape = RoundedCornerShape(8.dp), modifier = Modifier.size(32.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color(0xFF027DB8), modifier = Modifier.size(18.dp)) }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color(0xFF424242))
        }
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Preview
@Composable
fun ScreenClienteDetalhesPreview() {
    MaterialTheme {
        Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF4F6F8)).padding(16.dp)) {
            SectionHeader("EXEMPLO DE PREVIEW")
            DetailCard {
                RowDetail(Icons.Default.Business, "CLIENTE", "EMPRESA DE TESTE LTDA")
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFEEEEEE))
                RowDetail(Icons.Default.LocationOn, "ENDEREÇO", "RUA TESTE, 123 - CENTRO", isMultiline = true)
            }
        }
    }
}

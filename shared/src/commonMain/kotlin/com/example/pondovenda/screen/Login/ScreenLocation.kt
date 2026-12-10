package com.example.pondovenda.screen.Login

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pondovenda.model.LocalizationUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class LocalizationUiState(
    val isLoading: Boolean = false,
    val localizations: List<LocalizationUser> = emptyList(),
    val error: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalizationScreenContent(
    locCodi: String? = null,
    empCodi: String? = null,
    cxaCodi: String? = null,
    venCodi: String? = null,
    usCD: String? = null,
    carregarLocalizacoes: suspend (String?, String, String, String, String) -> LocalizacoesResult,
    onItemClick: suspend (LocalizationUser, String, String, String, String) -> Unit
) {
    val uiState = remember { mutableStateOf(LocalizationUiState(isLoading = true)) }
    val scope = rememberCoroutineScope()
    var sincronizando by remember { mutableStateOf(false) }
    var erroSincronizacao by remember { mutableStateOf(false) }

    val fEmp = empCodi?.trim()?.padStart(3, '0') ?: "001"
    val fCxa = cxaCodi?.trim()?.padStart(3, '0') ?: "201"
    val fVen = venCodi?.trim()?.padStart(3, '0') ?: "003"
    val fUs  = usCD?.trim()?.padStart(3, '0') ?: "201"

    fun selecionarLoja(loja: LocalizationUser) {
        if (sincronizando) return
        sincronizando = true
        scope.launch {
            try {
                onItemClick(loja, fEmp, fCxa, fVen, fUs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                erroSincronizacao = true
                sincronizando = false
            }
        }
    }

    LaunchedEffect(locCodi) {
        val localizacaoRestrita = locCodi?.trim()?.takeIf { it.isNotBlank() }
            ?.padStart(3, '0')?.takeUnless { it == "000" }
        try {
            val response = carregarLocalizacoes(localizacaoRestrita, fEmp, fUs, fCxa, fVen)
            if (response.status in 200..299) {
                val localizacoes = response.localizacoes.filter {
                    it.isAtiva() && it.deveExibirNoApp() &&
                        (localizacaoRestrita == null || it.codigo.trim().padStart(3, '0') == localizacaoRestrita)
                }
                uiState.value = LocalizationUiState(localizations = localizacoes)
                localizacoes.singleOrNull()?.let(::selecionarLoja)
            } else if (response.status == 404) {
                uiState.value = LocalizationUiState()
            } else {
                uiState.value = LocalizationUiState(error = "Erro ao carregar as localizações.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            uiState.value = LocalizationUiState(error = "Erro de conexão ao carregar as localizações.")
        }
    }

    if (erroSincronizacao) {
        AlertDialog(
            onDismissRequest = { erroSincronizacao = false },
            title = { Text("Falha na sincronização") },
            text = { Text("Verifique a conexão e selecione a loja novamente.") },
            confirmButton = {
                TextButton(onClick = { erroSincronizacao = false }) { Text("OK") }
            }
        )
    }

    Scaffold(
        topBar = {
            if (!uiState.value.isLoading && !sincronizando) {
                TopAppBar(
                    title = { Text("Selecione a Loja", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF027DB8))
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding).background(Color(0xFFF4F6F8))) {
            if (sincronizando) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = Color(0xFF027DB8))
                    Text("Sincronizando dados da loja...")
                }
            } else if (uiState.value.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Color(0xFF027DB8))
            } else if (uiState.value.localizations.isEmpty()) {
                Text(
                    uiState.value.error ?: "Nenhuma localização disponível para este usuário.",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(16.dp)
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.value.localizations) { loc ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable(enabled = !sincronizando) {
                                selecionarLoja(loc)
                            },
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(loc.nome.uppercase(), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(loc.nomeFantasia.uppercase(), fontSize = 13.sp, color = Color.Gray)
                                Text(loc.endereco.uppercase(), fontSize = 12.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            }
        }
    }
}

data class LocalizacoesResult(val status: Int, val localizacoes: List<LocalizationUser>)

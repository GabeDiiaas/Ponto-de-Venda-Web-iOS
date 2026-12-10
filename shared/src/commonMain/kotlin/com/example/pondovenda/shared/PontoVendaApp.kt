package com.example.pondovenda.shared

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.pondovenda.model.LocalizationResponse
import com.example.pondovenda.model.LocalizationUser
import com.example.pondovenda.model.LoginRequest
import com.example.pondovenda.model.LoginResponse
import com.example.pondovenda.model.SessionManager
import com.example.pondovenda.model.UsuarioAutenticado
import com.example.pondovenda.screen.Login.LocalizationScreenContent
import com.example.pondovenda.screen.Login.LocalizacoesResult
import com.example.pondovenda.screen.Login.ScreenLoginContent
import com.example.pondovenda.shared.network.PontoVendaApi
import com.example.pondovenda.network.catalog.CatalogApiClient
import com.example.pondovenda.shared.platform.CacheEnvironment
import com.example.pondovenda.shared.platform.preferences
import com.example.pondovenda.viewmodel.ClienteViewModel
import com.example.pondovenda.viewmodel.ProdutoViewModel
import com.example.pondovenda.viewmodel.SyncViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private val json = Json { ignoreUnknownKeys = true }

internal interface CredentialVault {
    fun read(): String?
    fun save(value: String): Boolean
    fun clear()
}

@Composable
internal fun PontoVendaApp(
    vault: CredentialVault,
    context: CacheEnvironment,
    clients: ClienteViewModel,
    products: ProdutoViewModel,
    sync: SyncViewModel,
    storeContent: @Composable (LocalizationUser, UsuarioAutenticado, onLogout: () -> Unit) -> Unit,
) {
    var user by remember { mutableStateOf<UsuarioAutenticado?>(null) }
    var store by remember { mutableStateOf<LocalizationUser?>(null) }
    val api = CatalogApiClient.transport

    MaterialTheme {
        Surface {
            val selectedStore = store
            val loggedInUser = user
            when {
                selectedStore != null && loggedInUser != null -> storeContent(selectedStore, loggedInUser) {
                    store = null
                    user = null
                    SessionManager.clearToken()
                    SessionManager.clearInstancia()
                    sync.clearSyncTimestamp()
                }
                loggedInUser != null -> LocalizationScreenContent(
                    locCodi = loggedInUser.locCodi,
                    empCodi = loggedInUser.empCodi,
                    cxaCodi = loggedInUser.cxaCodi,
                    venCodi = loggedInUser.venCodi,
                    usCD = loggedInUser.usCd,
                    carregarLocalizacoes = { loc, emp, uid, cxa, ven ->
                        val result = api.getLocalizationUser(loc, emp, uid, cxa, ven, instancia = SessionManager.getInstancia())
                        LocalizacoesResult(
                            result.status,
                            if (result.isSuccess) json.decodeFromString<LocalizationResponse>(result.rawBody).localizacao else emptyList(),
                        )
                    },
                    onItemClick = { selected, _, register, seller, _ ->
                        val loc = selected.codigo.trim()
                        clients.initialize(context)
                        products.initialize(context, cxaCodi = register, venCodi = seller)
                        val loadedClients = clients.loadFirstPage(loc, context, forceRefresh = true)
                        val loadedProducts = products.loadFirstPage(context, forceRefresh = true, locCodi = loc)
                        check(loadedClients && loadedProducts)
                        sync.updateSyncTimestamp()
                        context.preferences("user_data").edit()
                            .putString("loc_codi", loc)
                            .putString("loc_nome", selected.nome)
                            .putString("loc_nome_fantasia", selected.nomeFantasia)
                            .putString("loc_tab_prec_transf", selected.locTabPrecTransf)
                            .putString("loc_uf", selected.uf)
                            .putString("nome", loggedInUser.nome)
                            .putString("email", loggedInUser.email)
                            .putString("emp_codi", loggedInUser.empCodi)
                            .putString("tipo_venda", loggedInUser.tipoVenda)
                            .putString("parametro_valid", loggedInUser.parametroValid)
                            .putString("cxa_codi", register)
                            .putString("ven_codi", seller)
                            .putString("us_cd", loggedInUser.usCd)
                            .putString("instancia", SessionManager.getInstancia())
                            .apply()
                        store = selected
                    },
                )
                else -> SharedLogin(api, vault) { response ->
                    user = response.usuario
                    SessionManager.saveToken(requireNotNull(response.token).trim())
                    SessionManager.saveInstancia(response.instancia)
                }
            }
        }
    }
}

@Composable
private fun SharedLogin(api: PontoVendaApi, vault: CredentialVault, onLogin: (LoginResponse) -> Unit) {
    var conta by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var senha by remember { mutableStateOf("") }
    var senhaVisivel by remember { mutableStateOf(false) }
    var salvarDados by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(vault) {
        runCatching { vault.read()?.let { json.decodeFromString<LoginRequest>(it) } }.getOrNull()?.let {
            conta = it.conta
            email = it.email
            senha = it.senha
            salvarDados = true
        }
    }

    ScreenLoginContent(
        conta, { if (it.length <= 100) conta = it },
        email, { if (it.length <= 60) email = it },
        senha, { senha = it },
        senhaVisivel, { senhaVisivel = !senhaVisivel },
        salvarDados, { salvarDados = it; if (!it) vault.clear() },
        loading,
        onLoginClick = login@{
            if (loading) return@login
            if (conta.isBlank() || email.isBlank() || senha.isBlank()) {
                error = "Preencha todos os campos."
                return@login
            }
            val request = json.encodeToString(LoginRequest.serializer(), LoginRequest(conta.trim(), email.trim(), senha))
            loading = true
            scope.launch {
                try {
                    val response = api.login(request)
                    if (!response.isSuccess) {
                        val message = runCatching {
                            (json.parseToJsonElement(response.rawBody) as? JsonObject)?.get("erro") as? JsonPrimitive
                        }.getOrNull()?.contentOrNull?.takeIf(String::isNotBlank)
                        error = if (response.status == 401) "Conta, e-mail ou senha incorretos."
                            else message ?: "Falha ao autenticar (${response.status})."
                        return@launch
                    }
                    val session = json.decodeFromString<LoginResponse>(response.rawBody)
                    val login = session.usuario
                    if (login == null || listOf(
                            session.token, session.instancia, login.usCd, login.empCodi,
                            login.locCodi, login.cxaCodi, login.venCodi,
                        ).any { it.isNullOrBlank() }) {
                        error = "A autenticação não retornou uma sessão válida."
                        return@launch
                    }
                    if (salvarDados && !vault.save(request)) {
                        error = "Não foi possível salvar os dados de acesso."
                        return@launch
                    }
                    senha = ""
                    onLogin(session)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    error = "Falha ao autenticar. Verifique a conexão e tente novamente."
                } finally {
                    loading = false
                }
            }
        },
        showDialog = error != null,
        errorMessage = error,
        onDialogDismiss = { error = null },
    )
}

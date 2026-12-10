package com.example.pondovenda.screen.Login

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.pondovenda.model.SessionManager
import com.example.pondovenda.network.ApiClient
import com.example.pondovenda.model.LoginRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun ScreenLoginAlternative(
    onLoginSuccess: (String, String, String, String, String) -> Unit
) {
    var conta by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var senha by remember { mutableStateOf("") }
    var senhaVisivel by remember { mutableStateOf(false) }
    var salvarDados by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val armazenamento = remember(context) { CredenciaisSalvas(context) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        SessionManager.clearToken()
        SessionManager.clearInstancia()
        context.getSharedPreferences("Credenciais", Context.MODE_PRIVATE).edit()
            .remove("conta").remove("email").remove("senha").apply()
        runCatching { armazenamento.ler() }.getOrNull()?.let {
            conta = it.conta
            email = it.email
            senha = it.senha
            salvarDados = true
        }
    }

    ScreenLoginContent(
        conta = conta,
        onContaChange = { if (it.length <= 100) conta = it },
        email = email,
        onEmailChange = { if (it.length <= 60) email = it },
        senha = senha,
        onSenhaChange = { senha = it },
        senhaVisivel = senhaVisivel,
        onSenhaVisivelToggle = { senhaVisivel = !senhaVisivel },
        salvarDados = salvarDados,
        onSalvarDadosChange = {
            salvarDados = it
            if (!it) armazenamento.apagar()
        },
        isLoading = isLoading,
        onLoginClick = {
            if (!isLoading) {
                if (conta.isBlank() || email.isBlank() || senha.isBlank()) {
                    errorMessage = "Preencha todos os campos."
                } else if (!Conectividade(context)) {
                    errorMessage = "Sem conexão com a internet. Verifique seu Wi-Fi ou dados móveis."
                } else {
                    val credenciais = LoginRequest(conta.trim(), email.trim(), senha)
                    isLoading = true
                    errorMessage = null
                    coroutineScope.launch {
                        try {
                            val response = ApiClient.apiService.login(credenciais)
                            if (!response.isSuccessful) {
                                errorMessage = when (response.code()) {
                                    401 -> "Conta, e-mail ou senha incorretos."
                                    else -> response.errorBody()?.let { body ->
                                        runCatching { JSONObject(body.string()).optString("erro") }
                                            .getOrNull()?.takeIf { it.isNotBlank() }
                                    } ?: "Falha ao autenticar (${response.code()})."
                                }
                                return@launch
                            }

                            val sessao = response.body()
                            val usuario = sessao?.usuario
                            val token = sessao?.token.orEmpty().trim()
                            val instancia = sessao?.instancia.orEmpty().trim()
                            val usCd = usuario?.usCd.orEmpty().trim()
                            val empCodi = usuario?.empCodi.orEmpty().trim()
                            val locCodi = usuario?.locCodi.orEmpty().trim()
                            val cxaCodi = usuario?.cxaCodi.orEmpty().trim()
                            val venCodi = usuario?.venCodi.orEmpty().trim()
                            if (usuario == null || listOf(token, instancia, usCd, empCodi, cxaCodi, venCodi).any { it.isBlank() }) {
                                errorMessage = "A autenticação não retornou uma sessão válida."
                                return@launch
                            }

                            context.getSharedPreferences("user_data", Context.MODE_PRIVATE).edit()
                                .putString("email", usuario.email.orEmpty().ifBlank { credenciais.email })
                                .putString("nome", usuario.nome.orEmpty().trim())
                                .putString("conta", credenciais.conta)
                                .putString("loc_codi", locCodi)
                                .putString("tipo_venda", usuario.tipoVenda.orEmpty().trim())
                                .putString("parametro_valid", usuario.parametroValid.orEmpty().trim())
                                .putString("emp_codi", empCodi)
                                .putString("cxa_codi", cxaCodi)
                                .putString("ven_codi", venCodi)
                                .putString("us_cd", usCd)
                                .putString("instancia", instancia)
                                .remove("instancia_hash")
                                .remove("senha")
                                .apply()
                            if (salvarDados) {
                                val salvou = withContext(Dispatchers.IO) {
                                    runCatching { armazenamento.salvar(credenciais) }.isSuccess
                                }
                                if (!salvou) {
                                    Toast.makeText(context, "Não foi possível salvar os dados de acesso.", Toast.LENGTH_LONG).show()
                                }
                            }
                            SessionManager.saveInstancia(instancia)
                            SessionManager.saveToken(token)
                            senha = ""
                            onLoginSuccess(locCodi, empCodi, cxaCodi, venCodi, usCd)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            errorMessage = when (e) {
                                is UnknownHostException -> "Sem conexão com o servidor."
                                is SocketTimeoutException -> "Tempo de resposta esgotado."
                                is IOException -> "Erro de conexão. Verifique sua internet."
                                else -> "Falha ao autenticar. Tente novamente."
                            }
                        } finally {
                            isLoading = false
                        }
                    }
                }
            }
        },
        showDialog = errorMessage != null,
        errorMessage = errorMessage,
        onDialogDismiss = { errorMessage = null }
    )
}

fun Conectividade(context: Context): Boolean {
    val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = connectivityManager.activeNetwork ?: return false
    val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

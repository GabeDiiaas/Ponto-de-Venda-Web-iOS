import android.os.Build
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.annotation.RequiresApi
import androidx.camera.core.ExperimentalGetImage
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.pondovenda.CacheManager
import com.example.pondovenda.screen.AndroidOrderNavigation
import com.example.pondovenda.screen.AndroidOrderPlatform
import com.example.pondovenda.model.SessionManager
import com.example.pondovenda.screen.Cliente.ScreenCliente
import com.example.pondovenda.screen.Cliente.ScreenClienteDetalhes
import com.example.pondovenda.screen.Cliente.TelaSelecionarCliente
import com.example.pondovenda.screen.Login.ScreenLoginAlternative
import com.example.pondovenda.screen.Pedido
import com.example.pondovenda.screen.Produto.ScreenProduto
import com.example.pondovenda.screen.Produto.ScreenProdutoDetalhes
import com.example.pondovenda.screen.Produto.TelaSelecionarProduto
import com.example.pondovenda.screen.Produto.ScreenEditarProdutoSelecionado
import com.example.pondovenda.screen.TelaAdicionarProduto
import com.example.pondovenda.screen.Login.LocalizationScreen
import com.example.pondovenda.viewmodel.ClienteViewModel
import com.example.pondovenda.viewmodel.ProdutoViewModel
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.pondovenda.screen.CadastroProductoScreen
import com.example.pondovenda.screen.Opcoes
import com.example.pondovenda.screen.Produto.ScreenImageZoom
import com.example.pondovenda.util.normalizarProCodi
import com.example.pondovenda.viewmodel.CadastroProdutoViewModel
import com.example.pondovenda.viewmodel.SyncViewModel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive


@ExperimentalGetImage
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val orderNavigation = remember(navController) { AndroidOrderNavigation(navController) }
    val orderPlatform = remember(context) { AndroidOrderPlatform(context) }
    var isInitialized by remember { mutableStateOf(false) }
    var drawerOpenedOnce by rememberSaveable { mutableStateOf(false) }

    // ✅ ViewModels compartilhados
    val produtoViewModel: ProdutoViewModel = viewModel()
    val cadastroProdutoViewModel: CadastroProdutoViewModel =
        viewModel(LocalContext.current as ComponentActivity)

    val clienteViewModel: ClienteViewModel = viewModel()
    val syncViewModel: SyncViewModel = remember { SyncViewModel(context) } // ✅ Instância única

    LaunchedEffect(Unit) {
        CacheManager.initialize(context)
        produtoViewModel.initialize(context)
        clienteViewModel.initialize(context)
        isInitialized = true
    }

    if (!isInitialized) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    NavHost(navController = navController, startDestination = "login") {
        composable("login") {
            ScreenLoginAlternative(
                onLoginSuccess = { locCodi, empCodi, cxaCodi, venCodi, usCD ->
                    navController.navigate(
                        "localizacao?locCodi=${android.net.Uri.encode(locCodi)}" +
                            "&empCodi=${android.net.Uri.encode(empCodi)}&cxaCodi=${android.net.Uri.encode(cxaCodi)}" +
                            "&venCodi=${android.net.Uri.encode(venCodi)}&usCD=${android.net.Uri.encode(usCD)}"
                    ) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(
            route = "localizacao?locCodi={locCodi}&empCodi={empCodi}&cxaCodi={cxaCodi}&venCodi={venCodi}&usCD={usCD}",
            arguments = listOf(
                navArgument("locCodi") { type = NavType.StringType; nullable = true },
                navArgument("empCodi") { type = NavType.StringType; nullable = true },
                navArgument("cxaCodi") { type = NavType.StringType; nullable = true },
                navArgument("venCodi") { type = NavType.StringType; nullable = true },
                navArgument("usCD") { type = NavType.StringType; nullable = true }
            )
        ) { backStackEntry ->
            val locCodi = backStackEntry.arguments?.getString("locCodi")?.trim() ?: "001"
            val empCodi = backStackEntry.arguments?.getString("empCodi")?.trim()?.padStart(3, '0') ?: "001"
            val cxaCodi = backStackEntry.arguments?.getString("cxaCodi")?.trim()?.padStart(3, '0') ?: "201"
            val venCodi = backStackEntry.arguments?.getString("venCodi")?.trim()?.padStart(3, '0') ?: "003"
            val usCD = backStackEntry.arguments?.getString("usCD")?.trim()?.padStart(3, '0') ?: "201"

            LocalizationScreen(
                locCodi = locCodi,
                empCodi = empCodi,
                cxaCodi = cxaCodi,
                venCodi = venCodi,
                usCD = usCD,
                onItemClick = { localization, empCodiParam, cxaCodiParam, venCodiParam, usCDParam ->
                    val codigoLocal = localization.codigo.trim()
                    val clientesSincronizados = clienteViewModel.loadFirstPage(codigoLocal, context, forceRefresh = true)
                    currentCoroutineContext().ensureActive()
                    val produtosSincronizados = produtoViewModel.loadFirstPage(
                        context, forceRefresh = true, locCodi = codigoLocal
                    )
                    currentCoroutineContext().ensureActive()
                    check(clientesSincronizados && produtosSincronizados)
                    syncViewModel.updateSyncTimestamp()
                    val sharedPrefs = context.getSharedPreferences("user_data", android.content.Context.MODE_PRIVATE)
                    val usNome = sharedPrefs.getString("nome", "") ?: ""

                    // ✅ Salva nas SharedPreferences para persistir entre navegações
                    sharedPrefs.edit()
                        .putString("loc_codi", localization.codigo.trim())
                        .putString("loc_nome", localization.nome)
                        .putString("loc_nome_fantasia", localization.nomeFantasia)
                        .putString("loc_tab_prec_transf", localization.locTabPrecTransf ?: "")
                        .putString("loc_uf", localization.uf ?: "")
                        .apply()

                    cadastroProdutoViewModel.setParametros(
                        locCodi         = localization.codigo.trim(),
                        empCodi         = empCodiParam,
                        cxaCodi         = cxaCodiParam,
                        venCodi         = venCodiParam,
                        usCD            = usCDParam,
                        usNome          = usNome,
                        locNome         = localization.nome,
                        locNomeFantasia = localization.nomeFantasia,
                        locTabPrecTransf = localization.locTabPrecTransf,
                        locUF           = localization.uf ?: "",
                        instancia       = sharedPrefs.getString("instancia", "") ?: ""
                    )
                    navController.navigate(
                        "cadastro_produto/${localization.codigo.trim()}/$empCodiParam/$cxaCodiParam/$venCodiParam/$usCDParam"
                    ) {
                        popUpTo("login") { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(
            route = "cadastro_produto/{locCodi}/{empCodi}/{cxaCodi}/{venCodi}/{usCD}",
            arguments = listOf(
                navArgument("locCodi") { type = NavType.StringType },
                navArgument("empCodi") { type = NavType.StringType },
                navArgument("cxaCodi") { type = NavType.StringType },
                navArgument("venCodi") { type = NavType.StringType },
                navArgument("usCD") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val locCodi = backStackEntry.arguments?.getString("locCodi") ?: "001"
            val empCodi = backStackEntry.arguments?.getString("empCodi") ?: ""
            val cxaCodi = backStackEntry.arguments?.getString("cxaCodi") ?: ""
            val venCodi = backStackEntry.arguments?.getString("venCodi") ?: ""
            val usCD = backStackEntry.arguments?.getString("usCD") ?: ""

            val sharedPrefs = context.getSharedPreferences("user_data", android.content.Context.MODE_PRIVATE)
            val usNome = sharedPrefs.getString("nome", "") ?: "" // ← ADD
            val locTabPrecTransf = sharedPrefs.getString("loc_tab_prec_transf", "")
            val locUF = sharedPrefs.getString("loc_uf", "") ?: ""
            val instancia = sharedPrefs.getString("instancia", "") ?: ""
            SessionManager.saveInstancia(instancia)
            val userName = try {
                navController.getBackStackEntry("login").savedStateHandle.get<String>("userName")
            } catch (e: Exception) {
                sharedPrefs.getString("nome", "Usuário Não Identificado")
            } ?: "Usuário Não Identificado"

            cadastroProdutoViewModel.setParametros(
                locCodi = locCodi,
                empCodi = empCodi,
                cxaCodi = cxaCodi,
                venCodi = venCodi,
                usCD = usCD,
                usNome = usNome,
                locTabPrecTransf = locTabPrecTransf,
                locUF = locUF,
                instancia = instancia
            )

            CadastroProductoScreen(
                navController = navController,
                drawerState = drawerState,
                scope = scope,
                userName = userName,
                viewModel = cadastroProdutoViewModel,
                syncViewModel = syncViewModel, // ✅ Passa SyncViewModel
                drawerOpenedOnce = drawerOpenedOnce,
                onDrawerOpened = { drawerOpenedOnce = true }
            )
        }

        composable(
            route = "telaAdicionarProduto/{locCodi}/{empCodi}/{cxaCodi}/{venCodi}/{usCD}",
            arguments = listOf(
                navArgument("locCodi") { type = NavType.StringType },
                navArgument("empCodi") { type = NavType.StringType },
                navArgument("cxaCodi") { type = NavType.StringType },
                navArgument("venCodi") { type = NavType.StringType },
                navArgument("usCD") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val locCodi = backStackEntry.arguments?.getString("locCodi") ?: "001"
            val empCodi = backStackEntry.arguments?.getString("empCodi") ?: ""
            val cxaCodi = backStackEntry.arguments?.getString("cxaCodi") ?: ""
            val venCodi = backStackEntry.arguments?.getString("venCodi") ?: ""
            val usCD = backStackEntry.arguments?.getString("usCD") ?: ""

            val sharedPrefs = context.getSharedPreferences("user_data", android.content.Context.MODE_PRIVATE)
            val usNome = sharedPrefs.getString("nome", "") ?: "" // ← ADD
            val locTabPrecTransf = sharedPrefs.getString("loc_tab_prec_transf", "")
            val locUF = sharedPrefs.getString("loc_uf", "") ?: ""
            val instancia = sharedPrefs.getString("instancia", "") ?: ""
            SessionManager.saveInstancia(instancia)

            cadastroProdutoViewModel.setParametros(
                locCodi = locCodi,
                empCodi = empCodi,
                cxaCodi = cxaCodi,
                venCodi = venCodi,
                usCD = usCD,
                usNome = usNome,
                locTabPrecTransf = locTabPrecTransf,
                locUF = locUF,
                instancia = instancia
            )

            TelaAdicionarProduto(
                navController = orderNavigation,
                platform = orderPlatform,
                cadastroProdutoViewModel = cadastroProdutoViewModel
            )
        }

        // DEPOIS — adiciona recuperarPendente como argumento opcional
        composable(
            route = "selecionar_produto/{locCodi}/{tabelaPrecoIndex}/{parPrecoQt}/{tipoVenda}/{venCodi}" +
                    "/{locNomeFantasia}/{userName}/{telefoneCliente}/{codigoCliente}/{nomeCliente}?recuperarPendente={recuperarPendente}",
            arguments = listOf(
                navArgument("locCodi") { type = NavType.StringType },
                navArgument("tabelaPrecoIndex") { type = NavType.StringType },
                navArgument("parPrecoQt") { type = NavType.StringType; defaultValue = "" },
                navArgument("tipoVenda") { type = NavType.StringType; defaultValue = "0" },
                navArgument("venCodi") { type = NavType.StringType; defaultValue = "" },
                navArgument("locNomeFantasia") { type = NavType.StringType; defaultValue = "" },
                navArgument("userName") { type = NavType.StringType; defaultValue = "" },
                navArgument("telefoneCliente") { type = NavType.StringType; defaultValue = "" },
                navArgument("codigoCliente") { type = NavType.StringType; defaultValue = "" },
                navArgument("nomeCliente") { type = NavType.StringType; defaultValue = "" },
                navArgument("recuperarPendente") { type = NavType.BoolType; defaultValue = false }
            )
        ) { backStackEntry ->
            val locCodi          = backStackEntry.arguments?.getString("locCodi") ?: "001"
            val tabelaPrecoIndex = backStackEntry.arguments?.getString("tabelaPrecoIndex") ?: "1"
            val parPrecoQt       = backStackEntry.arguments?.getString("parPrecoQt") ?: ""
            val tipoVenda        = backStackEntry.arguments?.getString("tipoVenda") ?: "0"
            val venCodi          = backStackEntry.arguments?.getString("venCodi") ?: ""
            val userName         = backStackEntry.arguments?.getString("userName") ?: ""
            val telefoneCliente  = backStackEntry.arguments?.getString("telefoneCliente") ?: ""
            val locNomeFantasia  = backStackEntry.arguments?.getString("locNomeFantasia")
                ?.replace("|", "/")
                ?.replace("_", " ") ?: ""
            val codigoCliente    = backStackEntry.arguments?.getString("codigoCliente")
                ?.replace("|", "/") ?: ""
            val nomeCliente      = backStackEntry.arguments?.getString("nomeCliente")
                ?.replace("|", "/") ?: ""
            val recuperarPendente = backStackEntry.arguments?.getBoolean("recuperarPendente") ?: false

            TelaSelecionarProduto(
                navController = orderNavigation,
                platform = orderPlatform,
                locCodi                  = locCodi,
                tabelaPrecoIndex         = tabelaPrecoIndex,
                parPrecoQt               = parPrecoQt,
                tipoVenda                = tipoVenda,
                venCodi                  = venCodi,
                locNomeFantasia          = locNomeFantasia,
                userName                 = userName,
                telefoneCliente          = telefoneCliente,
                codigoCliente            = codigoCliente,
                nomeCliente              = nomeCliente,
                recuperarPendente        = recuperarPendente,
                produtoViewModel         = produtoViewModel,
                cadastroProdutoViewModel = cadastroProdutoViewModel
            )
        }

        composable(
            route = "selecionar_cliente/{locCodi}",
            arguments = listOf(navArgument("locCodi") { type = NavType.StringType })
        ) { backStackEntry ->
            val locCodi = backStackEntry.arguments?.getString("locCodi") ?: "001"
            TelaSelecionarCliente(
                navController = orderNavigation,
                platform = orderPlatform,
                locCodi = locCodi,
                clienteViewModel = clienteViewModel,
                cadastroProdutoViewModel = cadastroProdutoViewModel
            )
        }

        composable(
            route = "cliente_detalhes/{cpf}/{locCodi}/{empCodi}/{cxaCodi}/{venCodi}/{usCD}/{userName}/{cliSitc}",
            arguments = listOf(
                navArgument("cpf") { type = NavType.StringType },
                navArgument("locCodi") { type = NavType.StringType },
                navArgument("empCodi") { type = NavType.StringType },
                navArgument("cxaCodi") { type = NavType.StringType },
                navArgument("venCodi") { type = NavType.StringType },
                navArgument("usCD") { type = NavType.StringType },
                navArgument("userName") { type = NavType.StringType },
                navArgument("cliSitc") { type = NavType.StringType; defaultValue = "" }  // ← novo
            )
        ) { backStackEntry ->
            ScreenClienteDetalhes(
                cpf = backStackEntry.arguments?.getString("cpf") ?: "",
                locCodi = backStackEntry.arguments?.getString("locCodi") ?: "",
                empCodi = backStackEntry.arguments?.getString("empCodi") ?: "",
                cxaCodi = backStackEntry.arguments?.getString("cxaCodi") ?: "",
                venCodi = backStackEntry.arguments?.getString("venCodi") ?: "",
                usCD = backStackEntry.arguments?.getString("usCD") ?: "",
                userName = backStackEntry.arguments?.getString("userName") ?: "",
                cliSitc = backStackEntry.arguments?.getString("cliSitc") ?: "",
                navController = navController,
                cadastroProdutoViewModel = cadastroProdutoViewModel,
                syncViewModel = syncViewModel
            )
        }

        composable(
            route = "cliente/{locCodi}/{empCodi}/{cxaCodi}/{venCodi}/{usCD}",
            arguments = listOf(
                navArgument("locCodi") { type = NavType.StringType },
                navArgument("empCodi") { type = NavType.StringType },
                navArgument("cxaCodi") { type = NavType.StringType },
                navArgument("venCodi") { type = NavType.StringType },
                navArgument("usCD") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val locCodi = backStackEntry.arguments?.getString("locCodi") ?: "001"
            val empCodi = backStackEntry.arguments?.getString("empCodi") ?: ""
            val cxaCodi = backStackEntry.arguments?.getString("cxaCodi") ?: ""
            val venCodi = backStackEntry.arguments?.getString("venCodi") ?: ""
            val usCD = backStackEntry.arguments?.getString("usCD") ?: ""

            val sharedPrefs = context.getSharedPreferences("user_data", android.content.Context.MODE_PRIVATE)
            val userName = try {
                navController.getBackStackEntry("login").savedStateHandle.get<String>("userName")
            } catch (e: Exception) {
                sharedPrefs.getString("nome", "Usuário Não Identificado")
            } ?: "Usuário Não Identificado"

            ScreenCliente(
                locCodi = locCodi,
                empCodi = empCodi,
                cxaCodi = cxaCodi,
                venCodi = venCodi,
                usCD = usCD,
                navController = navController,
                userName = userName,
                syncViewModel = syncViewModel, // ✅ Passa SyncViewModel
                clienteViewModel = clienteViewModel
            )
        }

        composable(
            route = "produtos/{locCodi}/{empCodi}/{cxaCodi}/{venCodi}/{usCD}",
            arguments = listOf(
                navArgument("locCodi") { type = NavType.StringType },
                navArgument("empCodi") { type = NavType.StringType },
                navArgument("cxaCodi") { type = NavType.StringType },
                navArgument("venCodi") { type = NavType.StringType },
                navArgument("usCD") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val locCodi = backStackEntry.arguments?.getString("locCodi") ?: "001"
            val empCodi = backStackEntry.arguments?.getString("empCodi") ?: ""
            val cxaCodi = backStackEntry.arguments?.getString("cxaCodi") ?: ""
            val venCodi = backStackEntry.arguments?.getString("venCodi") ?: ""
            val usCD = backStackEntry.arguments?.getString("usCD") ?: ""

            val sharedPrefs = context.getSharedPreferences("user_data", android.content.Context.MODE_PRIVATE)
            val userName = try {
                navController.getBackStackEntry("login").savedStateHandle.get<String>("userName")
            } catch (e: Exception) {
                sharedPrefs.getString("nome", "Usuário Não Identificado")
            } ?: "Usuário Não Identificado"

            ScreenProduto(
                locCodi = locCodi,
                empCodi = empCodi,
                cxaCodi = cxaCodi,
                venCodi = venCodi,
                usCD = usCD,
                navController = navController,
                userName = userName,
                syncViewModel = syncViewModel, // ✅ Passa SyncViewModel
                produtoViewModel = produtoViewModel
            )
        }

        composable(
            route = "produto_detalhes/{proCodi}/{locCodi}/{empCodi}/{cxaCodi}/{venCodi}/{usCD}/{userName}",
            arguments = listOf(
                navArgument("proCodi") { type = NavType.StringType },
                navArgument("locCodi") { type = NavType.StringType },
                navArgument("empCodi") { type = NavType.StringType },
                navArgument("cxaCodi") { type = NavType.StringType },
                navArgument("venCodi") { type = NavType.StringType },
                navArgument("usCD") { type = NavType.StringType },
                navArgument("userName") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val proCodi = backStackEntry.arguments?.getString("proCodi") ?: ""
            val locCodi = backStackEntry.arguments?.getString("locCodi") ?: "001"
            val empCodi = backStackEntry.arguments?.getString("empCodi") ?: ""
            val cxaCodi = backStackEntry.arguments?.getString("cxaCodi") ?: ""
            val venCodi = backStackEntry.arguments?.getString("venCodi") ?: ""
            val usCD = backStackEntry.arguments?.getString("usCD") ?: ""
            val userName = backStackEntry.arguments?.getString("userName") ?: "Usuário Não Identificado"

            ScreenProdutoDetalhes(
                proCodi = proCodi,
                locCodi = locCodi,
                empCodi = empCodi,
                cxaCodi = cxaCodi,
                venCodi = venCodi,
                usCD = usCD,
                navController = navController,
                userName = userName,
                produtoViewModel = produtoViewModel,
                syncViewModel =   syncViewModel
            )
        }

        composable(
            route = "editar_produto_selecionado/{locCodi}/{parPrecoQt}/{proCodi}/{tipoVenda}/{proFracao}",
            arguments = listOf(
                navArgument("locCodi") { type = NavType.StringType },
                navArgument("parPrecoQt") { type = NavType.StringType },
                navArgument("proCodi") { type = NavType.StringType },
                navArgument("tipoVenda") {
                    type = NavType.StringType
                    defaultValue = "0"
                },
                navArgument("proFracao") {
                    type = NavType.StringType
                    defaultValue = "N"  // Valor padrão seguro (não fracionado)
                }
            )
        ) { backStackEntry ->
            val locCodi = backStackEntry.arguments?.getString("locCodi") ?: ""
            val parPrecoQt = backStackEntry.arguments?.getString("parPrecoQt") ?: ""
            val proCodi = backStackEntry.arguments?.getString("proCodi") ?: ""
            val tipoVenda = backStackEntry.arguments?.getString("tipoVenda") ?: "0"
            val proFracao = backStackEntry.arguments?.getString("proFracao") ?: "N"  // Novo!

            // Log para debug (opcional, pode remover depois)
            LaunchedEffect(proCodi, proFracao) {
                Log.d("NAV_EDICAO", "Abrindo edição → proCodi: '$proCodi' | tipoVenda: '$tipoVenda' | proFracao: '$proFracao'")

                val produto = cadastroProdutoViewModel.produtosSelecionados.value.find {
                    normalizarProCodi(it.proCodi) == normalizarProCodi(proCodi)
                }

                if (produto != null) {
                    Log.d("EDICAO_SUCESSO", "Produto encontrado: ${produto.proDesc} (Fracionado: $proFracao)")
                    cadastroProdutoViewModel.iniciarEdicao(produto.copy(proFracao = proFracao)) // Opcional: garante o valor
                } else {
                    Log.e("EDICAO_ERRO", "Produto não encontrado no carrinho: $proCodi")
                }
            }

            ScreenEditarProdutoSelecionado(
                navController = orderNavigation,
                platform = orderPlatform,
                cadastroProdutoViewModel = cadastroProdutoViewModel,
                produtoViewModel = produtoViewModel,
                locCodi = locCodi,
                parPrecoQt = parPrecoQt,
                tipoVenda = tipoVenda,
                proFracao = proFracao  // Passa o valor corretamente para a tela!
            )
        }

        composable(
            route = "opcoes/{locCodi}/{userName}/{empCodi}/{cxaCodi}/{venCodi}/{usCD}",
            arguments = listOf(
                navArgument("locCodi") { type = NavType.StringType },
                navArgument("userName") { type = NavType.StringType },
                navArgument("empCodi") { type = NavType.StringType },
                navArgument("cxaCodi") { type = NavType.StringType },
                navArgument("venCodi") { type = NavType.StringType },
                navArgument("usCD") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val locCodi = backStackEntry.arguments?.getString("locCodi") ?: ""
            val userName = backStackEntry.arguments?.getString("userName") ?: ""
            val empCodi = backStackEntry.arguments?.getString("empCodi") ?: ""
            val cxaCodi = backStackEntry.arguments?.getString("cxaCodi") ?: ""
            val venCodi = backStackEntry.arguments?.getString("venCodi") ?: ""
            val usCD = backStackEntry.arguments?.getString("usCD") ?: ""

            Opcoes(
                navController = navController,
                locCodi = locCodi,
                empCodi = empCodi,
                cxaCodi = cxaCodi,
                venCodi = venCodi,
                usCD = usCD,
                userName = userName,
                syncViewModel = syncViewModel // ✅ Passa SyncViewModel
            )
        }

        composable(
            route = "pedido/{codigoCliente}",
            arguments = listOf(
                navArgument("codigoCliente") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val codigoCliente = backStackEntry.arguments?.getString("codigoCliente")

            if (codigoCliente != null) {
                Pedido(
                    navController = orderNavigation,
                    platform = orderPlatform,
                    cadastroProdutoViewModel = cadastroProdutoViewModel,
                    codigoCliente = codigoCliente
                )
            }
        }

        composable(
            "imageZoom/{proCodi}",
            arguments = listOf(navArgument("proCodi") { type = NavType.StringType })
        ) { backStackEntry ->
            val proCodi = backStackEntry.arguments?.getString("proCodi") ?: ""
            ScreenImageZoom(proCodi = proCodi, navController = navController)
        }
    }
}

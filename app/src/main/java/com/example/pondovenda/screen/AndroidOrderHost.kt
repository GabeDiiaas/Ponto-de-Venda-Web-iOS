package com.example.pondovenda.screen

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.core.content.ContextCompat
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import com.example.pondovenda.PedidoReportPrinter
import com.example.pondovenda.gerarPedidoPDF
import com.example.pondovenda.model.ClienteSelecionado
import com.example.pondovenda.model.PedidoRelatorioData
import com.example.pondovenda.model.PedidoRelatorioLayout
import com.example.pondovenda.screen.Produto.LeitorCodigoBarrasCamera
import com.example.pondovenda.shared.order.OrderEntry
import com.example.pondovenda.shared.order.OrderNavOptions
import com.example.pondovenda.shared.order.OrderNavigation
import com.example.pondovenda.shared.order.OrderPlatform
import com.example.pondovenda.shared.order.OrderSavedState

internal class AndroidOrderPlatform(override val context: Context) : OrderPlatform {
    override fun message(text: String, long: Boolean) {
        Toast.makeText(context, text, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
    }

    override suspend fun printReport(report: PedidoRelatorioData, layout: PedidoRelatorioLayout) =
        PedidoReportPrinter.gerarEImprimir(context, report, layout).map { Unit }

    override suspend fun shareReport(customer: ClienteSelecionado, orderCode: String?): Result<Unit> {
        var result: Result<Unit>? = null
        gerarPedidoPDF(context, customer, orderCode) { ok, path, error ->
            result = if (ok) {
                message("PDF gerado em $path", long = true)
                Result.success(Unit)
            } else Result.failure(IllegalStateException(error ?: "Erro ao gerar PDF"))
        }
        return checkNotNull(result)
    }

    @Composable
    override fun cameraRequest(onGranted: () -> Unit): () -> Unit {
        val callback = rememberUpdatedState(onGranted)
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (it) callback.value() else message("Permissão de câmera negada")
        }
        return {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                callback.value()
            } else launcher.launch(Manifest.permission.CAMERA)
        }
    }

    @Composable
    override fun scanner(onBarcode: (String) -> Unit, onClose: () -> Unit) {
        LeitorCodigoBarrasCamera(onBarcodeScanned = onBarcode, onClose = onClose)
    }

    @Composable
    override fun interceptBack(enabled: Boolean, onBack: () -> Unit) {
        BackHandler(enabled, onBack)
    }
}

internal class AndroidOrderNavigation(private val controller: NavHostController) : OrderNavigation {
    override val currentBackStackEntry get() = controller.currentBackStackEntry?.asOrderEntry()
    override val previousBackStackEntry get() = controller.previousBackStackEntry?.asOrderEntry()

    override fun navigate(route: String, options: OrderNavOptions.() -> Unit) {
        val settings = OrderNavOptions().apply(options)
        controller.navigate(route) {
            launchSingleTop = settings.launchSingleTop
            restoreState = settings.restoreState
            settings.popRoute?.let { target ->
                popUpTo(target) {
                    inclusive = settings.popOptions?.inclusive == true
                    saveState = settings.popOptions?.saveState == true
                }
            }
        }
    }

    override fun popBackStack() = controller.popBackStack()

    override fun observeDestination(listener: (String) -> Unit): () -> Unit {
        val observer = NavController.OnDestinationChangedListener { _, destination, _ ->
            destination.route?.let(listener)
        }
        controller.addOnDestinationChangedListener(observer)
        return { controller.removeOnDestinationChangedListener(observer) }
    }

    private fun NavBackStackEntry.asOrderEntry(): OrderEntry {
        val entry = this
        return object : OrderEntry {
            override val id get() = entry.id
            override val savedStateHandle = object : OrderSavedState {
                override fun <T> get(key: String): T? = entry.savedStateHandle.get<T>(key)
                override fun <T> set(key: String, value: T?) { entry.savedStateHandle[key] = value }
                override fun <T> getStateFlow(key: String, defaultValue: T) =
                    entry.savedStateHandle.getStateFlow(key, defaultValue)
            }
        }
    }
}

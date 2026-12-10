package com.example.pondovenda.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberUpdatedState
import com.example.pondovenda.model.ClienteSelecionado
import com.example.pondovenda.model.PedidoRelatorioData
import com.example.pondovenda.model.PedidoRelatorioLayout
import com.example.pondovenda.shared.order.*
import com.example.pondovenda.shared.platform.CacheEnvironment
import com.example.pondovenda.shared.platform.ioDispatcher
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import platform.Foundation.NSData
import platform.Foundation.create
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume

interface NativeBackHandler {
    fun back()
}

interface PdfDelivery {
    fun finish(error: String?)
}

internal class IosOrderPlatform(
    override val context: CacheEnvironment,
    private val host: IosHost,
    private val showMessage: (String, Boolean) -> Unit,
) : OrderPlatform {
    override fun message(text: String, long: Boolean) = showMessage(text, long)

    override suspend fun printReport(report: PedidoRelatorioData, layout: PedidoRelatorioLayout): Result<Unit> =
        deliver("Pedido_${report.codigoPedido}_${layout.colunas}.pdf", print = true) {
            ReceiptPdf.render(report, layout)
        }

    override suspend fun shareReport(customer: ClienteSelecionado, orderCode: String?): Result<Unit> {
        val code = orderCode?.takeIf(String::isNotBlank)?.replace(Regex("[^a-zA-Z0-9_-]"), "_") ?: "SEM_CODIGO"
        return deliver("Pedido_${code}_${Clock.System.now().toEpochMilliseconds()}.pdf", print = false) {
            ReceiptPdf.exportOrder(customer, orderCode)
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private suspend fun deliver(filename: String, print: Boolean, generate: () -> ByteArray): Result<Unit> =
        try {
            val data = withContext(ioDispatcher) {
                val bytes = generate()
                bytes.usePinned {
                    NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong())
                }
            }
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { continuation ->
                    host.presentPdf(data, filename, print, object : PdfDelivery {
                        override fun finish(error: String?) {
                            if (!continuation.isActive) return
                            continuation.resume(if (error == null) Result.success(Unit)
                            else Result.failure(IllegalStateException(error)))
                        }
                    })
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    @Composable
    override fun cameraRequest(onGranted: () -> Unit): () -> Unit = onGranted

    @Composable
    override fun scanner(onBarcode: (String) -> Unit, onClose: () -> Unit) {
        val result = rememberUpdatedState(onBarcode)
        val close = rememberUpdatedState(onClose)
        LaunchedEffect(Unit) {
            host.scan(object : ScanResult {
                override fun finish(code: String?) {
                    if (code == null) close.value() else result.value(code)
                }
            })
        }
    }

    @Composable
    override fun interceptBack(enabled: Boolean, onBack: () -> Unit) {
        val current = rememberUpdatedState(onBack)
        DisposableEffect(enabled) {
            if (enabled) host.updateBackHandler(object : NativeBackHandler {
                override fun back() = current.value()
            })
            onDispose { if (enabled) host.updateBackHandler(null) }
        }
    }
}

internal class IosOrderNavigation(
    private val exit: (String?) -> Unit,
    private val onRemove: (String) -> Unit,
) : OrderNavigation {
    private var counter = 0
    private val entries = mutableStateListOf<Entry>()
    private val listeners = mutableListOf<(String) -> Unit>()
    override val currentBackStackEntry get() = entries.lastOrNull()
    override val previousBackStackEntry get() = entries.getOrNull(entries.lastIndex - 1)

    override fun navigate(route: String, options: OrderNavOptions.() -> Unit) {
        when (route.substringBefore('/')) {
            "cadastro_produto", "cliente_detalhes" -> {
                clear()
                exit(route)
            }
            "telaAdicionarProduto", "selecionar_cliente", "selecionar_produto",
            "editar_produto_selecionado", "pedido" -> {
                val settings = OrderNavOptions().apply(options)
                settings.popRoute?.let { target ->
                    val index = entries.indexOfLast { it.route == target }
                    if (index >= 0) {
                        val keep = if (settings.popOptions?.inclusive == true) index else index + 1
                        while (entries.size > keep) onRemove(entries.removeAt(entries.lastIndex).id)
                    }
                }
                if (!settings.launchSingleTop || entries.lastOrNull()?.route != route) {
                    entries += Entry((++counter).toString(), route)
                }
                listeners.toList().forEach { it(route) }
            }
            else -> error("Rota de pedido desconhecida: $route")
        }
    }

    override fun popBackStack(): Boolean {
        val entry = entries.lastOrNull() ?: return false
        entries.removeAt(entries.lastIndex)
        onRemove(entry.id)
        val route = entries.lastOrNull()?.route
        if (route == null) exit(null) else listeners.toList().forEach { it(route) }
        return true
    }

    private fun clear() {
        val removed = entries.toList()
        entries.clear()
        removed.forEach { onRemove(it.id) }
    }

    override fun observeDestination(listener: (String) -> Unit): () -> Unit {
        listeners += listener
        currentBackStackEntry?.route?.let(listener)
        return { listeners.remove(listener) }
    }

    class Entry(override val id: String, val route: String) : OrderEntry {
        override val savedStateHandle = object : OrderSavedState {
            private val values = mutableMapOf<String, MutableStateFlow<Any?>>()

            @Suppress("UNCHECKED_CAST")
            override fun <T> get(key: String): T? = values[key]?.value as T?

            override fun <T> set(key: String, value: T?) {
                values.getOrPut(key) { MutableStateFlow(null) }.value = value
            }

            @Suppress("UNCHECKED_CAST")
            override fun <T> getStateFlow(key: String, defaultValue: T): StateFlow<T> =
                values.getOrPut(key) { MutableStateFlow(defaultValue) } as StateFlow<T>
        }
    }
}

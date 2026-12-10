package com.example.pondovenda.shared.order

import androidx.compose.runtime.Composable
import com.example.pondovenda.model.ClienteSelecionado
import com.example.pondovenda.model.PedidoRelatorioData
import com.example.pondovenda.model.PedidoRelatorioLayout
import com.example.pondovenda.shared.platform.CacheEnvironment
import kotlinx.coroutines.flow.StateFlow

interface OrderPlatform {
    val context: CacheEnvironment
    fun message(text: String, long: Boolean = false)
    suspend fun printReport(report: PedidoRelatorioData, layout: PedidoRelatorioLayout): Result<Unit>
    suspend fun shareReport(customer: ClienteSelecionado, orderCode: String?): Result<Unit>

    @Composable
    fun cameraRequest(onGranted: () -> Unit): () -> Unit

    @Composable
    fun scanner(onBarcode: (String) -> Unit, onClose: () -> Unit)

    @Composable
    fun interceptBack(enabled: Boolean, onBack: () -> Unit)
}

interface OrderNavigation {
    val currentBackStackEntry: OrderEntry?
    val previousBackStackEntry: OrderEntry?
    fun navigate(route: String, options: OrderNavOptions.() -> Unit = {})
    fun popBackStack(): Boolean
    fun observeDestination(listener: (String) -> Unit): () -> Unit
}

interface OrderEntry {
    val id: String
    val savedStateHandle: OrderSavedState
}

interface OrderSavedState {
    fun <T> get(key: String): T?
    fun <T> set(key: String, value: T?)
    fun <T> getStateFlow(key: String, defaultValue: T): StateFlow<T>
}

class OrderNavOptions {
    var launchSingleTop: Boolean = false
    var restoreState: Boolean = false
    var popRoute: String? = null
        private set
    var popOptions: OrderPopOptions? = null
        private set

    fun popUpTo(route: String, options: OrderPopOptions.() -> Unit = {}) {
        popRoute = route
        popOptions = OrderPopOptions().apply(options)
    }
}

class OrderPopOptions {
    var inclusive: Boolean = false
    var saveState: Boolean = false
}

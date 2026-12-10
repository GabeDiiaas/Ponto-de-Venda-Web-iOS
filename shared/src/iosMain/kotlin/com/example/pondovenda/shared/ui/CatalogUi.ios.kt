package com.example.pondovenda.shared.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image
import platform.Foundation.NSLocale
import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterDecimalStyle

actual fun decodeCatalogImage(bytes: ByteArray): ImageBitmap? =
    runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()

actual fun formatDefaultNumber(value: Double, decimals: Int): String =
    NSNumberFormatter().apply {
        numberStyle = NSNumberFormatterDecimalStyle
        usesGroupingSeparator = false
        minimumFractionDigits = decimals.toULong()
        maximumFractionDigits = decimals.toULong()
    }.stringFromNumber(NSNumber(double = value)) ?: value.toString()

actual fun formatCatalogNumber(value: Number, decimals: Int, grouping: Boolean): String =
    NSNumberFormatter().apply {
        locale = NSLocale(localeIdentifier = "pt_BR")
        numberStyle = NSNumberFormatterDecimalStyle
        usesGroupingSeparator = grouping
        minimumFractionDigits = decimals.toULong()
        maximumFractionDigits = decimals.toULong()
    }.stringFromNumber(NSNumber(double = value.toDouble())) ?: value.toString()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
actual fun CatalogPullRefresh(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier) {
        content()
    }
}

package com.example.pondovenda.shared.ui

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.accompanist.swiperefresh.SwipeRefresh
import com.google.accompanist.swiperefresh.rememberSwipeRefreshState
import java.text.NumberFormat
import java.util.Locale

actual fun decodeCatalogImage(bytes: ByteArray): ImageBitmap? =
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()

actual fun formatDefaultNumber(value: Double, decimals: Int): String =
    String.format(Locale.getDefault(), "%.${decimals}f", value)

actual fun formatCatalogNumber(value: Number, decimals: Int, grouping: Boolean): String =
    if (!grouping) String.format(Locale("pt", "BR"), "%.${decimals}f", value.toDouble())
    else NumberFormat.getNumberInstance(Locale("pt", "BR")).apply {
        minimumFractionDigits = decimals
        maximumFractionDigits = decimals
    }.format(value)

@Composable
actual fun CatalogPullRefresh(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    SwipeRefresh(rememberSwipeRefreshState(refreshing), onRefresh, modifier, content = content)
}

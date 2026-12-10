package com.example.pondovenda.shared.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap

expect fun decodeCatalogImage(bytes: ByteArray): ImageBitmap?

expect fun formatCatalogNumber(value: Number, decimals: Int, grouping: Boolean = true): String
expect fun formatDefaultNumber(value: Double, decimals: Int): String

@Composable
expect fun CatalogPullRefresh(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
)

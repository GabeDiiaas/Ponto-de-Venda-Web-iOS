package com.example.pondovenda

import android.content.Context
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.pondovenda.model.PedidoRelatorioData
import com.example.pondovenda.model.PedidoRelatorioLayout
import com.itextpdf.text.pdf.PdfReader
import com.example.pondovenda.shared.order.ReceiptPdf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.FileInputStream
import kotlin.math.roundToInt

object PedidoReportPrinter {
    suspend fun gerarEImprimir(
        context: Context,
        pedido: PedidoRelatorioData,
        layout: PedidoRelatorioLayout = PedidoRelatorioLayout.COLUNAS_42
    ): Result<File> = runCatching {
        val arquivo = withContext(Dispatchers.IO) {
            val diretorio = File(context.cacheDir, "relatorios").apply { mkdirs() }
            val destino = File(
                diretorio,
                "pedido_${pedido.codigoPedido}_${layout.colunas}_colunas.pdf"
            )
            gerarPdf(destino, pedido, layout)
            destino
        }

        withContext(Dispatchers.Main) {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val reader = PdfReader(arquivo.absolutePath)
            val page = try {
                reader.getPageSize(1)
            } finally {
                reader.close()
            }
            val mediaSize = PrintAttributes.MediaSize(
                "PDV_${layout.colunas}_${page.width.roundToInt()}_${page.height.roundToInt()}",
                if (layout == PedidoRelatorioLayout.COLUNAS_80) {
                    "Relatório 80 colunas"
                } else {
                    "Bobina 42 colunas"
                },
                (page.width * 1000f / 72f).roundToInt(),
                (page.height * 1000f / 72f).roundToInt()
            )
            printManager.print(
                "Pedido ${pedido.codigoPedido}",
                PdfFilePrintAdapter(arquivo),
                PrintAttributes.Builder()
                    .setMediaSize(mediaSize)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME)
                    .build()
            )
        }
        arquivo
    }

    internal fun gerarPdf(arquivo: File, pedido: PedidoRelatorioData, layout: PedidoRelatorioLayout) {
        arquivo.writeBytes(ReceiptPdf.render(pedido, layout))
    }

    private class PdfFilePrintAdapter(private val arquivo: File) : PrintDocumentAdapter() {
        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes?,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: android.os.Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            callback.onLayoutFinished(
                PrintDocumentInfo.Builder(arquivo.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build(),
                oldAttributes != newAttributes
            )
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor?,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            if (destination == null || cancellationSignal?.isCanceled == true) {
                callback.onWriteCancelled()
                return
            }
            try {
                FileInputStream(arquivo).use { entrada ->
                    FileOutputStream(destination.fileDescriptor).use { saida ->
                        entrada.copyTo(saida)
                    }
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message)
            }
        }
    }
}

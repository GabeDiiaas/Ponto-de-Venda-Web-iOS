package com.example.pondovenda.shared.order

import com.example.pondovenda.model.ClienteSelecionado
import com.example.pondovenda.model.PedidoRelatorioData
import com.example.pondovenda.model.PedidoRelatorioLayout
import com.example.pondovenda.shared.order.ReceiptLayout.ReceiptFont
import com.example.pondovenda.shared.order.ReceiptLayout.ReceiptOp
import kotlin.math.abs
import kotlin.math.roundToInt

// Standard PDF fonts use WinAnsi metrics. These are the same metrics as the Android report.
private val HelveticaWidths = intArrayOf(
    0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,
    0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,
    278,278,355,556,556,889,667,191,333,333,389,584,278,333,278,278,
    556,556,556,556,556,556,556,556,556,556,278,278,584,584,584,556,
    1015,667,667,722,722,667,611,778,722,278,500,667,556,833,722,778,
    667,778,722,667,611,722,667,944,667,667,611,278,278,278,469,556,
    333,556,556,500,556,556,278,556,556,222,222,500,222,833,556,556,
    556,556,333,500,278,556,500,722,500,500,500,334,260,334,584,0,
    556,0,222,556,333,1000,556,556,333,1000,667,333,1000,0,611,0,
    0,222,222,333,333,350,556,1000,333,1000,500,333,944,0,500,667,
    278,333,556,556,556,556,260,556,333,737,370,556,584,0,737,333,
    400,584,333,333,333,556,537,278,333,333,365,556,834,834,834,611,
    667,667,667,667,667,667,1000,722,667,667,667,667,278,278,278,278,
    722,722,778,778,778,778,778,584,778,722,722,722,722,667,667,611,
    556,556,556,556,556,556,889,500,556,556,556,556,278,278,278,278,
    556,556,556,556,556,556,556,584,611,556,556,556,556,500,556,500,
)

private val HelveticaBoldWidths = intArrayOf(
    0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,
    0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,
    278,333,474,556,556,889,722,238,333,333,389,584,278,333,278,278,
    556,556,556,556,556,556,556,556,556,556,333,333,584,584,584,611,
    975,722,722,722,722,667,611,778,722,278,556,722,611,833,722,778,
    667,778,722,667,611,722,667,944,667,667,611,333,278,333,584,556,
    333,556,611,556,611,556,333,611,611,278,278,556,278,889,611,611,
    611,611,389,556,333,611,556,778,556,556,500,389,280,389,584,0,
    556,0,278,556,500,1000,556,556,333,1000,667,333,1000,0,611,0,
    0,278,278,500,500,350,556,1000,333,1000,556,333,944,0,500,667,
    278,333,556,556,556,556,280,556,333,737,370,556,584,0,737,333,
    400,584,333,333,333,611,556,278,333,333,365,556,834,834,834,611,
    722,722,722,722,722,722,1000,722,667,667,667,667,278,278,278,278,
    722,722,778,778,778,778,778,584,778,722,722,722,722,667,667,611,
    556,556,556,556,556,556,889,556,556,556,556,556,278,278,278,278,
    611,611,611,611,611,611,611,584,611,611,611,611,611,556,611,556,
)

private val CourierWidths = intArrayOf(
    0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,
    0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,0,
    600,0,600,600,600,600,600,600,600,600,600,600,600,0,600,0,
    0,600,600,600,600,600,600,600,600,600,600,600,600,0,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,0,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
)

private val CourierBoldWidths = intArrayOf(
    0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,
    0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,0,
    600,0,600,600,600,600,600,600,600,600,600,600,600,0,600,0,
    0,600,600,600,600,600,600,600,600,600,600,600,600,0,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,0,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
    600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,600,
)

private val winAnsiExtension = "€\u0000‚ƒ„…†‡ˆ‰Š‹Œ\u0000Ž\u0000\u0000‘’“”•–—˜™š›œ\u0000žŸ"

private fun String.winAnsi(): List<Int> = mapNotNull { char ->
    val special = if (char == '\u0000') -1 else winAnsiExtension.indexOf(char)
    when {
        char.code in 32..126 || char.code in 160..255 -> char.code
        special >= 0 -> 128 + special
        else -> null
    }
}

internal class ReceiptMetrics(font: ReceiptFont, bold: Boolean) {
    private val widths = when (font) {
        ReceiptFont.HELVETICA -> if (bold) HelveticaBoldWidths else HelveticaWidths
        ReceiptFont.COURIER -> if (bold) CourierBoldWidths else CourierWidths
    }

    fun getWidthPoint(value: String, size: Float) = value.winAnsi().sumOf { widths[it] } * size / 1000f
}

object ReceiptPdf {
    fun render(report: PedidoRelatorioData, layout: PedidoRelatorioLayout): ByteArray =
        render(ReceiptLayout.create(report, layout))

    fun exportOrder(customer: ClienteSelecionado, orderCode: String?): ByteArray =
        render(SavedOrderLayout.create(customer, orderCode))

    private fun render(document: ReceiptLayout.ReceiptDocument): ByteArray {
        val pdf = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf(0)
        fun obj(body: String) {
            offsets += pdf.length
            pdf.append("${offsets.lastIndex} 0 obj\n$body\nendobj\n")
        }

        obj("<< /Type /Catalog /Pages 2 0 R >>")
        val pageIds = document.pages.indices.joinToString(" ") { "${8 + it * 2} 0 R" }
        obj("<< /Type /Pages /Count ${document.pages.size} /Kids [$pageIds] >>")
        listOf("Helvetica", "Helvetica-Bold", "Courier", "Courier-Bold").forEach {
            obj("<< /Type /Font /Subtype /Type1 /BaseFont /$it /Encoding /WinAnsiEncoding >>")
        }
        obj("<< /Title <${document.title.hexText()}> /Subject <${"Relatório não fiscal".hexText()}> /Creator (PDV Ultrasyst) >>")
        document.pages.forEachIndexed { index, page ->
            val stream = buildString {
                page.ops.forEach { op ->
                    when (op) {
                        is ReceiptOp.Line -> {
                            val y = (page.height - op.top).pdfNumber()
                            append("${op.thickness.pdfNumber()} w ${op.x.pdfNumber()} $y m ${op.end.pdfNumber()} $y l S\n")
                        }
                        is ReceiptOp.Cell -> {
                            val y = (page.height - op.top - op.height).pdfNumber()
                            val rectangle = "${op.x.pdfNumber()} $y ${op.width.pdfNumber()} ${op.height.pdfNumber()} re"
                            if (op.shaded) append("q .75 g $rectangle f Q\n")
                            append(".5 w $rectangle S\n")
                        }
                        is ReceiptOp.Text -> {
                            val font = (if (op.font == ReceiptFont.HELVETICA) 1 else 3) + (if (op.bold) 1 else 0)
                            val textWidth = ReceiptMetrics(op.font, op.bold).getWidthPoint(op.value, op.size)
                            val x = op.x - when (op.align) { 1 -> textWidth / 2; 2 -> textWidth; else -> 0f }
                            append("BT /F$font ${op.size.pdfNumber()} Tf 1 0 0 1 ${x.pdfNumber()} ${(page.height - op.top).pdfNumber()} Tm <${op.value.hexText()}> Tj ET\n")
                        }
                    }
                }
            }
            obj("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${document.width.pdfNumber()} ${page.height.pdfNumber()}] " +
                "/Resources << /Font << /F1 3 0 R /F2 4 0 R /F3 5 0 R /F4 6 0 R >> >> /Contents ${9 + index * 2} 0 R >>")
            obj("<< /Length ${stream.length} >>\nstream\n${stream}endstream")
        }
        val xref = pdf.length
        pdf.append("xref\n0 ${offsets.size}\n0000000000 65535 f \n")
        offsets.drop(1).forEach { pdf.append("${it.toString().padStart(10, '0')} 00000 n \n") }
        pdf.append("trailer\n<< /Size ${offsets.size} /Root 1 0 R /Info 7 0 R >>\nstartxref\n$xref\n%%EOF\n")
        return pdf.toString().encodeToByteArray()
    }

    private fun Float.pdfNumber(): String {
        val rounded = (this * 1000).roundToInt()
        return (if (rounded < 0) "-" else "") + abs(rounded / 1000) + "." +
            abs(rounded % 1000).toString().padStart(3, '0')
    }

    private fun String.hexText() = winAnsi().joinToString("") { it.toString(16).padStart(2, '0') }
}

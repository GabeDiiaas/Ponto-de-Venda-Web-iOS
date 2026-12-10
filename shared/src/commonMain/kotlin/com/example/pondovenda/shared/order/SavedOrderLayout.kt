package com.example.pondovenda.shared.order

import com.example.pondovenda.model.ClienteSelecionado
import com.example.pondovenda.shared.order.ReceiptLayout.ReceiptDocument
import com.example.pondovenda.shared.order.ReceiptLayout.ReceiptFont
import com.example.pondovenda.shared.order.ReceiptLayout.ReceiptOp
import com.example.pondovenda.shared.order.ReceiptLayout.ReceiptPage
import com.example.pondovenda.shared.platform.formatCacheCurrency

internal object SavedOrderLayout {
    private const val width = 595f
    private const val height = 842f
    private const val margin = 36f
    private const val contentWidth = width - 2 * margin
    private val itemWidths = floatArrayOf(1f, 3f, 1f, 1f, 1f).map { it * contentWidth / 7f }
    private val itemHeader = listOf("Código", "Descrição", "Qtde", "Preço Unit.", "Total")

    fun create(customer: ClienteSelecionado, orderCode: String?): ReceiptDocument {
        val code = orderCode?.takeIf(String::isNotBlank) ?: "SEM_CODIGO"
        val quote = customer.tipoVenda == "Orçamento"
        val title = if (quote) "Orçamento" else "Nota Fiscal"
        val page = PageBuilder()
        page.text("PondoVenda Ltda", size = 18f, bold = true, centered = true)
        page.text("CNPJ: 12.345.678/0001-99", centered = true)
        page.text("Endereço: Rua Exemplo, 123, Centro, Cidade - UF", centered = true)
        page.text("Telefone: (11) 1234-5678", centered = true)
        page.space()
        page.text(title, size = 18f, bold = true, centered = true)
        page.space()
        page.text("Dados do Pedido", 14f, bold = true)
        page.field("Código do Pedido:", code)
        page.field("Código do Cliente:", customer.codigoCliente ?: customer.codigo)
        page.field("Data/Hora:", customer.dataHora)
        page.field("Tipo de Operação:", customer.tipoVenda)
        page.space()
        page.text("Dados do Cliente", 14f, bold = true)
        page.field("Nome:", customer.nome)
        page.field("CPF/CNPJ:", customer.cpfOuCnpj)
        page.space()
        page.text("Itens do Pedido", 14f, bold = true)
        page.itemRow(itemHeader, header = true)

        var total = 0.0
        for (item in customer.selectedProducts) {
            val price = item.prodPreco?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
            val subtotal = price * item.quantidade
            total += subtotal
            page.itemRow(listOf(
                item.proCodi, item.proDesc ?: "Sem descrição", item.quantidade.toString(),
                formatCacheCurrency(price), formatCacheCurrency(subtotal),
            ))
        }

        page.space()
        page.row(listOf("Total:", formatCacheCurrency(total)), listOf(contentWidth * .8f, contentWidth * .2f), true)
        page.space()
        customer.observacao.takeIf(String::isNotBlank)?.let {
            page.text("Observações", 14f, bold = true)
            page.text(it)
            page.space()
        }
        val footer = if (quote) "Documento gerado por PondoVenda. Sem validade fiscal."
        else "Documento gerado por PondoVenda."
        page.text(footer, size = 10f, centered = true)
        return ReceiptDocument(title, width, page.pages)
    }

    private class PageBuilder {
        val pages = mutableListOf(ReceiptPage(height = height))
        private var top = margin

        fun space() { top += 16f }

        fun text(value: String, size: Float = 12f, bold: Boolean = false, centered: Boolean = false) {
            for (line in wrap(value, contentWidth, size, bold)) {
                if (!fits(size * 1.5f)) nextPage()
                draw(line, if (centered) width / 2 else margin, top + size, size, bold, centered)
                top += size * 1.5f
            }
        }

        fun field(label: String, value: String) =
            row(listOf(label, value), listOf(contentWidth / 3f, contentWidth * 2f / 3f))

        fun itemRow(values: List<String>, header: Boolean = false) =
            row(values, itemWidths, header, bordered = true)

        fun row(values: List<String>, widths: List<Float>, bold: Boolean = false, bordered: Boolean = false) {
            val lines = values.mapIndexed { index, value -> wrap(value, widths[index] - 4f, 12f, bold) }
            val lineCount = lines.maxOf { it.size }
            var offset = 0
            while (offset < lineCount) {
                if (!fits(18f)) {
                    nextPage()
                    if (bordered && !bold) itemRow(itemHeader, header = true)
                }
                val count = minOf(lineCount - offset, ((height - margin - top - 4f) / 14f).toInt())
                val rowHeight = count * 14f + 4f
                var x = margin
                for ((index, cellWidth) in widths.withIndex()) {
                    if (bordered) pages.last().ops += ReceiptOp.Cell(x, top, cellWidth, rowHeight, bold)
                    lines[index].drop(offset).take(count).forEachIndexed { line, value ->
                        draw(value, x + 2f, top + 13f + 14f * line, 12f, bold, centered = false)
                    }
                    x += cellWidth
                }
                top += rowHeight
                offset += count
            }
        }

        private fun fits(required: Float) = top + required <= height - margin

        private fun nextPage() {
            pages += ReceiptPage(height = height)
            top = margin
        }

        private fun draw(value: String, x: Float, y: Float, size: Float, bold: Boolean, centered: Boolean) {
            pages.last().ops += ReceiptOp.Text(value, x, y, size, bold, if (centered) 1 else 0, ReceiptFont.HELVETICA)
        }

        private fun wrap(value: String, maxWidth: Float, size: Float, bold: Boolean): List<String> {
            val metrics = ReceiptMetrics(ReceiptFont.HELVETICA, bold)
            return value.lines().flatMap { paragraph ->
                var rest = paragraph.trim()
                buildList {
                    while (metrics.getWidthPoint(rest, size) > maxWidth) {
                        var length = rest.length
                        while (length > 1 && metrics.getWidthPoint(rest.take(length), size) > maxWidth) length--
                        val space = rest.lastIndexOf(' ', length)
                        val split = space.takeIf { it > 0 } ?: length
                        add(rest.take(split))
                        rest = rest.drop(split).trimStart()
                    }
                    add(rest)
                }
            }
        }
    }
}

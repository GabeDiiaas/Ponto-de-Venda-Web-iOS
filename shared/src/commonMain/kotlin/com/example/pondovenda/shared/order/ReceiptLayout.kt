package com.example.pondovenda.shared.order

import com.example.pondovenda.model.PedidoRelatorioData
import com.example.pondovenda.model.PedidoRelatorioLayout
import com.example.pondovenda.shared.platform.formatOrderNumberPt
import kotlin.math.ceil

internal object ReceiptLayout {
    internal data class ReceiptDocument(val title: String, val width: Float, val pages: List<ReceiptPage>)

    fun create(pedido: PedidoRelatorioData, layout: PedidoRelatorioLayout) = when (layout) {
        PedidoRelatorioLayout.COLUNAS_42 -> layout42(pedido)
        PedidoRelatorioLayout.COLUNAS_80 -> layout80(pedido)
    }

    internal enum class ReceiptFont { HELVETICA, COURIER }

    internal sealed class ReceiptOp {
        data class Text(
            val value: String,
            val x: Float,
            val top: Float,
            val size: Float,
            val bold: Boolean,
            val align: Int,
            val font: ReceiptFont
        ) : ReceiptOp()

        data class Line(
            val x: Float,
            val top: Float,
            val end: Float,
            val thickness: Float
        ) : ReceiptOp()

        data class Cell(
            val x: Float,
            val top: Float,
            val width: Float,
            val height: Float,
            val shaded: Boolean,
        ) : ReceiptOp()
    }

    internal data class ReceiptPage(
        val ops: MutableList<ReceiptOp> = mutableListOf(),
        var height: Float = 0f
    )

    private fun layout42(pedido: PedidoRelatorioData): ReceiptDocument {
        // Mesmas medidas e coordenadas do create42ColumnOrderReportAssets do PDV Web.
        val designWidth = 229.5f
        val paperWidth = 72.1f * 72f / 25.4f
        val horizontalScale = paperWidth / designWidth
        val minimumHeight = 150f
        val maximumHeight = 3276f * 72f / 25.4f
        val margin = 6f
        val ops = mutableListOf<ReceiptOp>()

        fun baseFont(font: ReceiptFont, bold: Boolean) = ReceiptMetrics(font, bold)

        fun scaledX(value: Float) = value * horizontalScale

        fun addText(
            value: Any?,
            x: Float,
            top: Float,
            size: Float = 8f,
            bold: Boolean = false,
            align: Int = 0,
            font: ReceiptFont = ReceiptFont.HELVETICA
        ) {
            ops += ReceiptOp.Text(value?.toString()?.trim().orEmpty(), scaledX(x), top, size, bold, align, font)
        }

        fun addLine(top: Float, thickness: Float = .75f, start: Float = margin) {
            ops += ReceiptOp.Line(scaledX(start), top, scaledX(designWidth - 1.5f), thickness)
        }

        fun wrap(
            value: String,
            size: Float = 8f,
            bold: Boolean = false,
            maxWidth: Float = designWidth - margin * 2f,
            font: ReceiptFont = ReceiptFont.HELVETICA
        ): List<String> {
            val source = value.trim()
            if (source.isEmpty()) return listOf("")
            val available = scaledX(maxWidth)
            val selectedFont = baseFont(font, bold)
            val result = mutableListOf<String>()
            var current = ""

            fun appendToken(rawToken: String) {
                var token = rawToken
                while (selectedFont.getWidthPoint(token, size) > available && token.length > 1) {
                    var cut = token.length - 1
                    while (cut > 1 && selectedFont.getWidthPoint(token.substring(0, cut), size) > available) cut--
                    if (current.isNotEmpty()) {
                        result += current
                        current = ""
                    }
                    result += token.substring(0, cut)
                    token = token.substring(cut)
                }
                val candidate = if (current.isEmpty()) token else "$current $token"
                if (selectedFont.getWidthPoint(candidate, size) <= available) {
                    current = candidate
                } else {
                    if (current.isNotEmpty()) result += current
                    current = token
                }
            }

            source.split(Regex("\\s+")).forEach(::appendToken)
            if (current.isNotEmpty()) result += current
            return result.ifEmpty { listOf("") }
        }

        fun fitSingleLine(
            value: String,
            size: Float,
            maxWidth: Float,
            bold: Boolean = false,
            font: ReceiptFont = ReceiptFont.HELVETICA
        ): String {
            val selectedFont = baseFont(font, bold)
            val available = scaledX(maxWidth)
            var fitted = value.trim()
            while (fitted.isNotEmpty() && selectedFont.getWidthPoint(fitted, size) > available) {
                fitted = fitted.dropLast(1).trimEnd()
            }
            return fitted
        }

        fun fontSizeToFit(
            value: String,
            preferredSize: Float,
            minimumSize: Float,
            maxWidth: Float,
            bold: Boolean = false,
            font: ReceiptFont = ReceiptFont.HELVETICA
        ): Float {
            val selectedFont = baseFont(font, bold)
            val available = scaledX(maxWidth)
            var size = preferredSize
            while (size > minimumSize && selectedFont.getWidthPoint(value, size) > available) {
                size -= .25f
            }
            return size
        }

        data class Cell(
            val value: String,
            val x: Float,
            val width: Float,
            val size: Float = 8f,
            val bold: Boolean = false,
            val align: Int = 0,
            val font: ReceiptFont = ReceiptFont.HELVETICA,
            val noWrap: Boolean = false
        )

        var y = 7f
        fun row(cells: List<Cell>, leading: Float = 10.5f) {
            val lines = cells.map { cell ->
                if (cell.noWrap) listOf(cell.value)
                else wrap(cell.value, cell.size, cell.bold, cell.width, cell.font)
            }
            val count = lines.maxOfOrNull { it.size } ?: 1
            repeat(count) { index ->
                cells.forEachIndexed { cellIndex, cell ->
                    lines[cellIndex].getOrNull(index)?.let {
                        addText(it, cell.x, y, cell.size, cell.bold, cell.align, cell.font)
                    }
                }
                y += leading
            }
        }

        fun write(
            value: String,
            x: Float = margin,
            maxWidth: Float = designWidth - margin * 2f,
            size: Float = 8f,
            leading: Float = 10.5f
        ) {
            wrap(value, size, false, maxWidth).forEach { line ->
                addText(line, x, y, size)
                y += leading
            }
        }

        val dateParts = Regex("(\\d{2})/(\\d{2})").find(pedido.dataPedido)
        val day = dateParts?.groupValues?.getOrNull(1).orEmpty()
        val month = dateParts?.groupValues?.getOrNull(2).orEmpty()
        val orderIdentifier = "$day${pedido.codigoPedido.toString().padStart(7, '0')}$month"
        val phoneDigits = pedido.clienteTelefone.filter(Char::isDigit)
        val compactPhone = if (phoneDigits.length == 10 || phoneDigits.length == 11) {
            "(${phoneDigits.take(2)})${phoneDigits.drop(2)}"
        } else {
            pedido.clienteTelefone.replace(Regex("\\)\\s+"), ")")
        }
        val clientHeaderName = wrap(pedido.clienteNome, 8f, maxWidth = 145f).firstOrNull().orEmpty()
        // Helvetica do iText é ligeiramente mais estreita que a Arial do jsPDF;
        // limitar à célula evita invadir FONE mantendo o mesmo resultado visual.
        val sellerHeaderName = fitSingleLine(pedido.vendedorNome, 8f, 68f)
        val clientDocumentSize = fontSizeToFit(
            pedido.clienteDocumento,
            preferredSize = 8f,
            minimumSize = 5.5f,
            maxWidth = 68f,
            bold = true
        )
        val clientStubNames = listOf(pedido.clienteNome, pedido.clienteNomeAlternativo)
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinct()
            .joinToString(" / ")
        val clientStubName = fitSingleLine(clientStubNames, 8f, 145f)
        val clientDigits = pedido.clienteCodigo.filter(Char::isDigit)
        val isDiverseClient = clientDigits.isNotEmpty() && clientDigits.padStart(10, '0') == "0000000000"

        addText("ORÇAMENTO - $orderIdentifier", designWidth / 2f, 13f, 10f, true, 1)
        addLine(16f, 1.5f)
        y = 29f
        row(
            listOf(
                Cell("DT:", 4.5f, 17f, noWrap = true),
                Cell(pedido.dataPedido, 22f, 92f, bold = true, noWrap = true),
                Cell("HR:", 145f, 20f, noWrap = true),
                Cell(pedido.horaPedido, 166f, 59f, bold = true, noWrap = true)
            ),
            10.5f
        )
        row(
            listOf(
                Cell("CLIE:", 4.5f, 22f, noWrap = true),
                Cell(pedido.clienteCodigo, 27f, 53f, noWrap = true),
                Cell(clientHeaderName, 80f, 145f, noWrap = true)
            ),
            10f
        )
        row(
            listOf(
                Cell("VEND: ${pedido.vendedorCodigo}", 4.5f, 49f, noWrap = true),
                Cell(sellerHeaderName, 51f, 68f, noWrap = true),
                Cell("FONE", 124f, 23f, noWrap = true),
                Cell(compactPhone, 150f, 75f, noWrap = true)
            ),
            10f
        )
        row(
            listOf(
                Cell("CPF/CNPJ:", 4.5f, 48.5f, bold = true, noWrap = true),
                Cell(pedido.clienteDocumento, 53f, 68f, size = clientDocumentSize, bold = true, noWrap = true),
                Cell("IE:", 124f, 13f, bold = true, noWrap = true),
                Cell(pedido.clienteInscricaoEstadual, 150f, 75f, bold = true, noWrap = true)
            ),
            10.5f
        )

        if (!isDiverseClient) {
            y += 2f
            addText("Endereço", designWidth / 2f, y, 8f, true, 1)
            addLine(y + 4.5f, 1.5f)
            y += 13f
            write(listOf(pedido.clienteEndereco, pedido.clienteNumero).filter(String::isNotBlank).joinToString(", "), leading = 10f)
            if (pedido.clienteComplemento.isNotBlank()) write(pedido.clienteComplemento, leading = 10f)
            val cityState = listOf(pedido.clienteMunicipio, pedido.clienteUf)
                .filter(String::isNotBlank)
                .joinToString(" - ")
            write(cityState + pedido.clienteCep.takeIf(String::isNotBlank)?.let { " - $it" }.orEmpty(), leading = 10f)
            y += 1f
        }

        addLine(y, 1.5f)
        addText("CÓDIGO / EAN / REF", 12f, y + 8.5f)
        addText("DESCRIÇÃO", 120f, y + 8.5f)
        addText("|QTD|UND| VL UNIT |(DES %)|(DES R$)| VL TOTAL", 19.5f, y + 19.75f)
        addLine(y + 23.25f, 1.5f)
        y += 32.75f

        pedido.itens.forEach { item ->
            val variants = listOf(item.tamanho, item.cor)
                .map(String::trim)
                .filter { it.isNotEmpty() && it != "-" }
                .joinToString(" / ")
            val reference = item.eanOuReferencia.orEmpty().trim()
                .takeIf { it.isNotEmpty() && !item.descricao.contains(it) }
                .orEmpty()
            val description = listOf(
                item.codigo.trim(),
                reference,
                item.descricao.trim(),
                variants.takeIf(String::isNotEmpty)?.let { "- $it" }.orEmpty()
            ).filter(String::isNotEmpty).joinToString(" ")
            wrap(description, 7f, maxWidth = designWidth - margin * 2f).forEach { line ->
                addText(line, margin, y, 7f)
                y += 9.5f
            }
            y += 1f
            val gross = item.quantidade * item.valorUnitario
            val discountPercent = if (gross != 0.0) item.descontoValor / gross * 100.0 else 0.0
            row(
                listOf(
                    Cell(formatarQuantidadeTresCasas(item.quantidade), 3f, 34f, 7f),
                    Cell("${item.unidade} X ${formatarDecimal(item.valorUnitario)}", 40f, 55f, 7f),
                    Cell(formatarDecimal(discountPercent), 113.5f, 17f, 7f, align = 2),
                    Cell(formatarDecimal(item.descontoValor), 150.5f, 34f, 7f, align = 2),
                    Cell("${formatarDecimal(item.valorTotal)} V", 198f, 44f, 7f, align = 2)
                ),
                10f
            )
            y += 4f
        }

        addLine(y - 8f)
        addText("ITENS:", 4.5f, y + 2f)
        addText(pedido.itens.size, 60f, y + 2f, align = 2)
        addText("PESO:", 4.5f, y + 12f)
        addText("0,000", 60f, y + 12f, align = 2)
        val summary = listOf(
            "QUANT.:" to formatarQuantidadeTresCasas(pedido.quantidadeTotal),
            "VR.PRODUTO:" to formatarDecimal(pedido.valorBruto),
            "VR.DESC:" to formatarDecimal(if (pedido.valorDesconto != 0.0) -kotlin.math.abs(pedido.valorDesconto) else 0.0),
            "DESC.REVEN:" to formatarDecimal(0.0),
            "DESC.A VISTA:" to formatarDecimal(0.0),
            "VR.TROCA:" to formatarDecimal(0.0),
            "TOTAL GERAL:" to formatarDecimal(pedido.valorTotal)
        )
        y += 2f
        summary.forEach { (label, value) ->
            if (label == "TOTAL GERAL:") y += 2f
            row(
                listOf(
                    Cell(label, 149f, 70f, 8f, true, 2, ReceiptFont.COURIER, true),
                    Cell(value, 219f, 56f, 8f, align = 2)
                ),
                10f
            )
        }
        y -= 2f
        addLine(y, 1.5f)

        val observation = pedido.observacao.trim()
        y += 21.375f
        val observationTop = y
        if (observation.isNotEmpty()) write(observation, 3.75f, designWidth - 7.5f, 8f, 10f)
        y = maxOf(y, observationTop + 29.25f)
        y += 10f
        addText("_________DE_________________DE__________", designWidth / 2f, y, align = 1)
        y += 21.5f
        addLine(y)
        y += 9f
        addText("ASSINATURA", designWidth / 2f, y, align = 1)
        y += 8f
        addText("----------------CANHOTO----------------", designWidth / 2f, y, align = 1)
        y += 10f
        row(
            listOf(
                Cell("PEDIDO:", 3f, 39f),
                Cell(orderIdentifier, 43f, 182f, 10f, true)
            ),
            13f
        )
        row(
            listOf(
                Cell("CLI:", 3f, 23f, noWrap = true),
                Cell(pedido.clienteCodigo, 29f, 65f, noWrap = true),
                Cell(clientStubName, 80f, 145f, noWrap = true)
            ),
            10f
        )
        row(
            listOf(
                Cell("VEN:", 3f, 28f, noWrap = true),
                Cell(pedido.vendedorCodigo, 35f, 40f, noWrap = true),
                Cell(pedido.vendedorNome, 55f, 170f, noWrap = true)
            ),
            10f
        )
        y += 3f
        row(
            listOf(
                Cell("TOTAL GERAL:", 75f, 83f, noWrap = true),
                Cell(formatarDecimal(pedido.valorTotal), 205f, 70f, align = 2, noWrap = true)
            ),
            10f
        )
        y -= 5f
        addLine(y, 1.5f)
        if (observation.isNotEmpty()) {
            y += 10f
            write(observation, 3.75f, designWidth - 7.5f, 8f, 10f)
            y += 8f
            addLine(y)
        }

        val pageHeight = ceil(maxOf(minimumHeight, y + 20f)).toFloat()
        require(pageHeight <= maximumHeight) {
            "O pedido excede o comprimento máximo de 3276 mm suportado pela bobina."
        }

        return ReceiptDocument("Relatório de Pedidos por Lancamentos - $orderIdentifier.pdf", paperWidth,
            listOf(ReceiptPage(ops, pageHeight)))
    }

    private fun layout80(pedido: PedidoRelatorioData): ReceiptDocument {
        // Port fiel do create80ColumnOrderReportAssets usado no PDV Web.
        val width = 576f
        val minimumHeight = 396f
        val maximumHeight = 756f
        val margin = 9f
        val pages = mutableListOf<ReceiptPage>()
        var page = ReceiptPage()
        var y = 14f

        fun addPage() {
            page = ReceiptPage()
            pages += page
            y = 14f
        }

        fun write(
            value: Any?,
            x: Float,
            top: Float,
            size: Float = 7.2f,
            bold: Boolean = false,
            align: Int = 0
        ) {
            page.ops += ReceiptOp.Text(
                value?.toString()?.trim().orEmpty(),
                x,
                top,
                size,
                bold,
                align,
                ReceiptFont.HELVETICA
            )
        }

        fun rule(top: Float, thickness: Float = .55f) {
            page.ops += ReceiptOp.Line(margin, top, width - margin, thickness)
        }

        fun finishPage() {
            page.height = maxOf(minimumHeight, minOf(maximumHeight, y + 30f))
        }

        fun fit(value: String, maxChars: Int): String {
            val source = value.trim().replace(Regex("\\s+"), " ")
            return if (source.length <= maxChars) source
            else source.take(maxOf(0, maxChars - 1)) + "…"
        }

        lateinit var itemHeader: () -> Unit
        fun ensure(needed: Float, withItemHeader: Boolean = false) {
            if (y + needed <= maximumHeight - 18f) return
            finishPage()
            addPage()
            write("PEDIDO: ${pedido.codigoPedido}  -  CONTINUAÇÃO", margin, y, 7.2f, true)
            y += 12f
            rule(y)
            y += 13f
            if (withItemHeader) itemHeader()
        }

        val printCodeHeader = pedido.itens
            .map { it.tipoCodigoImpressao.trim().uppercase() }
            .map { if (it == "CODIGO") "CÓDIGO" else it }
            .filter(String::isNotEmpty)
            .distinct()
            .joinToString("/")
            .ifBlank { "CÓDIGO" }

        itemHeader = {
            rule(y)
            y += 12f
            write(fit(printCodeHeader, 15), 10f, y, 6.7f, true)
            write("QUANT.", 110f, y, 6.7f, true, 2)
            write("UNID", 122f, y, 6.7f, true)
            write("DESCRIÇÃO", 150f, y, 6.7f, true)
            write("T/COR", 335f, y, 6.7f, true)
            write("VL. UNIT", 430f, y, 6.1f, true, 2)
            write("% DESC.", 478f, y, 6.1f, true, 2)
            write("VR. DESC.", 524f, y, 6.1f, true, 2)
            write("TOTAL", 567f, y, 6.1f, true, 2)
            y += 8f
            rule(y)
            y += 7f
        }

        addPage()
        rule(y)
        y += 14f
        write("PEDIDO: ${pedido.codigoPedido}", 230f, y, 7.4f, true)
        write("EMISSÃO: ${pedido.dataPedido}", 330f, y, 7.4f, true)
        write("Página: 1", 452f, y, 7.4f)
        val operatorName = pedido.operadorNome.ifBlank { pedido.vendedorNome }
            .trim()
            .substringBefore(" ")
        write(fit(operatorName, 16), 567f, y, 7.4f, align = 2)
        y += 12f
        val dateAndTime = buildString {
            append("Data: ").append(pedido.dataPedido)
            if (pedido.horaPedido.isNotBlank()) append("  Hora: ").append(pedido.horaPedido.take(5))
        }
        write(dateAndTime, 567f, y, 7.2f, align = 2)
        y += 9f
        rule(y)
        y += 15f

        write("CLIENTE.: ${pedido.clienteCodigo}  ${fit(pedido.clienteNome, 45)}", 10f, y)
        y += 12f
        val address = listOf(pedido.clienteEndereco, pedido.clienteNumero)
            .filter(String::isNotBlank)
            .joinToString(", ")
        write("ENDEREÇO....: ${fit(address, 40)}", 10f, y)
        write("BAIRRO..: ${fit(pedido.clienteBairro, 22)}", 250f, y)
        write("CEP....: ${formatarCep(pedido.clienteCep)}", 420f, y)
        y += 12f
        val cityAndState = listOf(pedido.clienteMunicipio, pedido.clienteUf)
            .filter(String::isNotBlank)
            .joinToString(" / ")
        write("MUNICÍPIO/UF.: ${fit(cityAndState, 32)}", 10f, y)
        write("FONE/FAX: ${pedido.clienteTelefone}", 250f, y)
        write("INSC.EST: ${pedido.clienteInscricaoEstadual}", 420f, y)
        y += 12f
        val contact = listOf(pedido.clienteContato, pedido.clienteTelefoneContato)
            .filter(String::isNotBlank)
            .joinToString(" - ")
        write("CONTATO......: ${fit(contact, 32)}", 10f, y)
        write("CNPJ....: ${pedido.clienteDocumento}", 250f, y)
        val billing = listOf(pedido.cobrancaCodigo, pedido.cobrancaDescricao)
            .filter(String::isNotBlank)
            .joinToString("/")
        write("TB. COBR: ${fit(billing, 20)}", 420f, y)
        y += 8f
        rule(y)
        y += 15f
        write("VENDEDOR.....:${pedido.vendedorCodigo}  ${fit(pedido.vendedorNome, 26)}", 10f, y)
        write("LOC-PEDIDO...: ${pedido.localizacaoCodigo}", 250f, y)
        write(fit(pedido.empresaNome, 34), 350f, y, 7.2f, true)
        y += 9f
        itemHeader()

        pedido.itens.forEachIndexed { index, item ->
            ensure(14f, true)
            val gross = item.quantidade * item.valorUnitario
            val percent = if (gross != 0.0) item.descontoValor / gross * 100.0 else 0.0
            val variant = listOf(item.tamanho, item.cor)
                .map(String::trim)
                .filter { it.isNotEmpty() && it != "-" }
                .joinToString(" ")
            val printCode = item.codigoImpressao
                .ifBlank { item.codigo }
                .ifBlank { item.eanOuReferencia.orEmpty() }
            write(fit(printCode, 15), 10f, y, 6.8f)
            write(formatarQuantidadeTresCasas(item.quantidade), 110f, y, 6.8f, align = 2)
            write(fit(item.unidade, 4), 122f, y, 6.8f)
            write(fit(item.descricao, 43), 150f, y, 6.8f)
            write(fit(variant, 14), 335f, y, 6.8f)
            write(formatarDecimal(item.valorUnitario), 430f, y, 6.1f, align = 2)
            write(formatarDecimal(percent), 478f, y, 6.1f, align = 2)
            write(formatarDecimal(item.descontoValor), 524f, y, 6.1f, align = 2)
            write(formatarDecimal(item.valorTotal), 567f, y, 6.1f, align = 2)
            y += 6f
            if (index < pedido.itens.lastIndex) {
                rule(y, .25f)
                y += 7f
            }
        }

        ensure(92f)
        rule(y)
        y += 14f
        write("QTDE.: ${formatarQuantidadeTresCasas(pedido.quantidadeTotal)}", 10f, y, 7.2f, true)
        write("ITENS: ${pedido.itens.size}", 105f, y, 7.2f, true)
        write("PESO: 0,000", 175f, y)
        write("VR. PROD.: ${formatarDecimal(pedido.valorBruto)}", 250f, y, 7.2f, true)
        write("VR. DESC.: ${formatarDecimal(pedido.valorDesconto)}", 365f, y, 7.2f, true)
        write("TOTAL GERAL: ${formatarDecimal(pedido.valorTotal)}", 567f, y, 7.2f, true, 2)
        y += 10f
        rule(y)
        y += 20f

        fun wrapObservation(value: String): List<String> {
            val words = value.trim().split(Regex("\\s+")).filter(String::isNotEmpty)
            val lines = mutableListOf<String>()
            var current = ""
            words.forEach { word ->
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (candidate.length <= 70) current = candidate
                else {
                    if (current.isNotEmpty()) lines += current
                    current = word
                }
            }
            if (current.isNotEmpty()) lines += current
            return lines
        }

        val observationTop = y
        wrapObservation(pedido.observacao).take(5).forEach { line ->
            write(line, 18f, y, 7.2f, true)
            y += 9f
        }
        y = maxOf(y, observationTop + 16f)
        write(
            "__________________________/__________ DE __________________ DE ________",
            555f,
            y,
            7.2f,
            align = 2
        )
        y += 18f
        write(pedido.empresaNome.ifBlank { "ASSINATURA" }, 455f, y, 7.2f, true, 1)
        y += 10f
        rule(y)

        if (pedido.pagamentos.isNotEmpty()) {
            y += 10f
            ensure(14f + pedido.pagamentos.size * 10f)
            write("PAGAMENTO", 10f, y, 7f, true)
            write("VENCIMENTO", 340f, y, 7f, true)
            write("VALOR", 567f, y, 7f, true, 2)
            y += 7f
            rule(y)
            y += 7f
            pedido.pagamentos.forEach { payment ->
                write("${payment.codigo}  ${fit(payment.descricao, 42)}", 10f, y, 7f)
                write(payment.vencimento, 340f, y, 7f)
                write(formatarDecimal(payment.valor), 567f, y, 7f, align = 2)
                y += 10f
            }
            rule(y)
        }
        finishPage()

        return ReceiptDocument("Relatório do pedido ${pedido.codigoPedido} - 80 colunas", width, pages)
    }

    private fun juntarNaoVazios(
        vararg valores: String,
        separador: String
    ): String = valores.map(String::trim).filter(String::isNotBlank).joinToString(separador)

    private fun formatarCep(valor: String): String {
        val digitos = valor.filter(Char::isDigit)
        return if (digitos.length == 8) {
            "${digitos.substring(0, 2)}.${digitos.substring(2, 5)}-${digitos.substring(5)}"
        } else valor.trim()
    }


    private fun formatarDecimal(valor: Double) = formatOrderNumberPt(2, valor)
    private fun formatarQuantidadeTresCasas(valor: Double) = formatOrderNumberPt(3, valor)
}

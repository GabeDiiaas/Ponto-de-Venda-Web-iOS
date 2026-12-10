package com.example.pondovenda

import android.content.Context
import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.pondovenda.model.ClienteSelecionado
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import java.io.File
import java.io.FileOutputStream
import java.io.ByteArrayOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

fun gerarPedidoPDF(
    context: Context,
    clienteSelecionado: ClienteSelecionado,
    pedidoCodigo: String?,
    onComplete: (Boolean, String?, String?) -> Unit
) {
    // Validação do código do pedido
    val codigoValido = pedidoCodigo?.takeIf { it.isNotBlank() } ?: "SEM_CODIGO"

    // Criação do nome do arquivo com base no código do pedido e timestamp
    val fileName = "Pedido_${codigoValido.replace(Regex("[^a-zA-Z0-9_-]"), "_")}_${System.currentTimeMillis()}.pdf"

    try {
        val pdf = ByteArrayOutputStream()
        val document = Document(PageSize.A4)
        PdfWriter.getInstance(document, pdf)
        document.open()

        // Fontes
        val fontTitle = Font(Font.FontFamily.HELVETICA, 18f, Font.BOLD)
        val fontSection = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD)
        val fontNormal = Font(Font.FontFamily.HELVETICA, 12f)
        val fontBold = Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD)
        val fontSmall = Font(Font.FontFamily.HELVETICA, 10f)

        // Cabeçalho: Informações da empresa
        val empresaInfo = Paragraph().apply {
            add(Paragraph("PondoVenda Ltda", fontTitle))
            add(Paragraph("CNPJ: 12.345.678/0001-99", fontNormal))
            add(Paragraph("Endereço: Rua Exemplo, 123, Centro, Cidade - UF", fontNormal))
            add(Paragraph("Telefone: (11) 1234-5678", fontNormal))
            alignment = Element.ALIGN_CENTER
        }
        document.add(empresaInfo)
        document.add(Paragraph("\n"))

        // Título
        val tipoDocumento = if (clienteSelecionado.tipoVenda == "Orçamento") "Orçamento" else "Nota Fiscal"
        val titulo = Paragraph(tipoDocumento, fontTitle)
        titulo.alignment = Element.ALIGN_CENTER
        document.add(titulo)
        document.add(Paragraph("\n"))

        // Dados do Pedido
        document.add(Paragraph("Dados do Pedido", fontSection))
        val pedidoTable = PdfPTable(2).apply {
            widthPercentage = 100f
            setWidths(floatArrayOf(1f, 2f))
        }
        fun addPedidoCell(label: String, value: String) {
            pedidoTable.addCell(PdfPCell(Paragraph(label, fontNormal)).apply { border = PdfPCell.NO_BORDER })
            pedidoTable.addCell(PdfPCell(Paragraph(value, fontNormal)).apply { border = PdfPCell.NO_BORDER })
        }
        addPedidoCell("Código do Pedido:", codigoValido) // Usa o código validado
        addPedidoCell("Código do Cliente:", clienteSelecionado.codigoCliente ?: clienteSelecionado.codigo)
        addPedidoCell("Data/Hora:", clienteSelecionado.dataHora)
        addPedidoCell("Tipo de Operação:", clienteSelecionado.tipoVenda)
        document.add(pedidoTable)
        document.add(Paragraph("\n"))

        // Dados do Cliente
        document.add(Paragraph("Dados do Cliente", fontSection))
        val clienteTable = PdfPTable(2).apply {
            widthPercentage = 100f
            setWidths(floatArrayOf(1f, 2f))
        }
        fun addClienteCell(label: String, value: String) {
            clienteTable.addCell(PdfPCell(Paragraph(label, fontNormal)).apply { border = PdfPCell.NO_BORDER })
            clienteTable.addCell(PdfPCell(Paragraph(value, fontNormal)).apply { border = PdfPCell.NO_BORDER })
        }
        addClienteCell("Nome:", clienteSelecionado.nome)
        addClienteCell("CPF/CNPJ:", clienteSelecionado.cpfOuCnpj ?: "N/A")
        document.add(clienteTable)
        document.add(Paragraph("\n"))

        // Itens do Pedido (Tabela)
        document.add(Paragraph("Itens do Pedido", fontSection))
        val table = PdfPTable(5).apply {
            widthPercentage = 100f
            setWidths(floatArrayOf(1f, 3f, 1f, 1f, 1f))
            addCell(PdfPCell(Paragraph("Código", fontBold)).apply { backgroundColor = BaseColor.LIGHT_GRAY })
            addCell(PdfPCell(Paragraph("Descrição", fontBold)).apply { backgroundColor = BaseColor.LIGHT_GRAY })
            addCell(PdfPCell(Paragraph("Qtde", fontBold)).apply { backgroundColor = BaseColor.LIGHT_GRAY })
            addCell(PdfPCell(Paragraph("Preço Unit.", fontBold)).apply { backgroundColor = BaseColor.LIGHT_GRAY })
            addCell(PdfPCell(Paragraph("Total", fontBold)).apply { backgroundColor = BaseColor.LIGHT_GRAY })
        }
        val nf = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))
        clienteSelecionado.selectedProducts.forEach { produto ->
            val preco = produto.prodPreco?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
            val totalItem = preco * produto.quantidade
            table.addCell(PdfPCell(Paragraph(produto.proCodi ?: "N/A", fontNormal)))
            table.addCell(PdfPCell(Paragraph(produto.proDesc ?: "Sem descrição", fontNormal)))
            table.addCell(PdfPCell(Paragraph(produto.quantidade.toString(), fontNormal)))
            table.addCell(PdfPCell(Paragraph(nf.format(preco), fontNormal)))
            table.addCell(PdfPCell(Paragraph(nf.format(totalItem), fontNormal)))
        }
        document.add(table)
        document.add(Paragraph("\n"))

        // Totais
        val total = clienteSelecionado.selectedProducts.sumOf {
            (it.prodPreco?.replace(",", ".")?.toDoubleOrNull() ?: 0.0) * it.quantidade
        }
        val totalTable = PdfPTable(2).apply {
            widthPercentage = 100f
            setWidths(floatArrayOf(4f, 1f))
        }
        totalTable.addCell(PdfPCell(Paragraph("Total:", fontBold)).apply { border = PdfPCell.NO_BORDER })
        totalTable.addCell(PdfPCell(Paragraph(nf.format(total), fontBold)).apply { border = PdfPCell.NO_BORDER })
        document.add(totalTable)
        document.add(Paragraph("\n"))

        // Observações
        if (!clienteSelecionado.observacao.isNullOrBlank()) {
            document.add(Paragraph("Observações", fontSection))
            document.add(Paragraph(clienteSelecionado.observacao, fontNormal))
            document.add(Paragraph("\n"))
        }

        // Rodapé
        val rodape = Paragraph(
            "Documento gerado por PondoVenda. ${if (clienteSelecionado.tipoVenda == "Orçamento") "Sem validade fiscal." else ""}",
            fontSmall
        )
        rodape.alignment = Element.ALIGN_CENTER
        document.add(rodape)

        document.close()

        val location = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
            try {
                checkNotNull(resolver.openOutputStream(uri)).use(pdf::writeTo)
                val published = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                check(resolver.update(uri, published, null, null) == 1)
            } catch (error: Exception) {
                resolver.delete(uri, null, null)
                throw error
            }
            "${Environment.DIRECTORY_DOWNLOADS}/$fileName"
        } else {
            val directory = checkNotNull(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS))
            File(directory, fileName).also { saved ->
                FileOutputStream(saved).use(pdf::writeTo)
            }.absolutePath
        }

        // Exibir notificação
        showPedidoNotification(
            context = context,
            pedidoCodigo = codigoValido, // Usa o código validado
            clienteCodigo = clienteSelecionado.codigoCliente ?: clienteSelecionado.codigo,
            observacao = clienteSelecionado.observacao ?: "",
            clienteNome = clienteSelecionado.nome
        )

        // Chama o callback de sucesso com o caminho absoluto do arquivo
        onComplete(true, location, null)
    } catch (e: Exception) {
        e.printStackTrace()
        // Chama o callback de erro com a mensagem
        onComplete(false, null, "Erro ao gerar PDF: ${e.message}")
    }
}

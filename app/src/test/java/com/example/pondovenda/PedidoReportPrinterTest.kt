package com.example.pondovenda

import com.example.pondovenda.model.ClienteSelecionado
import com.example.pondovenda.model.PedidoRelatorioData
import com.example.pondovenda.model.PedidoRelatorioItem
import com.example.pondovenda.model.PedidoRelatorioLayout
import com.example.pondovenda.model.PedidoRelatorioPagamento
import com.example.pondovenda.model.ProdutoSelecionado
import com.example.pondovenda.shared.order.ReceiptPdf
import com.itextpdf.text.pdf.PdfReader
import com.itextpdf.text.pdf.parser.PdfTextExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PedidoReportPrinterTest {
    @Test
    fun exportaPedidoEmA4ComAcentosEContinuaTabelaNaProximaPagina() {
        val customer = ClienteSelecionado(
            nome = "JOÃO DE SÁ",
            cliNome = "JOÃO DE SÁ",
            codigo = "000123",
            cpfOuCnpj = "000.000.000-00",
            dataHora = "03/11/2026 10:00",
            tipoVenda = "Orçamento",
            observacao = "Entrega no balcão.",
            selectedProducts = List(55) { index ->
                ProdutoSelecionado(
                    proCodi = "${index + 1}",
                    proDesc = "Peça de reposição ${index + 1}",
                    prodPreco = "15,99",
                    quantidade = 1.0,
                )
            },
        )
        val arquivo = File("build/reports/pdf-qa/pedido-a4.pdf")
        arquivo.parentFile?.mkdirs()
        arquivo.writeBytes(ReceiptPdf.exportOrder(customer, "P-000123"))
        val reader = PdfReader(arquivo.absolutePath)
        try {
            assertEquals(2, reader.numberOfPages)
            assertEquals(595f, reader.getPageSize(1).width, .1f)
            assertEquals(842f, reader.getPageSize(1).height, .1f)
            val primeira = PdfTextExtractor.getTextFromPage(reader, 1)
            val segunda = PdfTextExtractor.getTextFromPage(reader, 2)
            assertTrue(primeira.contains("JOÃO DE SÁ"))
            assertTrue(primeira.contains("P-000123"))
            assertTrue(segunda.contains("Descrição"))
            assertTrue(segunda.contains("Peça de reposição 55"))
            assertTrue(segunda.contains("Entrega no balcão."))
        } finally {
            reader.close()
        }
    }

    private fun pedido() = PedidoRelatorioData(
        codigoPedido = 123,
        dataPedido = "03/11/2026",
        clienteCodigo = "0000000001",
        clienteNome = "CLIENTE DE TESTE",
        clienteTelefone = "(85) 3000-0000",
        vendedorCodigo = "059",
        vendedorNome = "VENDEDOR DE TESTE",
        observacao = "TROCA DE MERCADORIA SOMENTE COM DEFEITO DE FABRICACAO.",
        itens = listOf(
            PedidoRelatorioItem(
                codigo = "0000000821",
                eanOuReferencia = "7891075247727",
                descricao = "FITA ARAMADA METAL RO.151507",
                quantidade = 5.0,
                unidade = "RLO",
                valorUnitario = 15.99,
                descontoPercentual = 0.0,
                descontoValor = 0.0,
                valorTotal = 79.95,
                tamanho = "2.5CM 9,14M",
                cor = "VERMELHO",
                codigoImpressao = "7891075247727",
                tipoCodigoImpressao = "EAN"
            )
        ),
        pagamentos = listOf(
            PedidoRelatorioPagamento("001", "DINHEIRO", "03/11/2026", 79.95)
        ),
        quantidadeTotal = 5.0,
        pesoTotal = 0.0,
        valorBruto = 79.95,
        valorDesconto = 0.0,
        valorTotal = 79.95,
        empresaNome = "COMERCIO EXEMPLO",
        localizacaoCodigo = "001",
        operadorNome = "USUARIO LOGIN",
        clienteEndereco = "R PEDRO I",
        clienteNumero = "615",
        clienteBairro = "CENTRO",
        clienteCep = "60035100",
        clienteMunicipio = "FORTALEZA",
        clienteUf = "CE",
        clienteDocumento = "00.000.000/0001-00",
        clienteContato = "WILMA",
        clienteInscricaoEstadual = "123456789",
        clienteTelefoneContato = "(85) 9999-0000",
        cobrancaCodigo = "001",
        cobrancaDescricao = "DINHEIRO"
    )

    @Test
    fun geraRelatorioDe42ColunasEmRetrato() {
        val arquivo = File("build/reports/pdf-qa/pedido-42-colunas.pdf")
        arquivo.parentFile?.mkdirs()
        PedidoReportPrinter.gerarPdf(arquivo, pedido(), PedidoRelatorioLayout.COLUNAS_42)
        val reader = PdfReader(arquivo.absolutePath)
        try {
            val pagina = reader.getPageSize(1)
            val texto = PdfTextExtractor.getTextFromPage(reader, 1)
            assertEquals(72.1f * 72f / 25.4f, pagina.width, .1f)
            assertTrue(pagina.height > pagina.width)
            assertTrue(texto.contains("ORÇAMENTO - 03000012311"))
            assertTrue(texto.contains("CÓDIGO / EAN / REF"))
            assertTrue(texto.contains("FITA ARAMADA"))
            assertTrue(texto.contains("CANHOTO"))
            assertTrue(texto.contains("TROCA DE MERCADORIA SOMENTE COM DEFEITO"))
            assertFalse(texto.contains("PAGAMENTO"))
            assertFalse(texto.contains("CONFIRA SUA MERCADORIA"))
        } finally {
            reader.close()
        }
    }

    @Test
    fun clienteDiversosNaoExibeEnderecoNoRelatorioDe42Colunas() {
        val arquivo = File.createTempFile("pedido-42-diversos-", ".pdf")
        try {
            PedidoReportPrinter.gerarPdf(
                arquivo,
                pedido().copy(clienteCodigo = "0000000000", clienteNome = "CLIENTES DIVERSOS"),
                PedidoRelatorioLayout.COLUNAS_42
            )
            val reader = PdfReader(arquivo.absolutePath)
            try {
                val texto = PdfTextExtractor.getTextFromPage(reader, 1)
                assertTrue(texto.contains("CLIE:"))
                assertTrue(texto.contains("0000000000"))
                assertTrue(texto.contains("CLIENTES DIVERSOS"))
                assertFalse(texto.contains("Endereço"))
                assertFalse(texto.contains("R PEDRO I"))
                assertFalse(texto.contains("FORTALEZA"))
            } finally {
                reader.close()
            }
        } finally {
            arquivo.delete()
        }
    }

    @Test
    fun geraRelatorioDe80ColunasEmPaisagemComTabelaAmpla() {
        val arquivo = File("build/reports/pdf-qa/pedido-80-colunas.pdf")
        arquivo.parentFile?.mkdirs()
        PedidoReportPrinter.gerarPdf(arquivo, pedido(), PedidoRelatorioLayout.COLUNAS_80)

        val reader = PdfReader(arquivo.absolutePath)
        try {
            val pagina = reader.getPageSizeWithRotation(1)
            val texto = PdfTextExtractor.getTextFromPage(reader, 1)
            assertEquals(576f, pagina.width, .1f)
            assertEquals(396f, pagina.height, .1f)
            assertTrue(texto.contains("EAN"))
            assertTrue(texto.contains("T/COR"))
            assertTrue(texto.contains("FITA ARAMADA METAL"))
            assertTrue(texto.contains("PAGAMENTO"))
            assertTrue(texto.contains("TOTAL GERAL"))
            assertTrue(texto.contains("WILMA - (85) 9999-0000"))
        } finally {
            reader.close()
        }
    }

    @Test
    fun relatorioDe80ColunasPaginaPedidosLongosNoMesmoFormato() {
        val itemBase = pedido().itens.single()
        val itens = List(60) { index ->
            itemBase.copy(
                codigo = (8000 + index).toString().padStart(10, '0'),
                codigoImpressao = (8000 + index).toString().padStart(10, '0'),
                descricao = "PRODUTO DE TESTE ${index + 1}"
            )
        }
        val arquivo = File.createTempFile("pedido-80-longo-", ".pdf")
        try {
            PedidoReportPrinter.gerarPdf(
                arquivo,
                pedido().copy(
                    itens = itens,
                    quantidadeTotal = itens.sumOf { it.quantidade },
                    valorBruto = itens.sumOf { it.quantidade * it.valorUnitario },
                    valorTotal = itens.sumOf { it.valorTotal }
                ),
                PedidoRelatorioLayout.COLUNAS_80
            )
            val reader = PdfReader(arquivo.absolutePath)
            try {
                assertTrue(reader.numberOfPages > 1)
                repeat(reader.numberOfPages) { pageIndex ->
                    val pagina = reader.getPageSize(pageIndex + 1)
                    assertEquals(576f, pagina.width, .1f)
                    assertTrue(pagina.height in 396f..756f)
                }
                assertTrue(
                    PdfTextExtractor.getTextFromPage(reader, 2).contains("CONTINUAÇÃO")
                )
            } finally {
                reader.close()
            }
        } finally {
            arquivo.delete()
        }
    }
}

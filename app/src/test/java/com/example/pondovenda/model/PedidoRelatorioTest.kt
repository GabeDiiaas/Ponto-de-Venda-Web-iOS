package com.example.pondovenda.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PedidoRelatorioTest {
    private fun item(tamanho: String = "", cor: String = "") = PedidoRelatorioItem(
        codigo = "00000821",
        eanOuReferencia = null,
        descricao = "CAMISETA",
        quantidade = 1.0,
        unidade = "UN",
        valorUnitario = 10.0,
        descontoPercentual = 0.0,
        descontoValor = 0.0,
        valorTotal = 10.0,
        tamanho = tamanho,
        cor = cor
    )

    @Test
    fun formataTamanhoECorNaMesmaLinha() {
        assertEquals(
            "00000821 CAMISETA - M / AZUL",
            formatarIdentificacaoItemRelatorio(item(tamanho = "M", cor = "AZUL"))
        )
    }

    @Test
    fun naoExibeSeparadoresQuandoTamanhoECorEstaoVazios() {
        assertEquals(
            "00000821 CAMISETA",
            formatarIdentificacaoItemRelatorio(item())
        )
    }

    @Test
    fun aceitaSomenteTamanhoSemBarraVazia() {
        assertEquals(
            "00000821 CAMISETA - G",
            formatarIdentificacaoItemRelatorio(item(tamanho = "G"))
        )
    }

    @Test
    fun aceitaSomenteCorSemBarraVazia() {
        assertEquals(
            "00000821 CAMISETA - PRETO",
            formatarIdentificacaoItemRelatorio(item(cor = "PRETO"))
        )
    }

    @Test
    fun removeEspacosExternosDosCampos() {
        assertEquals(
            "00000821 CAMISETA - M / AZUL",
            formatarIdentificacaoItemRelatorio(item(tamanho = " M ", cor = " AZUL "))
        )
    }
}

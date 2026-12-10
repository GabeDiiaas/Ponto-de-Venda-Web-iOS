package com.example.pondovenda.model

data class CaixaAcessoResponse(
    val permitido: Boolean,
    val mensagem: String? = null,
    val motivo: String? = null
)

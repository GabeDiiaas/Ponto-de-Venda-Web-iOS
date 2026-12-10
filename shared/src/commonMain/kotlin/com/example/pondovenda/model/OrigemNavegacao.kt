package com.example.pondovenda.model

data class OrigemNavegacao(
    val origem: String,  // "cliente_detalhes", "cadastro_produto", etc.
    val cpf: String? = null,
    val locCodi: String = "",
    val empCodi: String = "",
    val cxaCodi: String = "",
    val venCodi: String = "",
    val usCD: String = "",
    val userName: String = ""
)

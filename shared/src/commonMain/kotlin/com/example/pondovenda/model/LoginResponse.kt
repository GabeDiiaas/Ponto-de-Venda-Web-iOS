package com.example.pondovenda.model

@kotlinx.serialization.Serializable
data class LoginRequest(val conta: String, val email: String, val senha: String)

@kotlinx.serialization.Serializable
data class LoginResponse(
    val token: String? = null,
    val instancia: String? = null,
    val usuario: UsuarioAutenticado? = null
)

@kotlinx.serialization.Serializable
data class UsuarioAutenticado(
    val usCd: String? = null,
    val email: String? = null,
    val nome: String? = null,
    val empCodi: String? = null,
    val locCodi: String? = null,
    val cxaCodi: String? = null,
    val venCodi: String? = null,
    val tipoVenda: String? = null,
    val parametroValid: String? = null
)

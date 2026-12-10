package com.example.pondovenda.AppDatabase

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "usuario_logins")
data class UsuarioLoginEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userUS: String,
    val email: String,
    val acesso: String,
    val nome: String,
    val locCodi: String,
    val tipoVenda: String,
    val empCodi: String,
    val cxaCodi: String,
    val venCodi: String,
    val parametroValid: String,
    val instancia: String? = null
)

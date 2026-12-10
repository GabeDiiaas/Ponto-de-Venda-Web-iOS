package com.example.pondovenda.AppDatabase


import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "localization_users")
data class LocalizationUserEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val codigo: String,
    val nome: String,
    val endereco: String,
    val nomeFantasia: String,
    val localUS: String,
    val exibeNoApp: String? = null,
    val cliCodi: String? = null,
    val locTabPrecTransf: String? = null,
    val uf: String? = null,
    val situacao: String? = null
)

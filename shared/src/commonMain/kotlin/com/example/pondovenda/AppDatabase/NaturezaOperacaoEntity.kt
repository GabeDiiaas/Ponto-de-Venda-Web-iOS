package com.example.pondovenda.AppDatabase

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "naturezas_operacao")
data class NaturezaOperacaoEntity(
    @PrimaryKey val codigo: String,
    val descricao: String,
    val nopUsadoApp: String? = null,
    val nopEstq: Int? = null,
    val cfoCodi: String? = null
)

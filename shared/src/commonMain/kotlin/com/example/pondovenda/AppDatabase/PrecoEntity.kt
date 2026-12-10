package com.example.pondovenda.AppDatabase

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index


@Entity(
    tableName = "precos",
    indices = [
        Index(value = ["matCodi", "locCodi", "cxaCodi", "tipo", "tabela"], unique = true)
    ]
)
data class PrecoEntity(
    @PrimaryKey(autoGenerate = false)
    val id: String, // Usaremos matCodi + locCodi + cxaCodi + tipo como ID único

    val matCodi: String,
    val locCodi: String,
    val cxaCodi: String,
    val tipo: String,
    val valor: Double,
    val tabQtd1: Int,
    val tabQtd2: Int,
    val tabQtd3: Int,
    val tabQtd4: Int,
    val tabela: Int? = null
) {
    companion object {
        fun fromPreco(preco: Preco): PrecoEntity {
            val id = "${preco.matCodi}_${preco.locCodi}_${preco.cxaCodi}_${preco.tipo}_${preco.tabela ?: 0}"
            return PrecoEntity(
                id = id,
                matCodi = preco.matCodi,
                locCodi = preco.locCodi,
                cxaCodi = preco.cxaCodi,
                tipo = preco.tipo,
                valor = preco.valor,
                tabQtd1 = preco.tabQtd1,
                tabQtd2 = preco.tabQtd2,
                tabQtd3 = preco.tabQtd3,
                tabQtd4 = preco.tabQtd4,
                tabela = preco.tabela
            )
        }
    }
}

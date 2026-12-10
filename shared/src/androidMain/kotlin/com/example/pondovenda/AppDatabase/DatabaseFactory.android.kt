package com.example.pondovenda.AppDatabase

import android.content.Context
import androidx.room.Room

object AndroidDatabaseFactory {
    @Volatile private var instance: DatabasePontoVenda? = null

    fun get(context: Context): DatabasePontoVenda = instance ?: synchronized(this) {
        instance ?: DatabasePontoVenda.open(
            Room.databaseBuilder<DatabasePontoVenda>(
                context.applicationContext,
                context.getDatabasePath(DatabasePontoVenda.FILE_NAME).absolutePath,
            )
        ).also { instance = it }
    }
}

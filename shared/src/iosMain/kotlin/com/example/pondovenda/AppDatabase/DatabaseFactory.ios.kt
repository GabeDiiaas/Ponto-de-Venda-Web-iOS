package com.example.pondovenda.AppDatabase

import androidx.room.Room
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

@OptIn(ExperimentalForeignApi::class)
internal fun openLocalDatabase(): DatabasePontoVenda {
    val directory = requireNotNull(
        NSFileManager.defaultManager.URLForDirectory(
            NSApplicationSupportDirectory, NSUserDomainMask, null, true, null,
        )?.path
    )
    return DatabasePontoVenda.open(
        Room.databaseBuilder<DatabasePontoVenda>("$directory/${DatabasePontoVenda.FILE_NAME}")
    )
}

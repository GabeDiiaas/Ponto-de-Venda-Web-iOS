package com.example.pondovenda

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

fun showPedidoNotification(
    context: Context,
    pedidoCodigo: String,
    clienteCodigo: String,
    observacao: String,
    clienteNome: String
) {
    val channelId = "pedido_channel"
    val notificationId = 1

    // Criar canal de notificação (Android 8+)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            channelId,
            "Pedidos",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notificações de pedidos gerados"
            enableVibration(true)
        }
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)
    }

    // Construir notificação
    val notification = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.ic_dialog_info) // Ícone padrão do Android
        .setContentTitle("PDF Gerado - Pedido $pedidoCodigo")
        .setContentText("Cliente: $clienteCodigo ($clienteNome)\nObservação: $observacao")
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .build()

    // Verificar permissão POST_NOTIFICATIONS (Android 13+)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            with(NotificationManagerCompat.from(context)) {
                notify(notificationId, notification)
            }
        } else {
            // Permissão não concedida, exibir Toast como fallback
            Toast.makeText(
                context,
                "Notificação bloqueada: Permissão de notificação necessária",
                Toast.LENGTH_LONG
            ).show()
        }
    } else {
        // Para versões anteriores, exibir notificação diretamente
        with(NotificationManagerCompat.from(context)) {
            notify(notificationId, notification)
        }
    }
}
package com.example.pondovenda.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocalGroceryStore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pondovenda.viewmodel.SyncViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

enum class DrawerSection { ORDERS, CLIENTS, PRODUCTS, OPTIONS }

@Composable
fun PdvDrawerContent(
    currentRoute: DrawerSection?,
    scope: CoroutineScope,
    drawerState: DrawerState,
    userName: String,
    syncViewModel: SyncViewModel,
    onNavigate: (DrawerSection) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lastSync by syncViewModel.lastSyncTimestamp.collectAsState()

    ModalDrawerSheet(
        modifier = modifier.fillMaxWidth(0.7f),
        drawerContainerColor = Color(0xFFF5F7FA),
        drawerShape = RectangleShape,
        windowInsets = WindowInsets(0)
    ) {
        // Cabeçalho do usuário — sem statusBarsPadding aqui,
        // pois o ModalNavigationDrawer pai já usa systemBarsPadding()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF027DB8), Color(0xFF0288D1))
                    )
                )
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.15f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.3f),
                                        Color.White.copy(alpha = 0.15f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Perfil",
                            tint = Color.Gray,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = userName,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Usuário do Sistema",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Pedidos
        NavigationDrawerItem(
            label = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Article,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp).clip(CircleShape)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text("Pedidos", fontWeight = FontWeight.Normal)
                }
            },
            selected = currentRoute == DrawerSection.ORDERS,
            onClick = {
                scope.launch { drawerState.close() }
                onNavigate(DrawerSection.ORDERS)
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            colors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = Color(0xFF027DB8),
                selectedTextColor = Color.White,
                unselectedTextColor = Color(0xFF424242),
                selectedIconColor = Color.Gray,
                unselectedIconColor = Color.Gray
            )
        )

        // Clientes
        NavigationDrawerItem(
            label = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Group,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp).clip(CircleShape)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text("Clientes", fontWeight = FontWeight.Normal)
                }
            },
            selected = currentRoute == DrawerSection.CLIENTS,
            onClick = {
                scope.launch { drawerState.close() }
                onNavigate(DrawerSection.CLIENTS)
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            colors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = Color(0xFF027DB8),
                selectedTextColor = Color.White,
                unselectedTextColor = Color(0xFF424242),
                selectedIconColor = Color.Gray,
                unselectedIconColor = Color.Gray
            )
        )

        // Produtos
        NavigationDrawerItem(
            label = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.LocalGroceryStore,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp).clip(CircleShape)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text("Produtos", fontWeight = FontWeight.Normal)
                }
            },
            selected = currentRoute == DrawerSection.PRODUCTS,
            onClick = {
                scope.launch { drawerState.close() }
                onNavigate(DrawerSection.PRODUCTS)
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            colors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = Color(0xFF027DB8),
                selectedTextColor = Color.White,
                unselectedTextColor = Color(0xFF424242),
                selectedIconColor = Color.Gray,
                unselectedIconColor = Color.Gray
            )
        )

        Spacer(modifier = Modifier.height(8.dp))
        Divider(color = Color(0xFFE0E0E0), thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(modifier = Modifier.height(8.dp))

        // Opções
        NavigationDrawerItem(
            label = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp).clip(CircleShape)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text("Opções", fontWeight = FontWeight.Normal)
                }
            },
            selected = currentRoute == DrawerSection.OPTIONS,
            onClick = {
                scope.launch { drawerState.close() }
                onNavigate(DrawerSection.OPTIONS)
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            colors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = Color(0xFF027DB8),
                selectedTextColor = Color.White,
                unselectedTextColor = Color(0xFF424242),
                selectedIconColor = Color.Gray,
                unselectedIconColor = Color.Gray
            )
        )

        Spacer(modifier = Modifier.height(8.dp))
        Divider(color = Color(0xFFE0E0E0), thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(modifier = Modifier.height(8.dp))

        // Sair
        NavigationDrawerItem(
            label = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp).clip(CircleShape)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text("Sair", color = Color(0xFFE53935))
                }
            },
            selected = false,
            onClick = {
                scope.launch { drawerState.close() }
                onLogout()
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            colors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = Color(0xFFFFEBEE),
                selectedTextColor = Color(0xFFE53935),
                unselectedTextColor = Color(0xFFE53935),
                selectedIconColor = Color.Gray,
                unselectedIconColor = Color.Gray
            )
        )

        Spacer(modifier = Modifier.weight(1f))

        // Sincronização
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD)),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Sync,
                    contentDescription = "Sincronizar",
                    tint = Color.Gray,
                    modifier = Modifier.size(20.dp).clip(CircleShape)
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Sincronização",
                        color = Color(0xFF027DB8),
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp
                    )
                    lastSync?.let { syncTime ->
                        Text(text = syncTime, color = Color(0xFF666666), fontSize = 12.sp)
                    } ?: Text(
                        text = "Não sincronizado",
                        color = Color(0xFF999999),
                        fontSize = 12.sp,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                    )
                }
            }
        }

        // ✅ Respeita a barra de navegação do celular (botões home/back/recents)
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

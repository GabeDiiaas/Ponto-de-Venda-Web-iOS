package com.example.pondovenda.screen.Login

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.geometry.Offset

import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import com.example.pondovenda.shared.resources.Res
import com.example.pondovenda.shared.resources.logo_tela1

@Composable
fun ScreenLoginContent(
    conta: String,
    onContaChange: (String) -> Unit,
    email: String,
    onEmailChange: (String) -> Unit,
    senha: String,
    onSenhaChange: (String) -> Unit,
    senhaVisivel: Boolean,
    onSenhaVisivelToggle: () -> Unit,
    salvarDados: Boolean,
    onSalvarDadosChange: (Boolean) -> Unit,
    isLoading: Boolean,
    onLoginClick: () -> Unit,
    showDialog: Boolean,
    errorMessage: String?,
    onDialogDismiss: () -> Unit
) {
    val azulPrimario = Color(0xFF027DB8)
    val azulBotao = Color(0xFF027DB8)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(horizontal = 24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(bottom = 40.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // ── Logo ──
            Image(
                painter = painterResource(Res.drawable.logo_tela1),
                contentDescription = "Logo",
                modifier = Modifier
                    .height(150.dp)
                    .width(270.dp)
            )



            Text(
                text = "PONTO DE VENDAS",
                color = Color(0xFF1A3A8F),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(3.dp))

            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(1.dp)
                    .background(Color(0xFFCCCCCC))
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Acesse sua conta para continuar",
                color = Color(0xFF888888),
                fontSize = 13.sp
            )

            Spacer(modifier = Modifier.height(28.dp))

            // ── Campo Conta ──
            FieldLabel(icon = Icons.Default.Person, label = "Conta", tint = Color.Black)
            Spacer(modifier = Modifier.height(4.dp))
            StyledTextField(
                value = conta,
                onValueChange = onContaChange,
                placeholder = "Digite sua conta",
                trailingIcon = {
                    Icon(Icons.Default.Dialpad, contentDescription = null, tint = Color(0xFFAAAAAA))
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // ── Campo Email ──
            FieldLabel(icon = Icons.Default.Email, label = "Email", tint = Color.Black)
            Spacer(modifier = Modifier.height(4.dp))
            StyledTextField(
                value = email,
                onValueChange = onEmailChange,
                placeholder = "Digite seu email",
                trailingIcon = {
                    Icon(Icons.Default.Email, contentDescription = null, tint = Color(0xFFAAAAAA))
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // ── Campo Senha ──
            FieldLabel(icon = Icons.Default.Lock, label = "Senha", tint = Color.Black)
            Spacer(modifier = Modifier.height(4.dp))
            StyledTextField(
                value = senha,
                onValueChange = onSenhaChange,
                placeholder = "••••••••",
                visualTransformation = if (senhaVisivel) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = onSenhaVisivelToggle) {
                        Icon(
                            imageVector = if (senhaVisivel) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = null,
                            tint = Color(0xFFAAAAAA)
                        )
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(salvarDados, enabled = !isLoading, role = Role.Checkbox, onValueChange = onSalvarDadosChange),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = salvarDados,
                    onCheckedChange = null,
                    enabled = !isLoading,
                    colors = CheckboxDefaults.colors(checkedColor = azulPrimario)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Salvar senha", fontSize = 13.sp)
            }

            // ── Botão Entrar ──
            Button(
                onClick = onLoginClick,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = azulBotao,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                enabled = !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                } else {
                    Icon(Icons.Default.Login, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Entrar", fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 2.sp)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // ── Badge segurança ──
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F7FF)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(azulPrimario, shape = RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Seus dados estão protegidos", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF1A1A1A))
                        Text("Ambiente seguro e criptografado", fontSize = 11.sp, color = Color(0xFF888888))
                    }
                }
            }


            Spacer(modifier = Modifier.height(12.dp))

        }

        // ── Versão no rodapé ──
        Text(
            text = "Versão 1.1.0",
            fontSize = 12.sp,
            color = Color(0xFFAAAAAA),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        )

    }

    // ── Diálogo de erro ──
    if (showDialog) {
        AlertDialog(
            onDismissRequest = onDialogDismiss,
            icon = {
                Icon(
                    imageVector = if (errorMessage?.contains("conexão", true) == true) Icons.Default.WifiOff else Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color(0xFFD32F2F),
                    modifier = Modifier.size(48.dp)
                )
            },
            title = {
                Text("Atenção", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontSize = 20.sp, modifier = Modifier.fillMaxWidth())
            },
            text = {
                Text(errorMessage ?: "Erro desconhecido.", textAlign = TextAlign.Center, fontSize = 16.sp, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(
                    onClick = onDialogDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF027DB8)),
                    shape = RoundedCornerShape(0.dp)
                ) { Text("OK", color = Color.White) }
            },
            shape = RoundedCornerShape(6.dp),
            containerColor = Color.White
        )
    }

}

// ── Composables auxiliares ──

@Composable
private fun FieldLabel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF3A3A3A))
    }
}

@Composable
private fun StyledTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = Color(0xFFBBBBBB), fontSize = 14.sp) },
        trailingIcon = trailingIcon,
        visualTransformation = visualTransformation,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFF027DB8),
            unfocusedBorderColor = Color.Gray,
            cursorColor = Color(0xFF027DB8),
            focusedLabelColor = Color(0xFF027DB8),
            selectionColors = TextSelectionColors(
                handleColor = Color(0xFF027DB8),
                backgroundColor = Color(0xFFB3E5FC)
            )
        )
    )
}

@Preview
@Composable
fun ScreenLoginPreview() {
    ScreenLoginContent(
        conta = "123",
        onContaChange = {},
        email = "usuario@empresa.com",
        onEmailChange = {},
        senha = "password123",
        onSenhaChange = {},
        senhaVisivel = false,
        onSenhaVisivelToggle = {},
        salvarDados = true,
        onSalvarDadosChange = {},
        isLoading = false,
        onLoginClick = {},
        showDialog = false,
        errorMessage = null,
        onDialogDismiss = {}
    )
}

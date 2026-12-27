package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.onGoogleSignInClicked
import com.example.ui.components.ImperialMetallicButton
import com.example.ui.components.ImperialReticleLoader
import com.example.ui.components.MidnightBackdrop
import com.example.ui.components.PrecisionCard
import com.example.ui.components.PulsingHeartAppIcon
import com.example.ui.theme.LocalEditionTheme

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var isCheckingAutoSignIn by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingAutoSignIn = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isCheckingAutoSignIn = false
            },
            scope = scope
        )
    }

    val edition = LocalEditionTheme.current
    val goldAccent = edition.bevelHighlightColor ?: edition.tertiaryAccent

    Scaffold(
        containerColor = Color.Transparent
    ) { padding ->
        MidnightBackdrop(
            glowColor = edition.primaryAccent,
            modifier = Modifier.padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 460.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PulsingHeartAppIcon(
                        size = 86.dp,
                        cornerRadius = 22.dp,
                        glowColor = if (edition.isImperialArmorBackdrop) edition.primaryAccent else edition.dangerAccent
                    )

                    Spacer(Modifier.height(22.dp))

                    Text(
                        text = "REGENERATION",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = "AI-Powered Digital Discipline & NEET Preparation Ecosystem",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(26.dp))

                    PrecisionCard(
                        modifier = Modifier.fillMaxWidth(),
                        elevated = edition.isImperialArmorBackdrop,
                        borderColor = (if (edition.isImperialArmorBackdrop) edition.gunmetalBorder else edition.primaryAccent).copy(alpha = 0.72f),
                        accentGlow = edition.primaryAccent
                    ) {
                        FeaturePillarRow(
                            icon = Icons.Filled.QueryStats,
                            accentColor = edition.secondaryAccent,
                            title = "Real Android Screen-Time Telemetry",
                            body = "Live UsageStatsManager analytics — never simulated or fabricated."
                        )
                        Spacer(Modifier.height(14.dp))
                        FeaturePillarRow(
                            icon = Icons.Filled.Lock,
                            accentColor = edition.dangerAccent,
                            title = "Deep Lock & Authorized App Blocker",
                            body = "Strict schedules, daily limits, and deliberate friction overrides."
                        )
                        Spacer(Modifier.height(14.dp))
                        FeaturePillarRow(
                            icon = Icons.Filled.School,
                            accentColor = goldAccent,
                            title = "NEET Syllabus, Mock Scores & Focus",
                            body = "25/50/90m focus blocks synced with Physics, Chemistry & Biology progress."
                        )
                        Spacer(Modifier.height(14.dp))
                        FeaturePillarRow(
                            icon = Icons.Filled.AutoAwesome,
                            accentColor = edition.primaryAccent,
                            title = "AI Discipline & NCERT Mentor",
                            body = "Personalized daily briefs and real-time concept guidance."
                        )
                    }

                Spacer(Modifier.height(24.dp))

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }

                if (edition.isImperialArmorBackdrop && isCheckingAutoSignIn) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        ImperialReticleLoader(size = 42.dp)
                        Text(
                            text = "Restoring session...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    ImperialMetallicButton(
                        text = if (isLoading) "Signing in..." else if (isCheckingAutoSignIn) "Restoring session..." else stringResource(R.string.sign_in_with_google),
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading && !isCheckingAutoSignIn,
                        loading = isLoading || isCheckingAutoSignIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button")
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Your focus streaks, blocking policies, and NEET records are encrypted and isolated per account in cloud sync.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        }
    }
}

@Composable
private fun FeaturePillarRow(
    icon: ImageVector,
    accentColor: androidx.compose.ui.graphics.Color,
    title: String,
    body: String
) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = accentColor,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

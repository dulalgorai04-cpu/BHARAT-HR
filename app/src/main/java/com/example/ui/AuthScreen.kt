package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.i18n.AppLanguage
import com.example.i18n.trStatic
import com.example.ui.theme.BharatBlue
import com.example.ui.theme.BharatNavy
import com.example.ui.theme.BharatNavyDark
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var lang by remember { mutableStateOf(AppLanguage.EN) }
    var loginModeTab by remember { mutableIntStateOf(0) } // 0 = Mobile OTP Link, 1 = Employee ID Link
    var mobileInput by remember { mutableStateOf("") }
    var empCodeInput by remember { mutableStateOf("") }
    var companyCodeInput by remember { mutableStateOf("APEX-JH01") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var supportOpen by remember { mutableStateOf(false) }

    // Silent startup auto sign-in using GetGoogleIdOption (one option per request)
    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(BharatNavyDark, BharatNavy, Color(0xFF174B8A))
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Language Toggle
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Language,
                            contentDescription = "Language Switch",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp).padding(start = 4.dp)
                        )
                        TextButton(
                            onClick = { lang = if (lang == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN },
                            modifier = Modifier.testTag("auth_language_toggle")
                        ) {
                            Text(
                                text = if (lang == AppLanguage.EN) "English / हिन्दी" else "हिन्दी / English",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Branded BH Crest matching Blueprint Page 1
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "BH",
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(3.dp)
                            .background(Color(0xFFF59E0B), RoundedCornerShape(2.dp))
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "BHARAT HR",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                letterSpacing = 1.5.sp
            )
            Text(
                text = trStatic(
                    lang,
                    "Excel-Based Multi-Company Statutory HRMS",
                    "एक्सेल-आधारित मल्टी-कंपनी वैधानिक एचआरएमएस"
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.82f),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(22.dp))

            // Main Auth Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = trStatic(lang, "Workspace Sign In", "कार्यक्षेत्र साइन-इन"),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = trStatic(
                            lang,
                            "Verify with Google Sign-In to access your isolated company workspace (Super Admin, Company HR, or Employee).",
                            "अपने सुरक्षित कंपनी कार्यक्षेत्र (सुपर एडमिन, कंपनी एचआर या कर्मचारी) हेतु Google साइन-इन से सत्यापित करें।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(14.dp))

                    // Login Mode Selector Tabs (Mobile OTP & Employee ID Identity Linking)
                    TabRow(
                        selectedTabIndex = loginModeTab,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp))
                    ) {
                        Tab(
                            selected = loginModeTab == 0,
                            onClick = { loginModeTab = 0 },
                            modifier = Modifier.testTag("tab_mobile_otp"),
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.PhoneAndroid, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(trStatic(lang, "Mobile + OTP", "मोबाइल + OTP"), maxLines = 1)
                                }
                            }
                        )
                        Tab(
                            selected = loginModeTab == 1,
                            onClick = { loginModeTab = 1 },
                            modifier = Modifier.testTag("tab_emp_id"),
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Badge, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(trStatic(lang, "Employee ID", "कर्मचारी ID"), maxLines = 1)
                                }
                            }
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    if (loginModeTab == 0) {
                        OutlinedTextField(
                            value = mobileInput,
                            onValueChange = { mobileInput = it.filter { ch -> ch.isDigit() || ch == '+' }.take(14) },
                            label = { Text(trStatic(lang, "Registered Mobile Number (Optional Link)", "पंजीकृत मोबाइल नंबर (वैकल्पिक लिंक)")) },
                            placeholder = { Text("+91 98XXXXXX00") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("mobile_input")
                        )
                    } else {
                        OutlinedTextField(
                            value = companyCodeInput,
                            onValueChange = { companyCodeInput = it.uppercase().take(24) },
                            label = { Text(trStatic(lang, "Company Code", "कंपनी कोड")) },
                            leadingIcon = { Icon(Icons.Filled.Business, null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("company_code_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = empCodeInput,
                            onValueChange = { empCodeInput = it.uppercase().take(24) },
                            label = { Text(trStatic(lang, "Employee ID (e.g. EMP-101)", "कर्मचारी ID (उदा. EMP-101)")) },
                            leadingIcon = { Icon(Icons.Filled.Badge, null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("emp_id_input")
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = trStatic(
                            lang,
                            "Cloud identity is secured via Google Sign-In (zero plaintext passwords or stored OTPs). Phone/Employee ID links directly to your verified workspace account.",
                            "क्लाउड पहचान Google साइन-इन द्वारा सुरक्षित है। मोबाइल/कर्मचारी ID आपके सत्यापित खाते से जुड़ता है।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (errorMsg != null) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = StatusErrorBg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMsg!!,
                                color = StatusError,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    // Primary Interactive Google Sign-In Button (Credential Manager GetSignInWithGoogleOption)
                    Button(
                        onClick = {
                            errorMsg = null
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
                                    errorMsg = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BharatBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = trStatic(lang, "Sign in with Google", "Google से साइन-इन करें"),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = { supportOpen = !supportOpen }) {
                            Text(trStatic(lang, "Forgot Password / Help", "सहायता / पासवर्ड रीसेट"))
                        }
                        FilterChip(
                            selected = true,
                            onClick = {},
                            leadingIcon = { Icon(Icons.Filled.Security, null, Modifier.size(14.dp)) },
                            label = { Text("37 Sheets", style = MaterialTheme.typography.labelMedium) }
                        )
                    }

                    if (supportOpen) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                        ) {
                            Text(
                                text = trStatic(
                                    lang,
                                    "Need SMS OTP or Employee Password recovery? Contact your Company HR Administrator or sign in using your verified Google Workspace email.",
                                    "मोबाइल OTP या कर्मचारी ID सहायता हेतु अपने कंपनी एचआर एडमिन से संपर्क करें या सत्यापित Google खाते से लॉगिन करें।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "FORM XVI • FORM XVII • FORM XIX • FORM No. 15 • FORM XXIV • ESIC Reg 66",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f),
                textAlign = TextAlign.Center
            )
        }
    }
}

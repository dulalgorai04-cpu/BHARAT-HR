package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.BharatHrRepository
import com.example.ui.AuthScreen
import com.example.ui.BharatHrShell
import com.example.ui.theme.BharatHrTheme
import com.example.viewmodel.BharatHrViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BharatHrTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    val authUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    if (authUser == null) {
        AuthScreen(onAuthSuccess = { /* authStateFlow automatically transitions into BharatHrShell */ })
    } else {
        val uid = authUser!!.uid
        val displayName = authUser!!.displayName.orEmpty().ifBlank { "Bharat HR User" }
        val email = authUser!!.email.orEmpty()

        key(uid) {
            val app = context.applicationContext
            val db = remember(app) {
                FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
            }
            val repository = remember(db) {
                BharatHrRepository(db, Firebase.auth)
            }
            val factory = remember(uid, repository) {
                viewModelFactory {
                    addInitializer(BharatHrViewModel::class) {
                        BharatHrViewModel(
                            repository = repository,
                            currentUserId = uid,
                            currentUserDisplayName = displayName,
                            currentUserEmail = email
                        )
                    }
                }
            }
            val viewModel: BharatHrViewModel = viewModel(key = uid, factory = factory)

            BharatHrShell(
                viewModel = viewModel,
                onSignOut = {
                    signOutUser(credentialManager = credentialManager, scope = scope)
                }
            )
        }
    }
}

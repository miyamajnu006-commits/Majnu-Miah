package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.LosSantoshRepository
import com.example.data.authStateFlow
import com.example.ui.AuthScreen
import com.example.ui.GameScreen
import com.example.ui.LobbyScreen
import com.example.ui.theme.LosSantoshTheme
import com.example.viewmodel.LosSantoshViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LosSantoshTheme {
                LosSantoshApp()
            }
        }
    }
}

@Composable
fun LosSantoshApp() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val viewModel: LosSantoshViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        LosSantoshViewModel(
                            repository = LosSantoshRepository(db),
                            currentUserId = user.uid,
                            initialDisplayName = user.displayName ?: "Driver_${user.uid.take(4)}",
                        )
                    }
                },
            )

            val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
            val session = activeSession
            if (session == null) {
                LobbyScreen(viewModel = viewModel)
            } else {
                GameScreen(viewModel = viewModel, session = session)
            }
        }
    }
}

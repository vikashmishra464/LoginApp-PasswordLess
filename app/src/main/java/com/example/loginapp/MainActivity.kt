package com.example.loginapp

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.loginapp.ui.LoginScreen
import com.example.loginapp.ui.OtpScreen
import com.example.loginapp.ui.SessionScreen
import com.example.loginapp.viewmodel.AuthState
import com.example.loginapp.viewmodel.AuthViewModel

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val viewModel: AuthViewModel = viewModel()
                    val state by viewModel.state.collectAsState()

                    when (val s = state) {
                        is AuthState.Login -> LoginScreen(
                            state = s,
                            onEmailChange = viewModel::onEmailChange,
                            onSendOtp = viewModel::sendOtp
                        )
                        is AuthState.OtpSent -> OtpScreen(
                            state = s,
                            onOtpChange = viewModel::onOtpChange,
                            onVerify = viewModel::verifyOtp,
                            onResendOtp = viewModel::resendOtp
                        )
                        is AuthState.Session -> SessionScreen(
                            state = s,
                            onLogout = viewModel::logout
                        )
                    }
                }
            }
        }
    }
}

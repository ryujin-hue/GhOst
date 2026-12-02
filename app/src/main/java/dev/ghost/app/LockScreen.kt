package dev.ghost.app

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Full-screen gate shown while the app lock is engaged.
 *
 * Uses [BiometricPrompt] when the device supports biometrics, and always offers
 * the PIN fallback so a device without enrolled biometrics is never locked out.
 */
@Composable
fun LockScreen(viewModel: RootViewModel) {
    val lockState by viewModel.lockState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    var pin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    val biometricAvailable = remember {
        val manager = BiometricManager.from(context)
        manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    val prompt = remember(activity) {
        if (activity == null) return@remember null
        BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.onBiometricSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    pinError = errString.toString()
                }
            }
        )
    }

    LaunchedEffect(biometricAvailable) {
        if (biometricAvailable) {
            prompt?.authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Unlock GhOst")
                    .setSubtitle("Confirm your identity to continue")
                    .setNegativeButtonText("Use PIN")
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    .build()
            )
        }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("GhOst is locked", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Enter your PIN to unlock the app.",
                style = MaterialTheme.typography.bodyMedium
            )

            OutlinedTextField(
                value = pin,
                onValueChange = {
                    pin = it.filter(Char::isDigit).take(8)
                    pinError = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("PIN") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                isError = pinError != null,
                supportingText = { pinError?.let { Text(it) } }
            )

            Button(
                onClick = {
                    if (!viewModel.unlockWithPin(pin)) {
                        pin = ""
                        pinError = "Incorrect PIN."
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Unlock") }

            if (biometricAvailable) {
                TextButton(onClick = {
                    prompt?.authenticate(
                        BiometricPrompt.PromptInfo.Builder()
                            .setTitle("Unlock GhOst")
                            .setNegativeButtonText("Use PIN")
                            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                            .build()
                    )
                }) { Text("Use biometrics") }
            }

            if (lockState.error != null) {
                Text(lockState.error!!, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

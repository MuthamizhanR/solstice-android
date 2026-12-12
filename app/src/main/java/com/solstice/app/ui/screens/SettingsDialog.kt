package com.solstice.app.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.AccountPicker
import com.solstice.app.data.prefs.UserProfileSettings
import com.solstice.app.ui.theme.LocalSolsticeColors

@Composable
fun SettingsDialog(
    settings: UserProfileSettings,
    onDismiss: () -> Unit,
    onSave: ((UserProfileSettings) -> UserProfileSettings) -> Unit,
    onTestNimConnection: () -> Unit,
    onSyncDriveApi: () -> Unit,
    onGoogleAccountSelected: (String, String) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalSolsticeColors.current

    var userName by remember(settings) { mutableStateOf(settings.userName) }
    var geminiApiKeysRaw by remember(settings) { mutableStateOf(settings.geminiApiKeysRaw) }
    var nimApiKeysRaw by remember(settings) { mutableStateOf(settings.nimApiKeysRaw) }
    var roundRobinEnabled by remember(settings) { mutableStateOf(settings.roundRobinEnabled) }
    var nimBaseUrl by remember(settings) { mutableStateOf(settings.nimBaseUrl) }
    var visionModel by remember(settings) { mutableStateOf(settings.visionModel) }
    var companionModel by remember(settings) { mutableStateOf(settings.companionModel) }
    var proactiveEnabled by remember(settings) { mutableStateOf(settings.proactiveCheckInsEnabled) }
    var fractureSite by remember(settings) { mutableStateOf(settings.fractureSite) }
    var vaultPassphrase by remember(settings) { mutableStateOf(settings.driveVaultPassphrase) }

    // Real Google Account Picker fallback (always works on any Android phone/tablet even without custom OAuth SHA-1!)
    val accountPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val email = result.data?.getStringExtra(android.accounts.AccountManager.KEY_ACCOUNT_NAME).orEmpty()
            if (email.isNotBlank()) {
                val display = email.substringBefore("@").replaceFirstChar { it.uppercase() }
                onGoogleAccountSelected(email, display)
            }
        }
    }

    // Native Google Sign-In launcher (falls back seamlessly to Android Account Picker if SHA-1 isn't registered)
    val googleSignInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        runCatching {
            val account = task.result
            val email = account?.email.orEmpty()
            val name = account?.displayName.orEmpty()
            if (email.isNotBlank()) {
                onGoogleAccountSelected(email, name)
            } else {
                val pickIntent = AccountPicker.newChooseAccountIntent(
                    AccountPicker.AccountChooserOptions.Builder()
                        .setAllowableAccountsTypes(listOf("com.google"))
                        .build()
                )
                accountPickerLauncher.launch(pickIntent)
            }
        }.onFailure {
            val pickIntent = AccountPicker.newChooseAccountIntent(
                AccountPicker.AccountChooserOptions.Builder()
                    .setAllowableAccountsTypes(listOf("com.google"))
                    .build()
            )
            accountPickerLauncher.launch(pickIntent)
        }
    }

    val companionPresets = listOf(
        "nvidia/nemotron-3.5-lightning-30b-a3b" to "NIM Lightning 30B (Fastest NIM)",
        "nvidia/nemotron-3.5-super-vl-120b-a12b" to "NIM Super VL 120B",
        "nvidia/nemotron-3-ultra-550b-a55b" to "NIM Ultra 550B"
    )

    fun applySave() {
        onSave {
            it.copy(
                userName = userName.ifBlank { "Friend" },
                geminiApiKeysRaw = geminiApiKeysRaw.trim(),
                nimApiKeysRaw = nimApiKeysRaw.trim(),
                roundRobinEnabled = roundRobinEnabled,
                nimBaseUrl = nimBaseUrl.trim().ifBlank { UserProfileSettings.DEFAULT_NIM_BASE_URL },
                visionModel = visionModel.trim(),
                companionModel = companionModel.trim(),
                proactiveCheckInsEnabled = proactiveEnabled,
                fractureSite = fractureSite.ifBlank { "Operated Fracture Limb" },
                driveVaultPassphrase = vaultPassphrase
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Solstice · Google, Fast AI & Vault") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // REAL Google Sign-In Section
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AccountCircle, null, tint = ext.healthMint, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (settings.isGoogleSignedIn) settings.googleAccountEmail else "Google Account & Drive Vault",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (settings.isGoogleSignedIn) "Signed in · Ready for Encrypted Drive sync" else "Sign in with Google to link your Drive & profile",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (settings.isGoogleSignedIn) {
                                    onGoogleAccountSelected("", "")
                                } else {
                                    val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                                        .requestEmail()
                                        .build()
                                    val client = GoogleSignIn.getClient(context, gso)
                                    googleSignInLauncher.launch(client.signInIntent)
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (settings.isGoogleSignedIn) "Switch / Sign Out Google" else "Sign in with Google")
                        }
                    }
                }

                OutlinedTextField(
                    value = userName,
                    onValueChange = { userName = it },
                    label = { Text("Your Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Ultra-Fast Google Gemini Flash API Key (recommended for instant ~350ms WhatsApp chat!)
                OutlinedTextField(
                    value = geminiApiKeysRaw,
                    onValueChange = { geminiApiKeysRaw = it },
                    label = { Text("Google Gemini API Key(s) — Fastest (~350ms Chat & Vision)") },
                    minLines = 1,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = nimApiKeysRaw,
                    onValueChange = { nimApiKeysRaw = it },
                    label = { Text("NVIDIA NIM API Key(s) (1 per line for Round-Robin)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Round-Robin Multi-Key Rotation", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = roundRobinEnabled, onCheckedChange = { roundRobinEnabled = it })
                }

                OutlinedTextField(
                    value = nimBaseUrl,
                    onValueChange = { nimBaseUrl = it },
                    label = { Text("NIM Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("NIM Fallback Model:", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    companionPresets.forEach { (modelId, label) ->
                        FilterChip(
                            selected = companionModel == modelId,
                            onClick = { companionModel = modelId },
                            label = { Text(label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("24/7 Proactive Aria Check-Ins", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = proactiveEnabled, onCheckedChange = { proactiveEnabled = it })
                }

                OutlinedTextField(
                    value = fractureSite,
                    onValueChange = { fractureSite = it },
                    label = { Text("Fracture / Rehab Site") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = vaultPassphrase,
                    onValueChange = { vaultPassphrase = it },
                    label = { Text("AES-256-GCM Drive Vault Passphrase (min 6 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = {
                        applySave()
                        onTestNimConnection()
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save & Test AI Keys")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    applySave()
                    onDismiss()
                }
            ) {
                Text("Done")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

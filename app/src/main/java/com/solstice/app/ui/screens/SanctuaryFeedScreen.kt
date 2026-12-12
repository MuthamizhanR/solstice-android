package com.solstice.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.solstice.app.data.db.FeedPostEntity
import com.solstice.app.ui.theme.LocalSolsticeColors
import com.solstice.app.viewmodel.SolsticeUiState
import java.io.File

@Composable
fun SanctuaryFeedScreen(
    state: SolsticeUiState,
    onImportPhotoMemory: (Uri) -> Unit,
    onLogSanctuarySearch: (String, Boolean) -> Unit,
    onToggleLike: (FeedPostEntity) -> Unit,
    onExportEncryptedVault: (Uri) -> Unit,
    onRestoreEncryptedVault: (Uri) -> Unit,
    onSyncMoodiaryMcp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalSolsticeColors.current
    var searchOrThought by remember { mutableStateOf("") }

    // Native Android Photo Picker (browses Google Photos cloud library directly!)
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onImportPhotoMemory(uri) }

    // Native SAF Google Drive encrypted vault export & restore
    val vaultCreateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri -> if (uri != null) onExportEncryptedVault(uri) }

    val vaultOpenLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onRestoreEncryptedVault(uri) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live BitChord Music Awareness Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, ext.sleepViolet.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MusicNote, null, tint = ext.sleepViolet, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("BitChord Live Music Mind", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "Works across any Google account signed into BitChord",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.sleepViolet
                            )
                        }
                    }

                    val latest = state.musicTracks.firstOrNull()
                    if (latest != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(
                                    text = "${latest.title} — ${latest.artist}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Captured from ${latest.sourcePackage} · Vibe: ${latest.inferredVibe} · ${state.musicTracks.size} tracks remembered",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.looksGold
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Grant Notification Access once so Aria automatically hears every song you play on BitChord and remembers your soundtrack.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Enable BitChord Live Listener Permission")
                    }
                }
            }
        }

        // 2. Digital Mind Vault + Moodiary MCP + Encrypted Google Drive Mount
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, ext.healthMint.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, null, tint = ext.healthMint, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Digital Mind & Encrypted Drive Vault", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "${state.memories.size} long-term memories · AES-256-GCM Zero-Knowledge",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.healthMint
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { vaultCreateLauncher.launch("solstice_mind_${System.currentTimeMillis()}.solsticevault") },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        ) {
                            Icon(Icons.Rounded.CloudUpload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save to Drive")
                        }
                        OutlinedButton(
                            onClick = { vaultOpenLauncher.launch(arrayOf("*/*")) },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Restore Vault")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onSyncMoodiaryMcp,
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Moodiary MCP")
                        }
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Google Photos")
                        }
                    }
                }
            }
        }

        // 3. Built-in Private Sanctuary Search & Mindful Reflection Bar
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Private Sanctuary Search & Feed", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Android's OS sandbox blocks apps from reading Chrome Incognito—so use Solstice's Private Sanctuary anytime you want Aria to lovingly understand your late-night thoughts or searches.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = searchOrThought,
                        onValueChange = { searchOrThought = it },
                        label = { Text("Share a private thought, curiosity, or search...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp)
                    )
                    Button(
                        onClick = {
                            if (searchOrThought.isNotBlank()) {
                                onLogSanctuarySearch(searchOrThought, true)
                                searchOrThought = ""
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Post to Mindful Feed & Remember")
                    }
                }
            }
        }

        // 4. Mindful Visual Feed Stream (observed by Aria)
        items(state.feedPosts, key = { it.id }) { post ->
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(post.author, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(post.moodTag, style = MaterialTheme.typography.labelMedium, color = ext.looksGold)
                        }
                        IconButton(onClick = { onToggleLike(post) }) {
                            Icon(
                                imageVector = if (post.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (post.liked) ext.companionRose else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (post.imageUri.isNotBlank()) {
                        AsyncImage(
                            model = File(post.imageUri),
                            contentDescription = "Memory photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }

                    Text(post.caption, style = MaterialTheme.typography.bodyLarge)

                    if (post.ariaReflection.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "Aria: ${post.ariaReflection}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.companionRose,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(64.dp)) }
    }
}

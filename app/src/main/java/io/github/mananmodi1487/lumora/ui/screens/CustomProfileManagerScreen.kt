package io.github.mananmodi1487.lumora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.mananmodi1487.lumora.R
import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.ui.components.GlassChipButton
import io.github.mananmodi1487.lumora.ui.components.GlassIconButton
import io.github.mananmodi1487.lumora.ui.components.GlassPanel
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmber
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmberBright
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.OpticalCyan
import io.github.mananmodi1487.lumora.ui.theme.OpticalMuted
import io.github.mananmodi1487.lumora.ui.theme.OpticalSilver
import io.github.mananmodi1487.lumora.ui.theme.RecordCrimson
import kotlin.math.roundToInt

@Composable
fun CustomProfileManagerScreen(
    activeProfile: ColorGradeParams,
    customProfiles: List<ColorGradeParams>,
    onBack: () -> Unit,
    onActivateBuiltIn: (ColorProfileType) -> Unit,
    onActivateCustom: (ColorGradeParams) -> Unit,
    onSaveProfile: (ColorGradeParams) -> Unit,
    onDeleteProfile: (String) -> Unit
) {
    var renamingTarget by remember { mutableStateOf<ColorGradeParams?>(null) }
    var renameText by remember { mutableStateOf("") }
    var creatingNew by remember { mutableStateOf(false) }
    var newProfileName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    onClick = onBack
                )
                Column {
                    Text(
                        text = "Color Profile Manager",
                        style = MaterialTheme.typography.titleLarge,
                        color = OpticalSilver
                    )
                    Text(
                        text = "Stored locally on device",
                        style = MaterialTheme.typography.labelSmall,
                        color = OpticalMuted
                    )
                }
            }

            GlassIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Create custom profile",
                active = true,
                onClick = { creatingNew = true },
                modifier = Modifier.testTag("create_profile_btn")
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Text(
                    text = "BUILT-IN ENGINE PROFILES",
                    style = MaterialTheme.typography.labelSmall,
                    color = OpticalMuted
                )
            }

            val builtIns = listOf(
                ColorProfileType.ADAPTIVE_NATURAL,
                ColorProfileType.CINEMATIC_PREMIUM,
                ColorProfileType.ULTRA_VIBRANT
            )
            items(builtIns) { type ->
                val preset = ColorGradeParams.presetFor(type)
                val isSelected = activeProfile.isBuiltIn && activeProfile.profileType == type
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isSelected) LumoraAmberBright else OpticalSilver
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = type.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = OpticalMuted
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val copy = preset.copy(
                                        profileId = "custom_${System.currentTimeMillis()}",
                                        name = "${preset.name} Copy",
                                        profileType = ColorProfileType.CUSTOM,
                                        isBuiltIn = false
                                    )
                                    onSaveProfile(copy)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Duplicate to custom",
                                    tint = OpticalCyan
                                )
                            }
                            GlassChipButton(
                                label = if (isSelected) "Active" else "Use",
                                selected = isSelected,
                                onClick = { onActivateBuiltIn(type) }
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "CUSTOM PROFILES (${customProfiles.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = OpticalMuted
                )
            }

            if (customProfiles.isEmpty()) {
                item {
                    GlassPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "No custom profiles yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = OpticalSilver
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap + above, duplicate a built-in look, or save an adjustment from the Photo Editor.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OpticalMuted
                            )
                        }
                    }
                }
            } else {
                items(customProfiles, key = { it.profileId }) { profile ->
                    val isSelected = !activeProfile.isBuiltIn && activeProfile.profileId == profile.profileId
                    GlassPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isSelected) LumoraAmberBright else OpticalSilver
                                    )
                                    Text(
                                        text = "EV ${String.format("%+.1f", profile.exposureEv)} · C ${(profile.contrast * 100).roundToInt()} · V ${(profile.vibrance * 100).roundToInt()} · G ${(profile.grain * 100).roundToInt()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OpticalMuted
                                    )
                                }
                                GlassChipButton(
                                    label = if (isSelected) "Active" else "Use",
                                    selected = isSelected,
                                    onClick = { onActivateCustom(profile) }
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(
                                    onClick = {
                                        renamingTarget = profile
                                        renameText = profile.name
                                    }
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = OpticalSilver)
                                }
                                IconButton(
                                    onClick = {
                                        val dup = profile.copy(
                                            profileId = "custom_${System.currentTimeMillis()}",
                                            name = "${profile.name} Copy"
                                        )
                                        onSaveProfile(dup)
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", tint = OpticalCyan)
                                }
                                IconButton(onClick = { onDeleteProfile(profile.profileId) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = RecordCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (renamingTarget != null) {
        AlertDialog(
            onDismissRequest = { renamingTarget = null },
            title = { Text("Rename Profile") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val t = renamingTarget!!
                        onSaveProfile(t.copy(name = renameText.trim().ifEmpty { t.name }))
                        renamingTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LumoraAmber, contentColor = ObsidianBlack)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (creatingNew) {
        AlertDialog(
            onDismissRequest = { creatingNew = false },
            title = { Text("New Custom Profile") },
            text = {
                OutlinedTextField(
                    value = newProfileName,
                    onValueChange = { newProfileName = it },
                    label = { Text("Profile Name") },
                    placeholder = { Text("e.g. Tokyo Dusk") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = newProfileName.trim().ifEmpty { "Custom Look" }
                        val created = activeProfile.copy(
                            profileId = "custom_${System.currentTimeMillis()}",
                            name = name,
                            profileType = ColorProfileType.CUSTOM,
                            isBuiltIn = false
                        )
                        onSaveProfile(created)
                        onActivateCustom(created)
                        newProfileName = ""
                        creatingNew = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LumoraAmber, contentColor = ObsidianBlack)
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { creatingNew = false }) { Text("Cancel") }
            }
        )
    }
}

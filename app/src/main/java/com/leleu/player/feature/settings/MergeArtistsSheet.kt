package com.leleu.player.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.leleu.player.R
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.data.LibraryCacheStore
import com.leleu.player.data.artist.ArtistAliasStore
import com.leleu.player.domain.artist.AliasValidationError
import com.leleu.player.domain.artist.ArtistAlias
import com.leleu.player.domain.artist.ArtistAliasResolver
import com.leleu.player.feature.library.LibraryDerivation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MergeArtistsSheet(
    onDismiss: () -> Unit
) {
    val colors = LeleuTheme.colors
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val aliasStore = remember(context) { ArtistAliasStore.get(context) }
    val aliases by aliasStore.aliases.collectAsStateWithLifecycle(initialValue = emptyList())

    var availableRawArtists by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(context) {
        availableRawArtists = withContext(Dispatchers.IO) {
            val cached = LibraryCacheStore(context.applicationContext).read()
            val unique = LinkedHashMap<String, String>()
            for (song in cached) {
                for (name in LibraryDerivation.splitArtists(song.artist)) {
                    val cleaned = ArtistAliasResolver.cleanName(name)
                    if (cleaned.isNotEmpty()) {
                        unique.putIfAbsent(cleaned.lowercase(), cleaned)
                    }
                }
            }
            unique.values.sortedWith(String.CASE_INSENSITIVE_ORDER)
        }
    }

    var isEditing by remember { mutableStateOf(false) }
    var editingPreviousAlias by remember { mutableStateOf<String?>(null) }
    var aliasInput by remember { mutableStateOf("") }
    var officialInput by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<AliasValidationError?>(null) }
    var pendingDelete by remember { mutableStateOf<ArtistAlias?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_merge_artists_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.settings_merge_artists_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
                if (!isEditing) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.accent.copy(alpha = 0.16f))
                            .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .clickable {
                                editingPreviousAlias = null
                                aliasInput = ""
                                officialInput = ""
                                validationError = null
                                isEditing = true
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_add),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accent
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            if (isEditing) {
                AliasEditorSection(
                    isEditMode = editingPreviousAlias != null,
                    aliasInput = aliasInput,
                    officialInput = officialInput,
                    availableArtists = availableRawArtists,
                    validationError = validationError,
                    onAliasChange = {
                        aliasInput = it
                        validationError = null
                    },
                    onOfficialChange = {
                        officialInput = it
                        validationError = null
                    },
                    onCancel = {
                        isEditing = false
                        editingPreviousAlias = null
                        validationError = null
                    },
                    onSave = {
                        val error = ArtistAliasResolver.validate(
                            alias = aliasInput,
                            officialName = officialInput,
                            existingAliases = aliases,
                            previousAlias = editingPreviousAlias
                        )
                        if (error != null) {
                            validationError = error
                        } else {
                            val prev = editingPreviousAlias
                            val a = aliasInput
                            val o = officialInput
                            scope.launch {
                                aliasStore.addOrUpdateAlias(
                                    alias = a,
                                    officialName = o,
                                    previousAlias = prev
                                )
                            }
                            isEditing = false
                            editingPreviousAlias = null
                            validationError = null
                        }
                    }
                )
            } else if (aliases.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.background.copy(alpha = 0.6f))
                        .border(1.dp, colors.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.merge_artists_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.background.copy(alpha = 0.55f))
                        .border(1.dp, colors.outline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                ) {
                    items(
                        items = aliases,
                        key = { it.alias.lowercase() }
                    ) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.alias}  →  ${item.officialName}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    editingPreviousAlias = item.alias
                                    aliasInput = item.alias
                                    officialInput = item.officialName
                                    validationError = null
                                    isEditing = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = stringResource(R.string.action_edit),
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { pendingDelete = item }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_remove),
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            color = colors.outline.copy(alpha = 0.4f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = {
                Text(
                    text = stringResource(R.string.merge_artists_remove_title),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = stringResource(
                        R.string.merge_artists_remove_desc,
                        target.alias,
                        target.officialName
                    ),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch { aliasStore.removeAlias(target.alias) }
                        pendingDelete = null
                    }
                ) {
                    Text(stringResource(R.string.action_remove), color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel), color = colors.textMuted)
                }
            },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp)
        )
    }
}

@Composable
private fun AliasEditorSection(
    isEditMode: Boolean,
    aliasInput: String,
    officialInput: String,
    availableArtists: List<String>,
    validationError: AliasValidationError?,
    onAliasChange: (String) -> Unit,
    onOfficialChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    val colors = LeleuTheme.colors
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.outline,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        cursorColor = colors.accent,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textMuted
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.background.copy(alpha = 0.55f))
            .border(1.dp, colors.outline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Text(
            text = stringResource(
                if (isEditMode) R.string.merge_artists_edit_title else R.string.merge_artists_add_title
            ),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary
        )

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = aliasInput,
            onValueChange = onAliasChange,
            label = { Text(stringResource(R.string.merge_artists_alias_label)) },
            placeholder = { Text(stringResource(R.string.merge_artists_alias_hint)) },
            singleLine = true,
            colors = textFieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        if (availableArtists.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.merge_artists_pick_existing),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableArtists.forEach { artist ->
                    val selected = aliasInput.equals(artist, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) colors.accent.copy(alpha = 0.2f)
                                else colors.surface
                            )
                            .border(
                                1.dp,
                                if (selected) colors.accent else colors.outline.copy(alpha = 0.7f),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onAliasChange(artist) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = artist,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) colors.accent else colors.textSecondary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = officialInput,
            onValueChange = onOfficialChange,
            label = { Text(stringResource(R.string.merge_artists_official_label)) },
            placeholder = { Text(stringResource(R.string.merge_artists_official_hint)) },
            singleLine = true,
            colors = textFieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        if (availableArtists.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableArtists.forEach { artist ->
                    val selected = officialInput.equals(artist, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) colors.accent.copy(alpha = 0.2f)
                                else colors.surface
                            )
                            .border(
                                1.dp,
                                if (selected) colors.accent else colors.outline.copy(alpha = 0.7f),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onOfficialChange(artist) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = artist,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) colors.accent else colors.textSecondary
                        )
                    }
                }
            }
        }

        validationError?.let { error ->
            Spacer(Modifier.height(8.dp))
            val errorRes = when (error) {
                AliasValidationError.EMPTY_ALIAS -> R.string.merge_artists_error_empty_alias
                AliasValidationError.EMPTY_OFFICIAL -> R.string.merge_artists_error_empty_official
                AliasValidationError.SAME_NAME -> R.string.merge_artists_error_same_name
                AliasValidationError.ALIAS_OF_ALIAS -> R.string.merge_artists_error_alias_of_alias
            }
            Text(
                text = stringResource(errorRes),
                style = MaterialTheme.typography.bodySmall,
                color = colors.accent
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.action_cancel), color = colors.textMuted)
            }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onSave) {
                Text(
                    text = stringResource(R.string.action_save),
                    color = colors.accent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

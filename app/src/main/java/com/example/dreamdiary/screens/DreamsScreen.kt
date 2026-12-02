package com.example.dreamdiary.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.dreamdiary.R
import com.example.dreamdiary.components.AddDreamDialog
import com.example.dreamdiary.data.DateUtils
import com.example.dreamdiary.data.Dream
import com.example.dreamdiary.data.DreamRepository
import com.example.dreamdiary.data.Mood
import com.example.dreamdiary.ui.theme.DreamBackground
import com.example.dreamdiary.ui.theme.HomeButtonDark
import com.example.dreamdiary.ui.theme.Lavender

// Выбранные настроения переживают поворот экрана: сохраняются их коды
private val MoodSetSaver = listSaver<Set<Mood>, String>(
    save = { moods -> moods.map { it.code } },
    restore = { codes -> codes.mapNotNull { Mood.fromCode(it) }.toSet() }
)

@Composable
fun DreamsScreen(
    onAddDreamClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val repository = remember(context) { DreamRepository.get(context) }

    var query by rememberSaveable { mutableStateOf("") }
    var selectedMoods by rememberSaveable(stateSaver = MoodSetSaver) {
        mutableStateOf(emptySet<Mood>())
    }
    var showFilterDialog by remember { mutableStateOf(false) }

    // Какой сон сейчас открыт на просмотр, правку или удаление
    var viewedDream by remember { mutableStateOf<Dream?>(null) }
    var editedDream by remember { mutableStateOf<Dream?>(null) }
    var deletedDream by remember { mutableStateOf<Dream?>(null) }

    // Список читается из БД; version меняется после каждой записи, поэтому он обновляется сам
    val dreams = remember(repository.version, query, selectedMoods) {
        repository.getDreams(query, selectedMoods)
    }
    val isFiltering = query.isNotBlank() || selectedMoods.isNotEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            DreamsHeader(
                query = query,
                onQueryChange = { query = it },
                selectedMoods = selectedMoods,
                onAddDreamClick = onAddDreamClick,
                onResetMoods = { selectedMoods = emptySet() },
                onRemoveMood = { selectedMoods = selectedMoods - it },
                onOpenFilter = { showFilterDialog = true }
            )
        }

        if (dreams.isEmpty()) {
            item {
                Text(
                    text = stringResource(
                        if (isFiltering) R.string.dreams_not_found else R.string.dreams_empty
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                )
            }
        }

        items(dreams, key = { it.id }) { dream ->
            DreamCard(
                dream = dream,
                onView = { viewedDream = dream },
                onEdit = { editedDream = dream },
                onDelete = { deletedDream = dream }
            )
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showFilterDialog) {
        MoodFilterDialog(
            selected = selectedMoods,
            onApply = {
                selectedMoods = it
                showFilterDialog = false
            },
            onDismiss = { showFilterDialog = false }
        )
    }

    viewedDream?.let { dream ->
        DreamDetailDialog(
            dream = dream,
            onDismiss = { viewedDream = null },
            onEdit = {
                viewedDream = null
                editedDream = dream
            },
            onDelete = {
                viewedDream = null
                deletedDream = dream
            }
        )
    }

    editedDream?.let { dream ->
        AddDreamDialog(
            dream = dream,
            onDismiss = { editedDream = null }
        )
    }

    deletedDream?.let { dream ->
        DeleteDreamDialog(
            dream = dream,
            onConfirm = {
                repository.deleteDream(dream.id)
                deletedDream = null
            },
            onDismiss = { deletedDream = null }
        )
    }
}

@Composable
private fun DreamsHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedMoods: Set<Mood>,
    onAddDreamClick: () -> Unit,
    onResetMoods: () -> Unit,
    onRemoveMood: (Mood) -> Unit,
    onOpenFilter: () -> Unit
) {
    val isDarkTheme = MaterialTheme.colorScheme.background == DreamBackground

    Column {
        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = stringResource(R.string.dreams_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = stringResource(R.string.dreams_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onAddDreamClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isDarkTheme) HomeButtonDark else Lavender,
                contentColor = Color.White
            )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null
                )
                Text(
                    text = stringResource(R.string.button_add_dream),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Поиск по названию, описанию и тегам
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.search_placeholder)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.search_clear_desc),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.4f),
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
            )
        )

        Spacer(modifier = Modifier.height(12.dp))

        MoodFilterRow(
            selectedMoods = selectedMoods,
            onResetMoods = onResetMoods,
            onRemoveMood = onRemoveMood,
            onOpenFilter = onOpenFilter
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.recent_entries),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

// «Все» + выбранные настроения + кнопка фильтра
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoodFilterRow(
    selectedMoods: Set<Mood>,
    onResetMoods: () -> Unit,
    onRemoveMood: (Mood) -> Unit,
    onOpenFilter: () -> Unit
) {
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FilterChip(
            selected = selectedMoods.isEmpty(),
            onClick = onResetMoods,
            label = { Text(stringResource(R.string.mood_all)) },
            shape = RoundedCornerShape(12.dp),
            colors = chipColors
        )

        // Выбранное настроение убирается из фильтра нажатием на него
        Mood.entries.filter { it in selectedMoods }.forEach { mood ->
            FilterChip(
                selected = true,
                onClick = { onRemoveMood(mood) },
                label = { Text(stringResource(mood.labelRes)) },
                shape = RoundedCornerShape(12.dp),
                colors = chipColors
            )
        }

        IconButton(
            onClick = onOpenFilter,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Default.FilterList,
                contentDescription = stringResource(R.string.filter_moods_title),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

// Окно выбора нескольких настроений одновременно
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoodFilterDialog(
    selected: Set<Mood>,
    onApply: (Set<Mood>) -> Unit,
    onDismiss: () -> Unit
) {
    // Черновик выбора: в фильтр попадает только после «Применить»
    val draft = remember { mutableStateListOf<Mood>().apply { addAll(selected) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.filter_moods_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.filter_moods_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Mood.entries.forEach { mood ->
                        val isSelected = mood in draft
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) draft.remove(mood) else draft.add(mood)
                            },
                            label = { Text(stringResource(mood.labelRes)) },
                            leadingIcon = if (isSelected) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            } else null,
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onApply(draft.toSet()) }) {
                Text(stringResource(R.string.button_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = { onApply(emptySet()) }) {
                Text(stringResource(R.string.button_reset))
            }
        }
    )
}

@Composable
private fun DeleteDreamDialog(
    dream: Dream,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.dream_delete_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = { Text(stringResource(R.string.dream_delete_text, dream.title)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text(stringResource(R.string.button_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.button_cancel))
            }
        }
    )
}

@Composable
private fun DreamCard(
    dream: Dream,
    onView: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        onClick = onView,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                shape = RoundedCornerShape(20.dp)
            ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 1f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = DateUtils.formatDateTime(dream.createdAt),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )

                Row {
                    CardActionButton(
                        icon = Icons.Default.Visibility,
                        description = stringResource(R.string.dream_view_desc),
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onView
                    )
                    CardActionButton(
                        icon = Icons.Default.Edit,
                        description = stringResource(R.string.dream_edit_desc),
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onEdit
                    )
                    CardActionButton(
                        icon = Icons.Default.Delete,
                        description = stringResource(R.string.dream_delete_desc),
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                        onClick = onDelete
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = dream.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (dream.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = dream.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val mood = dream.mood
            if (mood != null || dream.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (mood != null) DreamMoodBadge(mood)
                    if (dream.tags.isNotEmpty()) DreamTags(dream.tags)
                }
            }
        }
    }
}

@Composable
private fun CardActionButton(
    icon: ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(32.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

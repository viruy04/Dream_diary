package com.example.dreamdiary.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.dreamdiary.R
import com.example.dreamdiary.components.ScreenHeader
import com.example.dreamdiary.data.DateUtils
import com.example.dreamdiary.data.Dream
import com.example.dreamdiary.data.DreamRepository
import java.util.Calendar

private val monthNames = listOf(
    "Январь", "Февраль", "Март", "Апрель",
    "Май", "Июнь", "Июль", "Август",
    "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
)

// Для подписи даты: «1 ноября», а не «1 ноябрь»
private val monthNamesGenitive = listOf(
    "января", "февраля", "марта", "апреля",
    "мая", "июня", "июля", "августа",
    "сентября", "октября", "ноября", "декабря"
)

private val weekDays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

@Composable
fun CalendarScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val repository = remember(context) { DreamRepository.get(context) }

    val today = remember { Calendar.getInstance() }
    val todayYear = today.get(Calendar.YEAR)
    val todayMonth = today.get(Calendar.MONTH) // 0..11
    val todayDay = today.get(Calendar.DAY_OF_MONTH)

    var year by rememberSaveable { mutableStateOf(todayYear) }
    var month by rememberSaveable { mutableStateOf(todayMonth) }
    var selectedDay by rememberSaveable { mutableStateOf(todayDay) }
    var viewedDream by remember { mutableStateOf<Dream?>(null) }

    // Сны выбранного месяца берутся из БД; version меняется после каждой записи
    val monthDreams = remember(repository.version, year, month) {
        val (start, end) = DateUtils.monthRange(year, month)
        repository.getDreamsInRange(start, end)
    }
    // Дни месяца, в которые есть записи (dreamDate = yyyy-MM-dd)
    val daysWithDreams = remember(monthDreams) {
        monthDreams.map { it.dreamDate.substring(8, 10).toInt() }.toSet()
    }
    val selectedIso = DateUtils.isoOf(year, month + 1, selectedDay)
    val selectedDreams = monthDreams.filter { it.dreamDate == selectedIso }

    val changeMonth = { delta: Int ->
        val shifted = Calendar.getInstance().apply {
            clear()
            set(year, month, 1)
            add(Calendar.MONTH, delta)
        }
        year = shifted.get(Calendar.YEAR)
        month = shifted.get(Calendar.MONTH)
        // В текущем месяце выбираем сегодняшний день, в остальных - первое число
        selectedDay = if (year == todayYear && month == todayMonth) todayDay else 1
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        ScreenHeader(
            title = stringResource(R.string.calendar_title),
            onBack = onBack
        )

        Spacer(modifier = Modifier.height(20.dp))

        CalendarCard(
            year = year,
            month = month,
            selectedDay = selectedDay,
            isToday = { day -> year == todayYear && month == todayMonth && day == todayDay },
            daysWithDreams = daysWithDreams,
            onPrevMonth = { changeMonth(-1) },
            onNextMonth = { changeMonth(1) },
            onSelectDay = { selectedDay = it }
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "$selectedDay ${monthNamesGenitive[month]} $year",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (selectedDreams.isEmpty()) {
            Text(
                text = stringResource(R.string.no_entries_for_date),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
        } else {
            selectedDreams.forEach { dream ->
                CalendarDreamCard(dream = dream, onClick = { viewedDream = dream })
            }
        }
    }

    viewedDream?.let { dream ->
        DreamDetailDialog(dream = dream, onDismiss = { viewedDream = null })
    }
}

@Composable
private fun CalendarCard(
    year: Int,
    month: Int,
    selectedDay: Int,
    isToday: (Int) -> Boolean,
    daysWithDreams: Set<Int>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (Int) -> Unit
) {
    val first = Calendar.getInstance().apply {
        clear()
        set(year, month, 1)
    }
    val emptyDays = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7 // неделя начинается с понедельника
    val daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH)
    val days: List<Int?> = List(emptyDays) { null } + (1..daysInMonth).toList()
    val weeks = (days + List((7 - days.size % 7) % 7) { null }).chunked(7)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                shape = RoundedCornerShape(20.dp)
            ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Переключение месяцев
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onPrevMonth) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = stringResource(R.string.prev_month_desc),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    text = "${monthNames[month]} $year",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                IconButton(onClick = onNextMonth) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = stringResource(R.string.next_month_desc),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Дни недели
            Row(modifier = Modifier.fillMaxWidth()) {
                weekDays.forEach { name ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Дни месяца
            weeks.forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (day != null) {
                                DayCell(
                                    day = day,
                                    isSelected = day == selectedDay,
                                    isToday = isToday(day),
                                    hasDream = day in daysWithDreams,
                                    onClick = { onSelectDay(day) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: Int,
    isSelected: Boolean,
    isToday: Boolean,
    hasDream: Boolean,
    onClick: () -> Unit
) {
    // Сегодняшний день обводится кольцом, пока он не выбран
    val todayRing = if (isToday && !isSelected) {
        Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape)
    } else {
        Modifier
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(
                    color = if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surface.copy(alpha = 0.2f),
                    shape = CircleShape
                )
                .then(todayRing),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = day.toString(),
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        // Точка под числом - в этот день есть записи
        if (hasDream) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(4.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
        }
    }
}

@Composable
private fun CalendarDreamCard(
    dream: Dream,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                shape = RoundedCornerShape(16.dp)
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = dream.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = DateUtils.formatTime(dream.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )

            val mood = dream.mood
            if (mood != null || dream.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (mood != null) DreamMoodBadge(mood)
                    if (dream.tags.isNotEmpty()) DreamTags(dream.tags)
                }
            }
        }
    }
}

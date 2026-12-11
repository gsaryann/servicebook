package com.servicebook.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicebook.data.ServiceBookRepository
import com.servicebook.ui.components.CustomInputField
import com.servicebook.ui.components.PrimaryButton
import com.servicebook.ui.components.SecondaryButton
import com.servicebook.ui.components.TopBarHeader
import com.servicebook.ui.theme.BackgroundLight
import com.servicebook.ui.theme.GreenLight
import com.servicebook.ui.theme.GreenSuccess
import com.servicebook.ui.theme.NavyPrimary
import com.servicebook.ui.theme.OrangeAccent
import com.servicebook.ui.theme.OrangeLight
import com.servicebook.ui.theme.RedDanger
import com.servicebook.ui.theme.RedLight
import com.servicebook.ui.theme.SurfaceWhite
import com.servicebook.ui.theme.TextPrimary
import com.servicebook.ui.theme.TextSecondary
import com.servicebook.util.ValidationUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun RemindersScreen(
    onConfigureReminder: (String) -> Unit,
    onBack: () -> Unit
) {
    val car by ServiceBookRepository.car.collectAsState()
    val reminders by ServiceBookRepository.reminders.collectAsState()
    val notificationsEnabled by ServiceBookRepository.notificationsEnabled.collectAsState()
    var showAddReminderDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newIntervalKm by remember { mutableStateOf("10000") }
    var newIntervalMonths by remember { mutableStateOf("12") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .navigationBarsPadding()
            .padding(bottom = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        TopBarHeader(
            title = "Напоминания",
            showBack = true,
            onBackClick = onBack
        )

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(
                text = if (car.brand.isNotBlank()) "${car.brand} ${car.model} · ${car.year}" else "Регламент ТО",
                fontSize = 14.sp,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Banner
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE9F0F8))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Регламент под ваш автомобиль",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Интервалы можно изменить под условия езды.",
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Reminders cards
            reminders.forEach { reminder ->
                val (bgColor, accentColor, statusText) = when {
                    reminder.isOverdue -> Triple(RedLight, RedDanger, "Просрочено на ${reminder.overdueDays} дней")
                    reminder.remainingKm < 1000 -> Triple(OrangeLight, OrangeAccent, "Через ${reminder.remainingKm} км · до ${reminder.targetDate}")
                    else -> Triple(GreenLight, GreenSuccess, "Через ${formatMileage(reminder.remainingKm)} км · ${reminder.targetDate}")
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable { onConfigureReminder(reminder.id) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = bgColor)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = reminder.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = statusText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Настроить",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAddReminderDialog = true },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+ Добавить своё напоминание",
                        fontSize = 14.sp,
                        color = OrangeAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Push notifications toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Уведомления включены",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Switch(
                    checked = notificationsEnabled,
                    onCheckedChange = { ServiceBookRepository.setNotificationsEnabled(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SurfaceWhite,
                        checkedTrackColor = GreenSuccess
                    )
                )
            }
        }
    }

    if (showAddReminderDialog) {
        val parsedKm = newIntervalKm.filter { it.isDigit() }.toIntOrNull() ?: 0
        val parsedMonths = newIntervalMonths.filter { it.isDigit() }.toIntOrNull() ?: 0
        val resetAndClose = {
            newTitle = ""
            newIntervalKm = "10000"
            newIntervalMonths = "12"
            showAddReminderDialog = false
        }
        AlertDialog(
            onDismissRequest = resetAndClose,
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Новое напоминание",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Column {
                    CustomInputField(
                        label = "Название *",
                        value = newTitle,
                        maxLength = 60,
                        placeholder = "Например: Замена масла АКПП",
                        onValueChange = { newTitle = it }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CustomInputField(
                        label = "Интервал (км) *",
                        value = newIntervalKm,
                        onlyDigits = true,
                        maxLength = 6,
                        suffixText = "км",
                        isError = newIntervalKm.isNotEmpty() && parsedKm <= 0,
                        errorMessage = "Укажите интервал больше 0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        onValueChange = { newIntervalKm = it }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CustomInputField(
                        label = "Интервал (мес.) *",
                        value = newIntervalMonths,
                        onlyDigits = true,
                        maxLength = 3,
                        suffixText = "мес.",
                        isError = newIntervalMonths.isNotEmpty() && parsedMonths <= 0,
                        errorMessage = "Укажите количество месяцев больше 0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        onValueChange = { newIntervalMonths = it }
                    )
                }
            },
            confirmButton = {
                PrimaryButton(
                    text = "Добавить",
                    enabled = newTitle.trim().isNotEmpty() && parsedKm > 0 && parsedMonths > 0,
                    onClick = {
                        ServiceBookRepository.addReminder(
                            title = newTitle.trim(),
                            intervalKm = parsedKm,
                            intervalMonths = parsedMonths
                        )
                        resetAndClose()
                    }
                )
            },
            dismissButton = {
                SecondaryButton(
                    text = "Отмена",
                    onClick = resetAndClose
                )
            }
        )
    }
}

@Composable
fun EditReminderScreen(
    reminderId: String,
    onSaved: () -> Unit,
    onBack: () -> Unit
) {
    val car by ServiceBookRepository.car.collectAsState()
    val reminders by ServiceBookRepository.reminders.collectAsState()
    val reminder = reminders.firstOrNull { it.id == reminderId }

    if (reminder == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onBack() }
        return
    }

    var targetKm by remember { mutableStateOf(reminder.targetMileage.toString()) }
    var targetDate by remember {
        mutableStateOf(
            reminder.targetDate.takeIf { ValidationUtils.isValidDate(it) }
                ?: relativeReminderDateToCalendar(reminder.targetDate, reminder.intervalMonths)
        )
    }
    var intervalKm by remember { mutableStateOf(reminder.intervalKm.toString()) }
    var pushEnabled by remember { mutableStateOf(reminder.pushEnabled) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .navigationBarsPadding()
            .padding(bottom = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        TopBarHeader(
            title = "Настроить ТО",
            showBack = true,
            onBackClick = onBack
        )

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(
                text = reminder.title,
                fontSize = 15.sp,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(24.dp))

            val parsedTargetKm = targetKm.filter { it.isDigit() }.toIntOrNull() ?: 0
            val isTargetKmValid = parsedTargetKm > 0
            val isTargetDateValid = targetDate.isBlank() || ValidationUtils.isValidDate(targetDate)

            CustomInputField(
                label = "Напомнить на пробеге *",
                value = targetKm,
                onlyDigits = true,
                maxLength = 7,
                suffixText = "км",
                isError = !isTargetKmValid,
                errorMessage = "Укажите пробег больше 0",
                onValueChange = { targetKm = it }
            )
            Spacer(modifier = Modifier.height(14.dp))

            CustomInputField(
                label = "Или не позднее даты",
                value = targetDate,
                placeholder = "ДД.ММ.ГГГГ",
                isError = !isTargetDateValid,
                errorMessage = "Укажите корректную дату ДД.ММ.ГГГГ",
                onValueChange = { targetDate = ValidationUtils.formatDateInput(it) }
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Напомним, когда наступит любое условие.",
                fontSize = 13.sp,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(20.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Повторять каждые",
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${formatMileage(reminder.intervalKm)} км или ${reminder.intervalMonths} месяцев",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Push-уведомления",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Заранее за 1 000 км / 7 дней\nи в день обслуживания",
                            fontSize = 13.sp,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = pushEnabled,
                        onCheckedChange = { pushEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = SurfaceWhite,
                            checkedTrackColor = GreenSuccess
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            val carLabel = if (car.brand.isNotBlank()) "${car.brand} ${car.model} ${car.year}".trim() else "вашего автомобиля"
            Text(
                text = "Интервал задан для $carLabel.\nСверяйтесь с сервисной книжкой авто.",
                fontSize = 13.sp,
                color = TextSecondary,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(32.dp))

            PrimaryButton(
                text = "Сохранить напоминание",
                enabled = isTargetKmValid && isTargetDateValid,
                onClick = {
                    ServiceBookRepository.updateReminder(
                        reminder.id,
                        targetMileage = parsedTargetKm,
                        targetDate = targetDate.trim(),
                        intervalKm = reminder.intervalKm,
                        intervalMonths = reminder.intervalMonths,
                        push = pushEnabled
                    )
                    onSaved()
                }
            )
        }
    }
}


private fun relativeReminderDateToCalendar(value: String, fallbackMonths: Int): String {
    val match = Regex("через\\s+(\\d+)\\s+(мес\\w*|год|года|лет)", RegexOption.IGNORE_CASE)
        .find(value.trim())
    val amount = match?.groupValues?.getOrNull(1)?.toLongOrNull()
    val unit = match?.groupValues?.getOrNull(2)?.lowercase()
    val months = when {
        amount == null -> fallbackMonths.toLong()
        unit?.startsWith("мес") == true -> amount
        else -> amount * 12L
    }
    return LocalDate.now().plusMonths(months)
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
}

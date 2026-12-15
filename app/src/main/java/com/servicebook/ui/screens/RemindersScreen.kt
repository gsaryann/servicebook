package com.servicebook.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.servicebook.ui.care.LocationProvider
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
import com.servicebook.util.DateVisualTransformation
import com.servicebook.util.ValidationUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private fun inferCategoryForReminder(title: String): String {
    val lower = title.lowercase()
    return when {
        lower.contains("масл") || lower.contains("фильтр") -> "Масло"
        lower.contains("тормоз") || lower.contains("колод") -> "Тормоза"
        lower.contains("шин") || lower.contains("колес") -> "Шины"
        else -> "Другое"
    }
}

@Composable
fun RemindersScreen(
    onConfigureReminder: (String) -> Unit,
    onBack: () -> Unit,
    onRecordService: (category: String, title: String) -> Unit = { _, _ -> }
) {
    val car by ServiceBookRepository.car.collectAsState()
    val reminders by ServiceBookRepository.reminders.collectAsState()
    var showAddReminderDialog by remember { mutableStateOf(false) }
    var showTemplateSetupSheet by remember { mutableStateOf(false) }
    var reminderPendingDelete by remember { mutableStateOf<com.servicebook.model.MaintenanceReminder?>(null) }
    var lastMovedReminder by remember { mutableStateOf<Pair<String, String>?>(null) }
    var newTitle by remember { mutableStateOf("") }
    var newIntervalKm by remember { mutableStateOf("10000") }
    var newIntervalMonths by remember { mutableStateOf("12") }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .navigationBarsPadding()
            .imePadding()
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

            // Reminders cards (overdue first, then closest by remainingKm)
            if (reminders.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Напоминания пока не настроены",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Мы не выдумываем интервалы за вас. Укажите, когда в последний раз меняли масло или расходники — приложение честно рассчитает следующее ТО.",
                            fontSize = 13.sp,
                            color = TextSecondary,
                            lineHeight = 19.sp
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        PrimaryButton(
                            text = "Настроить по шаблонам",
                            onClick = { showTemplateSetupSheet = true }
                        )
                    }
                }
            } else {
                reminders.sortedWith(
                    compareByDescending<com.servicebook.model.MaintenanceReminder> { it.isOverdue || it.remainingKm <= 0 }
                        .thenBy { it.remainingKm }
                ).forEach { reminder ->
                val daysUntil = ValidationUtils.daysUntilDate(reminder.targetDate)
                val isOverdue = reminder.isOverdue || reminder.remainingKm <= 0
                val isSoon = !isOverdue && (reminder.remainingKm < 1000 || (daysUntil != null && daysUntil <= 14L))
                val dateHint = ValidationUtils.formatReminderDateHint(reminder.targetDate)
                val overdueText = when {
                    reminder.remainingKm < 0 -> "Просрочено на ${formatMileage(-reminder.remainingKm)} км"
                    reminder.overdueDays > 0 -> "Просрочено на ${reminder.overdueDays} дн. (было до ${reminder.targetDate})"
                    reminder.remainingKm == 0 -> "Пора на обслуживание · ${formatMileage(reminder.targetMileage)} км"
                    else -> "Требуется обслуживание"
                }
                val (bgColor, accentColor, statusText) = when {
                    isOverdue -> Triple(RedLight, RedDanger, overdueText)
                    isSoon -> Triple(OrangeLight, OrangeAccent, "Через ${formatMileage(reminder.remainingKm)} км · $dateHint")
                    else -> Triple(GreenLight, GreenSuccess, "Через ${formatMileage(reminder.remainingKm)} км · $dateHint")
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable { onConfigureReminder(reminder.id) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = bgColor)
                ) {
                    var menuExpanded by remember(reminder.id) { mutableStateOf(false) }
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = reminder.title,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Действия",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                    containerColor = SurfaceWhite
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Редактировать", color = TextPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onConfigureReminder(reminder.id)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Перенести без записи (+${formatMileage(reminder.intervalKm)} км)",
                                                color = TextPrimary
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            ServiceBookRepository.completeReminder(reminder.id)
                                            lastMovedReminder = reminder.id to reminder.title
                                        }
                                    )
                                    if (reminder.previousTargetMileage != null) {
                                        DropdownMenuItem(
                                            text = { Text("Отменить перенос ↺", color = OrangeAccent) },
                                            onClick = {
                                                menuExpanded = false
                                                ServiceBookRepository.undoCompleteReminder(reminder.id)
                                                if (lastMovedReminder?.first == reminder.id) {
                                                    lastMovedReminder = null
                                                }
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Удалить", color = RedDanger) },
                                        onClick = {
                                            menuExpanded = false
                                            reminderPendingDelete = reminder
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = statusText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                        if (isOverdue || isSoon) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .background(accentColor, RoundedCornerShape(12.dp))
                                    .clickable {
                                        onRecordService(
                                            inferCategoryForReminder(reminder.title),
                                            reminder.title
                                        )
                                    }
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Записать ТО",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SurfaceWhite
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = SurfaceWhite,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (reminders.isNotEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTemplateSetupSheet = true },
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
                            text = "Добавить по шаблону (от последнего ТО)",
                            fontSize = 14.sp,
                            color = NavyPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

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

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAddReminderDialog) {
        val parsedKm = newIntervalKm.filter { it.isDigit() }.toIntOrNull() ?: 0
        val parsedMonths = newIntervalMonths.filter { it.isDigit() }.toIntOrNull() ?: 0
        var touchedRemTitle by remember { mutableStateOf(false) }
        val resetAndClose = {
            newTitle = ""
            newIntervalKm = "10000"
            newIntervalMonths = "12"
            touchedRemTitle = false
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
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    val isNewTitleValid = ValidationUtils.isMeaningfulText(newTitle)
                    val isIntervalKmValid = ValidationUtils.isValidIntervalKm(parsedKm)
                    val isIntervalMonthsValid = ValidationUtils.isValidIntervalMonths(parsedMonths)
                    CustomInputField(
                        label = "Название *",
                        value = newTitle,
                        maxLength = 60,
                        placeholder = "Например: Замена масла АКПП",
                        isError = touchedRemTitle && !isNewTitleValid,
                        errorMessage = "Укажите название напоминания",
                        onValueChange = {
                            newTitle = it
                            touchedRemTitle = true
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CustomInputField(
                        label = "Интервал (км) *",
                        value = newIntervalKm,
                        onlyDigits = true,
                        maxLength = 6,
                        suffixText = "км",
                        isError = newIntervalKm.isNotEmpty() && !isIntervalKmValid,
                        errorMessage = "Укажите интервал от 500 до 250 000 км",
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
                        isError = newIntervalMonths.isNotEmpty() && !isIntervalMonthsValid,
                        errorMessage = "Укажите срок от 1 до 120 месяцев",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        onValueChange = { newIntervalMonths = it }
                    )
                }
            },
            confirmButton = {
                PrimaryButton(
                    text = "Добавить",
                    enabled = ValidationUtils.isMeaningfulText(newTitle) &&
                        ValidationUtils.isValidIntervalKm(parsedKm) &&
                        ValidationUtils.isValidIntervalMonths(parsedMonths),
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

    if (showTemplateSetupSheet) {
        LastServiceSetupSheet(
            currentMileage = car.mileage,
            skipButtonText = "Закрыть",
            onDismiss = { showTemplateSetupSheet = false },
            onSaved = { showTemplateSetupSheet = false }
        )
    }

    val pendingDel = reminderPendingDelete
    if (pendingDel != null) {
        AlertDialog(
            onDismissRequest = { reminderPendingDelete = null },
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Удалить напоминание?",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "Напоминание «${pendingDel.title}» будет удалено для этого автомобиля.",
                    fontSize = 14.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                PrimaryButton(
                    text = "Удалить",
                    onClick = {
                        ServiceBookRepository.deleteReminder(pendingDel.id)
                        reminderPendingDelete = null
                    }
                )
            },
            dismissButton = {
                SecondaryButton(
                    text = "Отмена",
                    onClick = { reminderPendingDelete = null }
                )
            }
        )
    }

    val moved = lastMovedReminder
    if (moved != null) {
        Card(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = NavyPrimary)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Напоминание перенесено",
                    fontSize = 14.sp,
                    color = SurfaceWhite,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Отменить",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = OrangeAccent,
                    modifier = Modifier
                        .clickable {
                            ServiceBookRepository.undoCompleteReminder(moved.first)
                            lastMovedReminder = null
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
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

    var titleText by remember { mutableStateOf(reminder.title) }
    var targetKm by remember { mutableStateOf(reminder.targetMileage.toString()) }
    var targetDate by remember {
        mutableStateOf(
            reminder.targetDate.takeIf { ValidationUtils.isValidDate(it) }
                ?: relativeReminderDateToCalendar(reminder.targetDate, reminder.intervalMonths)
        )
    }
    var intervalKm by remember { mutableStateOf(reminder.intervalKm.toString()) }
    var pushEnabled by remember { mutableStateOf(reminder.pushEnabled) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        context.getSharedPreferences("servicebook_permissions", android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("notifications_requested", true).apply()
        pushEnabled = granted
        if (!granted) ServiceBookRepository.setNotificationsEnabled(false)
    }

    fun enablePushNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            pushEnabled = true
            return
        }
        val activity = context as? Activity
        val canShowRationale = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
        val requested = context.getSharedPreferences("servicebook_permissions", android.content.Context.MODE_PRIVATE)
            .getBoolean("notifications_requested", false)
        if (requested && !canShowRationale) {
            LocationProvider.openAppSettings(context)
        } else {
            context.getSharedPreferences("servicebook_permissions", android.content.Context.MODE_PRIVATE)
                .edit().putBoolean("notifications_requested", true).apply()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .navigationBarsPadding()
            .imePadding()
            .padding(bottom = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        TopBarHeader(
            title = "Настроить ТО",
            showBack = true,
            onBackClick = onBack
        )

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            val isTitleValid = ValidationUtils.isMeaningfulText(titleText)
            val parsedTargetKm = targetKm.filter { it.isDigit() }.toIntOrNull() ?: 0
            val isTargetKmValid = parsedTargetKm in 1..ValidationUtils.MAX_REMINDER_TARGET_KM
            val isTargetDateValid = targetDate.isBlank() || ValidationUtils.isValidDate(targetDate)

            CustomInputField(
                label = "Название напоминания *",
                value = titleText,
                maxLength = 60,
                placeholder = "Например, Замена масла и фильтров",
                isError = !isTitleValid,
                errorMessage = "Укажите название напоминания",
                onValueChange = { titleText = it }
            )
            Spacer(modifier = Modifier.height(14.dp))

            CustomInputField(
                label = "Напомнить на пробеге *",
                value = targetKm,
                onlyDigits = true,
                maxLength = 7,
                suffixText = "км",
                isError = !isTargetKmValid,
                errorMessage = "Укажите пробег от 1 до 2 500 000 км",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                onValueChange = { targetKm = it }
            )
            Spacer(modifier = Modifier.height(14.dp))

            CustomInputField(
                label = "Или не позднее даты",
                value = targetDate,
                placeholder = "ДД.ММ.ГГГГ",
                isError = !isTargetDateValid,
                errorMessage = "Укажите корректную дату ДД.ММ.ГГГГ",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                        onCheckedChange = { enabled -> if (enabled) enablePushNotifications() else pushEnabled = false },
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

            var showDeleteConfirm by remember { mutableStateOf(false) }

            PrimaryButton(
                text = "Сохранить напоминание",
                enabled = isTitleValid && isTargetKmValid && isTargetDateValid,
                onClick = {
                    val parsedInterval = intervalKm.filter { it.isDigit() }.toIntOrNull()?.takeIf { it > 0 } ?: reminder.intervalKm
                    ServiceBookRepository.updateReminder(
                        reminder.id,
                        targetMileage = parsedTargetKm,
                        targetDate = targetDate.trim(),
                        intervalKm = parsedInterval,
                        intervalMonths = reminder.intervalMonths,
                        push = pushEnabled,
                        title = titleText.trim()
                    )
                    onSaved()
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            SecondaryButton(
                text = "Отметить выполненным (+${formatMileage(reminder.intervalKm)} км)",
                onClick = {
                    ServiceBookRepository.completeReminder(reminder.id)
                    onSaved()
                }
            )

            if (reminder.previousTargetMileage != null) {
                Spacer(modifier = Modifier.height(10.dp))
                SecondaryButton(
                    text = "Вернуть в невыполненное (${formatMileage(reminder.previousTargetMileage)} км)",
                    onClick = {
                        ServiceBookRepository.undoCompleteReminder(reminder.id)
                        onSaved()
                    }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Удалить напоминание",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RedDanger,
                    modifier = Modifier
                        .clickable { showDeleteConfirm = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            if (showDeleteConfirm) {
                AlertDialog(
                    onDismissRequest = { showDeleteConfirm = false },
                    containerColor = SurfaceWhite,
                    shape = RoundedCornerShape(24.dp),
                    title = {
                        Text(
                            text = "Удалить напоминание?",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    },
                    text = {
                        Text(
                            text = "Напоминание «${reminder.title}» будет удалено для этого автомобиля.",
                            fontSize = 14.sp,
                            color = TextSecondary
                        )
                    },
                    confirmButton = {
                        PrimaryButton(
                            text = "Удалить",
                            onClick = {
                                showDeleteConfirm = false
                                ServiceBookRepository.deleteReminder(reminder.id)
                                onBack()
                            }
                        )
                    },
                    dismissButton = {
                        SecondaryButton(
                            text = "Отмена",
                            onClick = { showDeleteConfirm = false }
                        )
                    }
                )
            }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LastServiceSetupSheet(
    currentMileage: Int,
    skipButtonText: String = "Пропустить",
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val templates = ServiceBookRepository.standardReminderTemplates
    val selectedKeys = remember { mutableStateMapOf<String, Boolean>() }
    val lastMileageMap = remember { mutableStateMapOf<String, String>() }
    val lastDateDigitsMap = remember { mutableStateMapOf<String, String>() }

    val selectedTemplates = templates.filter { selectedKeys[it.key] == true }
    val canSave = selectedTemplates.isNotEmpty() && selectedTemplates.all { tpl ->
        val km = lastMileageMap[tpl.key]?.toIntOrNull()
        val dateDigits = lastDateDigitsMap[tpl.key].orEmpty()
        val kmOk = km != null && km in 0..currentMileage
        val dateOk = dateDigits.isEmpty() || ValidationUtils.isValidPastOrTodayDateDigits(dateDigits)
        kmOk && dateOk
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceWhite,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Настройка напоминаний о ТО",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Отметьте, что хотите отслеживать, и укажите пробег последней замены. Можно выбрать 1 пункт, несколько или пропустить.",
                fontSize = 13.sp,
                color = TextSecondary,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            templates.forEach { tpl ->
                val isChecked = selectedKeys[tpl.key] == true
                val kmText = lastMileageMap[tpl.key].orEmpty()
                val dateDigits = lastDateDigitsMap[tpl.key].orEmpty()
                val parsedKm = kmText.toIntOrNull()
                val kmError = isChecked && kmText.isNotEmpty() && (parsedKm == null || parsedKm > currentMileage)
                val dateError = isChecked && dateDigits.isNotEmpty() && !ValidationUtils.isValidPastOrTodayDateDigits(dateDigits)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isChecked) Color(0xFFF8FAFC) else BackgroundLight
                    ),
                    border = if (isChecked) BorderStroke(1.5.dp, NavyPrimary) else null
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedKeys[tpl.key] = !isChecked },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { selectedKeys[tpl.key] = it },
                                colors = CheckboxDefaults.colors(checkedColor = NavyPrimary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tpl.title,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Интервал: ${formatMileage(tpl.defaultIntervalKm)} км · ${tpl.defaultIntervalMonths} мес.",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }
                        }

                        if (isChecked) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val suggestedLast = (currentMileage - tpl.defaultIntervalKm / 2).coerceAtLeast(0)
                            CustomInputField(
                                label = "Пробег последней замены *",
                                value = kmText,
                                placeholder = "Например, $suggestedLast",
                                onlyDigits = true,
                                maxLength = 7,
                                suffixText = "км",
                                isError = kmError,
                                errorMessage = "Не больше текущего пробега (${formatMileage(currentMileage)} км)",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                onValueChange = { lastMileageMap[tpl.key] = it }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            CustomInputField(
                                label = "Дата последней замены (необязательно)",
                                value = dateDigits,
                                placeholder = "ДД.ММ.ГГГГ",
                                onlyDigits = true,
                                maxLength = 8,
                                visualTransformation = DateVisualTransformation(),
                                isError = dateError,
                                errorMessage = "Корректная дата ДД.ММ.ГГГГ (не в будущем)",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                onValueChange = { lastDateDigitsMap[tpl.key] = it }
                            )

                            if (parsedKm != null && parsedKm in 0..currentMileage) {
                                val nextKm = parsedKm + tpl.defaultIntervalKm
                                val remaining = nextKm - currentMileage
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (remaining <= 0) {
                                        "Следующее ТО было на ${formatMileage(nextKm)} км · уже просрочено на ${formatMileage(-remaining)} км"
                                    } else {
                                        "Следующее ТО: на ${formatMileage(nextKm)} км (осталось ${formatMileage(remaining)} км)"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (remaining <= 0) RedDanger else GreenSuccess
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            PrimaryButton(
                text = if (selectedTemplates.isEmpty()) {
                    "Выберите хотя бы 1 пункт"
                } else {
                    "Сохранить выбранные (${selectedTemplates.size})"
                },
                enabled = canSave,
                onClick = {
                    val entries = selectedTemplates.mapNotNull { tpl ->
                        val km = lastMileageMap[tpl.key]?.toIntOrNull() ?: return@mapNotNull null
                        val dateDigits = lastDateDigitsMap[tpl.key].orEmpty()
                        val formattedDate = if (dateDigits.length == 8) {
                            ValidationUtils.formatDigitsToDate(dateDigits)
                        } else ""
                        ServiceBookRepository.LastServiceEntry(
                            templateKey = tpl.key,
                            title = tpl.title,
                            lastMileage = km,
                            lastDate = formattedDate,
                            intervalKm = tpl.defaultIntervalKm,
                            intervalMonths = tpl.defaultIntervalMonths
                        )
                    }
                    ServiceBookRepository.applyLastServiceTemplates(entries)
                    onSaved()
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            SecondaryButton(
                text = skipButtonText,
                onClick = onDismiss
            )
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

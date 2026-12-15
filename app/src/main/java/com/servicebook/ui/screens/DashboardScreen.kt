package com.servicebook.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicebook.data.ServiceBookRepository
import com.servicebook.data.weather.PlaceMode
import com.servicebook.ui.care.CareWeatherHolder
import com.servicebook.ui.care.LocationProvider
import com.servicebook.ui.care.buildAdvice
import com.servicebook.ui.care.conditionLabelRu
import com.servicebook.ui.care.formatTempCelsius
import com.servicebook.ui.care.weatherOrNull
import com.servicebook.util.ValidationUtils
import com.servicebook.ui.components.CustomInputField
import com.servicebook.ui.components.PrimaryButton
import com.servicebook.ui.components.SecondaryButton
import com.servicebook.ui.components.TopBarHeader
import com.servicebook.ui.theme.BackgroundLight
import com.servicebook.ui.theme.NavyCard
import com.servicebook.ui.theme.NavyPrimary
import com.servicebook.ui.theme.OrangeAccent
import com.servicebook.ui.theme.OrangeLight
import com.servicebook.ui.theme.RedDanger
import com.servicebook.ui.theme.RedLight
import com.servicebook.ui.theme.SurfaceWhite
import com.servicebook.ui.theme.TextPrimary
import com.servicebook.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun AddCarScreen(
    isNewCar: Boolean = false,
    onCarSaved: () -> Unit,
    onBack: () -> Unit
) {
    val currentCar by ServiceBookRepository.car.collectAsState()
    val isEditMode = remember(isNewCar, currentCar.brand, currentCar.year) {
        !isNewCar && currentCar.year > 0 && currentCar.brand.isNotBlank()
    }
    var brand by remember(isNewCar) { mutableStateOf(if (isNewCar) "" else currentCar.brand) }
    var model by remember(isNewCar) { mutableStateOf(if (isNewCar) "" else currentCar.model) }
    var year by remember(isNewCar) { mutableStateOf(if (isEditMode) currentCar.year.toString() else "") }
    var engine by remember(isNewCar) { mutableStateOf(if (isNewCar) "" else currentCar.engine) }
    var mileage by remember(isNewCar) { mutableStateOf(if (isEditMode && currentCar.mileage > 0) currentCar.mileage.toString() else "") }
    var touchedBrand by remember { mutableStateOf(false) }
    var touchedModel by remember { mutableStateOf(false) }
    var touchedYear by remember { mutableStateOf(false) }
    var touchedMileage by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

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
            title = if (isEditMode) "Редактировать автомобиль" else if (isNewCar) "Новый автомобиль" else "Добавить авто",
            showBack = true,
            onBackClick = onBack
        )

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(
                text = "Заполните один раз — дальше проще",
                fontSize = 15.sp,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(24.dp))

            val cleanYear = ValidationUtils.parseValidCarYear(year) ?: 0
            val cleanMileage = mileage.filter { it.isDigit() }.toIntOrNull() ?: 0
            val isYearValid = ValidationUtils.isValidCarYear(year)
            val isMileageValid = ValidationUtils.isValidMileage(cleanMileage)
            val isBrandValid = ValidationUtils.isValidName(brand)
            val isModelValid = ValidationUtils.isMeaningfulText(model)

            CustomInputField(
                label = "Марка *",
                value = brand,
                onlyLetters = true,
                maxLength = 40,
                placeholder = "Например: Lada",
                isError = touchedBrand && !isBrandValid,
                errorMessage = "Укажите марку (минимум 2 буквы)",
                onValueChange = {
                    brand = it
                    touchedBrand = true
                }
            )
            Spacer(modifier = Modifier.height(14.dp))

            CustomInputField(
                label = "Модель *",
                value = model,
                maxLength = 40,
                placeholder = "Например: Granta",
                isError = touchedModel && !isModelValid,
                errorMessage = "Укажите модель автомобиля",
                onValueChange = {
                    model = it
                    touchedModel = true
                }
            )
            Spacer(modifier = Modifier.height(14.dp))

            CustomInputField(
                label = "Год выпуска *",
                value = year,
                onlyDigits = true,
                maxLength = 4,
                placeholder = "2014",
                isError = touchedYear && !isYearValid,
                errorMessage = "Укажите год от 1950 до ${ValidationUtils.maxAllowedCarYear()}",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                onValueChange = {
                    year = it
                    touchedYear = true
                }
            )
            Spacer(modifier = Modifier.height(14.dp))

            CustomInputField(
                label = "Двигатель",
                value = engine,
                maxLength = 60,
                placeholder = "Например: 1.6 л · бензин · 87 л.с.",
                onValueChange = { engine = it }
            )
            Spacer(modifier = Modifier.height(14.dp))

            CustomInputField(
                label = "Текущий пробег *",
                value = mileage,
                onlyDigits = true,
                maxLength = 7,
                suffixText = "км",
                isError = touchedMileage && !isMileageValid,
                errorMessage = "Укажите пробег от 1 до 2 000 000 км",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                onValueChange = {
                    mileage = it
                    touchedMileage = true
                }
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Пробег поможет точно рассчитать следующее обслуживание.",
                fontSize = 13.sp,
                color = TextSecondary,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(36.dp))

            var showToSetupSheet by remember { mutableStateOf(false) }
    var carPendingDelete by remember { mutableStateOf<com.servicebook.model.Car?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
            var savedCarMileage by remember { mutableStateOf(0) }

            PrimaryButton(
                text = "Сохранить автомобиль",
                enabled = isBrandValid && isModelValid && isYearValid && isMileageValid && !isSaving,
                onClick = {
                    if (isSaving) return@PrimaryButton
                    isSaving = true
                    val wasFirstCar = ServiceBookRepository.car.value.brand.isBlank()
                    if (isNewCar) {
                        ServiceBookRepository.addNewCar(brand, model, cleanYear, engine, cleanMileage)
                        savedCarMileage = cleanMileage
                        showToSetupSheet = true
                    } else {
                        ServiceBookRepository.updateCar(brand, model, cleanYear, engine, cleanMileage)
                        if (wasFirstCar && ServiceBookRepository.reminders.value.isEmpty()) {
                            savedCarMileage = cleanMileage
                            showToSetupSheet = true
                        } else {
                            onCarSaved()
                        }
                    }
                }
            )

            if (showToSetupSheet) {
                LastServiceSetupSheet(
                    currentMileage = savedCarMileage,
                    skipButtonText = "Пропустить",
                    onDismiss = {
                        showToSetupSheet = false
                        onCarSaved()
                    },
                    onSaved = {
                        showToSetupSheet = false
                        onCarSaved()
                    }
                )
            }
        }
    }
}

private fun seasonTileName(season: AppSeason): String = when (season) {
    AppSeason.WINTER -> "Зима"
    AppSeason.SPRING -> "Весна"
    AppSeason.SUMMER -> "Лето"
    AppSeason.AUTUMN -> "Осень"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onNewRecordClick: () -> Unit,
    onAllRemindersClick: () -> Unit,
    onDocumentsClick: () -> Unit,
    onRecordDetailsClick: (String) -> Unit,
    onAddNewCarClick: () -> Unit = {},
    onCareClick: () -> Unit
) {
    val car by ServiceBookRepository.car.collectAsState()
    val cars by ServiceBookRepository.cars.collectAsState()
    val records by ServiceBookRepository.records.collectAsState()
    val reminders by ServiceBookRepository.reminders.collectAsState()
    val checkedChecklistIds by ServiceBookRepository.checkedChecklistIds.collectAsState()
    val weatherLoadResult by CareWeatherHolder.loadResult.collectAsState()
    val weatherPlaceMode by CareWeatherHolder.placeMode.collectAsState()

    var showMileageSheet by remember { mutableStateOf(false) }
    var showCarSwitcherSheet by remember { mutableStateOf(false) }
    var showSeasonChecklistSheet by remember { mutableStateOf(false) }
    var showToSetupSheet by remember { mutableStateOf(false) }
    var carPendingDelete by remember { mutableStateOf<com.servicebook.model.Car?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    var showDriverGuideSheet by remember { mutableStateOf(false) }
    var showLocationRationaleDialog by remember { mutableStateOf(false) }
    val today = remember { ServiceBookRepository.clock() }
    val currentSeason = remember(today) { currentSeasonForMonth(today.monthValue) }
    val seasonItems = remember(currentSeason) { seasonalChecklistFor(currentSeason) }
    val seasonDoneCount = seasonItems.count { it.id in checkedChecklistIds }
    val currentWeather = weatherLoadResult.weatherOrNull()
    val topCareAdvice = remember(currentSeason, currentWeather, checkedChecklistIds, today) {
        buildAdvice(currentSeason, currentWeather, checkedChecklistIds, today).firstOrNull()
    }
    var inputMileage by remember(car.mileage) { mutableStateOf(if (car.mileage > 0) car.mileage.toString() else "") }
    var mileageError by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val carSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        CareWeatherHolder.markLocationPrompted(context)
        if (granted) {
            scope.launch { CareWeatherHolder.refresh(context) }
        }
    }

    LaunchedEffect(Unit) {
        CareWeatherHolder.ensureInitialized(context)
        if (weatherPlaceMode == PlaceMode.AUTO &&
            !LocationProvider.hasCoarsePermission(context) &&
            !CareWeatherHolder.hasPromptedLocationOnce(context)
        ) {
            CareWeatherHolder.markLocationPrompted(context)
            showLocationRationaleDialog = true
        } else {
            CareWeatherHolder.refresh(context)
        }
    }

    val nearestReminder = reminders.sortedWith(
        compareByDescending<com.servicebook.model.MaintenanceReminder> { it.isOverdue || it.remainingKm <= 0 }
            .thenBy { it.remainingKm }
    ).firstOrNull()
    val lastRecord = records.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Top Car Title & Notification Icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showCarSwitcherSheet = true }
                    .padding(vertical = 2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (car.brand.isNotBlank()) "${car.brand} ${car.model}" else "Мой автомобиль",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Выбрать автомобиль",
                        tint = TextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = if (car.brand.isNotBlank()) {
                        listOfNotNull(
                            car.year.takeIf { it > 0 }?.toString(),
                            car.engine.trim().takeIf { it.isNotEmpty() }
                        ).joinToString(" · ")
                    } else {
                        "Нажмите, чтобы добавить авто"
                    },
                    fontSize = 14.sp,
                    color = TextSecondary
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(SurfaceWhite)
                    .clickable { onAllRemindersClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsNone,
                    contentDescription = "Уведомления",
                    tint = TextPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        val hasCar = car.brand.isNotBlank()

        if (!hasCar) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAddNewCarClick() },
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = NavyCard)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = "Гараж пуст",
                        fontSize = 14.sp,
                        color = Color(0xFFBAC7D5)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Добавьте автомобиль",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = SurfaceWhite
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Чтобы отслеживать пробег, записывать работы и получать напоминания о ТО.",
                        fontSize = 14.sp,
                        color = Color(0xFFBAC7D5),
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "+ Добавить авто",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SurfaceWhite
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.NorthEast,
                            contentDescription = null,
                            tint = SurfaceWhite,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        } else {
            // Live Season Mileage Card (digital odometer + native seasonal atmosphere + checklist chip)
            LiveSeasonMileageCard(
                mileage = car.mileage,
                season = currentSeason,
                onUpdateMileageClick = {
                    inputMileage = car.mileage.toString()
                    mileageError = false
                    showMileageSheet = true
                },
                onSeasonChecklistClick = {
                    showSeasonChecklistSheet = true
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Nearest Maintenance Banner with honest service lamp icon
            if (nearestReminder != null) {
                val isOverdueBanner = nearestReminder.isOverdue || nearestReminder.remainingKm <= 0
                val isSoonBanner = !isOverdueBanner && nearestReminder.remainingKm < 1000
                val bannerContainer = when {
                    isOverdueBanner -> RedLight
                    isSoonBanner -> OrangeLight
                    else -> Color(0xFFEAF8F0)
                }
                val bannerAccent = when {
                    isOverdueBanner -> RedDanger
                    isSoonBanner -> OrangeAccent
                    else -> Color(0xFF27AE60)
                }
                val lampIcon = when {
                    nearestReminder.title.contains("масл", ignoreCase = true) -> Icons.Default.WaterDrop
                    nearestReminder.title.contains("тормоз", ignoreCase = true) ||
                        nearestReminder.title.contains("колод", ignoreCase = true) -> Icons.Default.Speed
                    else -> Icons.Default.Build
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onAllRemindersClick() },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = bannerContainer)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(bannerAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = lampIcon,
                                    contentDescription = null,
                                    tint = SurfaceWhite,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isOverdueBanner) "ПРОСРОЧЕНО ТО" else "БЛИЖАЙШЕЕ ТО",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = bannerAccent,
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = when {
                                        nearestReminder.remainingKm < 0 ->
                                            "${nearestReminder.title} · просрочено на ${formatMileage(-nearestReminder.remainingKm)} км"
                                        nearestReminder.overdueDays > 0 ->
                                            "${nearestReminder.title} · просрочено на ${nearestReminder.overdueDays} дн."
                                        nearestReminder.remainingKm == 0 ->
                                            "${nearestReminder.title} · пора на обслуживание"
                                        else ->
                                            "${nearestReminder.title} через ${formatMileage(nearestReminder.remainingKm)} км"
                                    },
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = bannerAccent
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = ValidationUtils.formatMaintenanceDueSubtitle(
                                        targetMileage = nearestReminder.targetMileage,
                                        targetDate = nearestReminder.targetDate,
                                        formattedMileage = formatMileage(nearestReminder.targetMileage)
                                    ),
                                    fontSize = 13.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Все напоминания (${reminders.size})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = bannerAccent
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = bannerAccent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            } else {
                // Honest empty state when user hasn't configured any TO reminders yet
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showToSetupSheet = true },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE9F0F8)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Build,
                                    contentDescription = null,
                                    tint = NavyCard,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "НАПОМИНАНИЯ О ТО",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextSecondary,
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Ещё не настроены",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Укажите, когда в последний раз меняли масло или расходники — приложение честно рассчитает следующее ТО.",
                                    fontSize = 13.sp,
                                    color = TextSecondary,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Настроить по шаблонам →",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OrangeAccent
                            )
                            Text(
                                text = "Все напоминания",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextSecondary,
                                modifier = Modifier.clickable { onAllRemindersClick() }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // + Новая запись
            PrimaryButton(
                text = "+ Новая запись",
                onClick = onNewRecordClick
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Two-tile row: Driver Guide + Season Checklist
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                modifier = Modifier
                    .weight(1f)
                    .clickable { showDriverGuideSheet = true },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(OrangeLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = OrangeAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Шпаргалка водителя",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Офлайн-инструкции",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Card(
                modifier = Modifier
                    .weight(1f)
                    .clickable { showSeasonChecklistSheet = true },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(BackgroundLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Checklist,
                            contentDescription = null,
                            tint = NavyPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "${seasonTileName(currentSeason)} · чек-лист",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$seasonDoneCount из ${seasonItems.size}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Care section block: temperature, condition, top advice of the day
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCareClick() },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BackgroundLight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Thermostat,
                        contentDescription = null,
                        tint = NavyPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Забота об авто",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        if (currentWeather != null) {
                            Text(
                                text = "${formatTempCelsius(currentWeather.tempC)} · ${conditionLabelRu(currentWeather.condition)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OrangeAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = topCareAdvice?.title ?: "Советы по сезону",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Color(0xFF9CA3AF)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Последняя работа Action
        if (lastRecord != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onRecordDetailsClick(lastRecord.id) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Последняя работа",
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${lastRecord.title} · ${formatPrice(lastRecord.price)} ₽",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(30.dp))
    }

    if (showSeasonChecklistSheet) {
        SeasonalChecklistSheet(
            season = currentSeason,
            weather = currentWeather,
            onDismiss = { showSeasonChecklistSheet = false }
        )
    }

    if (showDriverGuideSheet) {
        DriverGuideSheet(
            onDismiss = { showDriverGuideSheet = false },
            weather = currentWeather,
            onOpenChecklistItem = {
                showDriverGuideSheet = false
                showSeasonChecklistSheet = true
            }
        )
    }

    if (showLocationRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showLocationRationaleDialog = false },
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Погода для советов по авто",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )
            },
            text = {
                Text(
                    text = "Чтобы подсказывать актуальные сезонные проверки, приложению нужно примерное местоположение (округляется до ~10 км). Вы также можете выбрать город вручную на экране «Забота об авто».",
                    fontSize = 14.sp,
                    color = TextSecondary,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLocationRationaleDialog = false
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = OrangeAccent
                    )
                ) {
                    Text(
                        text = "Разрешить",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OrangeAccent
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLocationRationaleDialog = false },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = TextSecondary
                    )
                ) {
                    Text(
                        text = "Не сейчас",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary
                    )
                }
            }
        )
    }

    if (showMileageSheet) {
        val parsedMileage = inputMileage.filter { it.isDigit() }.toIntOrNull() ?: 0
        ModalBottomSheet(
            onDismissRequest = { showMileageSheet = false },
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
                    .padding(24.dp)
            ) {
                Text(
                    text = "Обновить пробег",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Предыдущий: ${formatMileage(car.mileage)} км",
                    fontSize = 14.sp,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(20.dp))

                val isMileageTooHigh = parsedMileage > ValidationUtils.MAX_MILEAGE_KM
                CustomInputField(
                    label = "",
                    value = inputMileage,
                    onlyDigits = true,
                    maxLength = 7,
                    suffixText = "км",
                    isError = mileageError || (inputMileage.isNotEmpty() && isMileageTooHigh),
                    errorMessage = if (isMileageTooHigh) {
                        "Пробег не может превышать 2 000 000 км"
                    } else {
                        "Новый пробег не может быть меньше текущего (${formatMileage(car.mileage)} км)"
                    },
                    onValueChange = {
                        inputMileage = it
                        mileageError = false
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    placeholder = "Введите новый пробег"
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(500, 1000, 5000).forEach { delta ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = OrangeLight,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    val base = if (parsedMileage > 0) parsedMileage else car.mileage
                                    inputMileage = (base + delta).coerceAtMost(ValidationUtils.MAX_MILEAGE_KM).toString()
                                    mileageError = false
                                }
                        ) {
                            Text(
                                text = "+${formatMileage(delta)}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OrangeAccent,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
                            )
                        }
                    }
                }

                if (nearestReminder != null && parsedMileage in car.mileage..ValidationUtils.MAX_MILEAGE_KM) {
                    val remaining = nearestReminder.targetMileage - parsedMileage
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (remaining > 0) {
                            "До «${nearestReminder.title}» останется ${formatMileage(remaining)} км"
                        } else {
                            "«${nearestReminder.title}» просрочено на ${formatMileage(-remaining)} км"
                        },
                        fontSize = 13.sp,
                        color = if (remaining > 0) TextSecondary else Color(0xFFD93025)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                PrimaryButton(
                    text = "Сохранить",
                    enabled = inputMileage.isNotEmpty() && !isMileageTooHigh,
                    onClick = {
                        val newKm = parsedMileage
                        if (newKm in car.mileage..ValidationUtils.MAX_MILEAGE_KM) {
                            ServiceBookRepository.updateMileage(newKm)
                            scope.launch { sheetState.hide() }.invokeOnCompletion {
                                showMileageSheet = false
                            }
                        } else {
                            mileageError = true
                        }
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                SecondaryButton(
                    text = "Отмена",
                    onClick = {
                        scope.launch { sheetState.hide() }.invokeOnCompletion {
                            showMileageSheet = false
                        }
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showCarSwitcherSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCarSwitcherSheet = false },
            sheetState = carSheetState,
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                Text(
                    text = "Мои автомобили",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (cars.isEmpty()) {
                    Text(
                        text = "У вас пока нет добавленных автомобилей.",
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                } else {
                    cars.forEach { item ->
                        val isSelected = item.id == car.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clickable {
                                    ServiceBookRepository.switchCar(item.id)
                                    scope.launch { carSheetState.hide() }.invokeOnCompletion {
                                        showCarSwitcherSheet = false
                                    }
                                },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) OrangeLight else BackgroundLight
                            ),
                            border = if (isSelected) BorderStroke(1.5.dp, OrangeAccent) else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) OrangeAccent else SurfaceWhite),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DirectionsCar,
                                        contentDescription = null,
                                        tint = if (isSelected) Color.White else TextPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.brand} ${item.model}".trim(),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${item.year} · ${formatMileage(item.mileage)} км",
                                        fontSize = 13.sp,
                                        color = TextSecondary
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Активный",
                                        tint = OrangeAccent
                                    )
                                }
                                IconButton(
                                    onClick = { carPendingDelete = item },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Удалить авто",
                                        tint = RedDanger,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                PrimaryButton(
                    text = "+ Добавить новый автомобиль",
                    onClick = {
                        scope.launch { carSheetState.hide() }.invokeOnCompletion {
                            showCarSwitcherSheet = false
                            onAddNewCarClick()
                        }
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    val pendingCarDel = carPendingDelete
    if (pendingCarDel != null) {
        AlertDialog(
            onDismissRequest = { carPendingDelete = null },
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Удалить автомобиль?",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "Автомобиль «${pendingCarDel.brand} ${pendingCarDel.model}» и все его записи ТО, документы, напоминания и заметки будут удалены.",
                    fontSize = 14.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                PrimaryButton(
                    text = "Удалить",
                    onClick = {
                        ServiceBookRepository.deleteCar(pendingCarDel.id, context = context)
                        carPendingDelete = null
                        if (ServiceBookRepository.cars.value.isEmpty()) {
                            showCarSwitcherSheet = false
                        }
                    }
                )
            },
            dismissButton = {
                SecondaryButton(
                    text = "Отмена",
                    onClick = { carPendingDelete = null }
                )
            }
        )
    }

    if (showToSetupSheet) {
        LastServiceSetupSheet(
            currentMileage = car.mileage,
            skipButtonText = "Позже",
            onDismiss = { showToSetupSheet = false },
            onSaved = { showToSetupSheet = false }
        )
    }
}

fun formatMileage(km: Int): String {
    return String.format(java.util.Locale.US, "%,d", km).replace(",", " ")
}

fun formatPrice(price: Int): String {
    return String.format(java.util.Locale.US, "%,d", price).replace(",", " ")
}

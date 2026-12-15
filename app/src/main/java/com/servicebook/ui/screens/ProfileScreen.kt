package com.servicebook.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.compose.runtime.DisposableEffect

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicebook.BuildConfig
import com.servicebook.data.AuthApiClient
import com.servicebook.data.AuthApiException
import com.servicebook.data.ServiceBookRepository
import com.servicebook.ui.care.CareWeatherHolder
import com.servicebook.ui.care.LocationProvider
import com.servicebook.ui.components.CustomInputField
import com.servicebook.ui.components.PrimaryButton
import com.servicebook.ui.components.SecondaryButton
import com.servicebook.ui.theme.BackgroundLight
import com.servicebook.ui.theme.GreenLight
import com.servicebook.ui.theme.GreenSuccess
import com.servicebook.ui.theme.NavyPrimary
import com.servicebook.ui.theme.OrangeAccent
import com.servicebook.ui.theme.OrangeLight
import com.servicebook.ui.theme.RedDanger
import com.servicebook.ui.theme.SurfaceWhite
import com.servicebook.ui.theme.TextPrimary
import com.servicebook.ui.theme.TextSecondary
import com.servicebook.ui.theme.TextTertiary
import com.servicebook.util.DateVisualTransformation
import com.servicebook.util.ValidationUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onMyCarClick: () -> Unit,
    onRemindersClick: () -> Unit,
    onLogout: () -> Unit,
    onAccountDeleted: () -> Unit = onLogout,
    onReauthenticateForDelete: () -> Unit = onLogout
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val locationGranted = remember { mutableStateOf(LocationProvider.hasAnyPermission(context)) }
    val locationPrecision = remember { mutableStateOf(LocationProvider.permissionLabel(context)) }
    val notificationGranted = remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }
    val lifecycleOwner = context as? LifecycleOwner

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        CareWeatherHolder.markLocationPrompted(context)
        locationGranted.value =
            permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        locationPrecision.value = LocationProvider.permissionLabel(context)
        if (locationGranted.value) coroutineScope.launch { CareWeatherHolder.chooseAuto(context) }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        context.getSharedPreferences("servicebook_permissions", android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("notifications_requested", true).apply()
        notificationGranted.value = granted
        ServiceBookRepository.setNotificationsEnabled(granted)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                locationGranted.value = LocationProvider.hasAnyPermission(context)
                locationPrecision.value = LocationProvider.permissionLabel(context)
                notificationGranted.value =
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                if (locationGranted.value) coroutineScope.launch { CareWeatherHolder.refresh(context) }
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }

    fun requestLocationAccess() {
        if (LocationProvider.hasFinePermission(context)) {
            locationGranted.value = true
            locationPrecision.value = LocationProvider.permissionLabel(context)
            coroutineScope.launch { CareWeatherHolder.chooseAuto(context) }
            return
        }
        val activity = context as? Activity
        val canShowRationale = activity != null && (
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION) ||
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION)
        )
        if (CareWeatherHolder.hasPromptedLocationOnce(context) && !canShowRationale) {
            LocationProvider.openAppSettings(context)
        } else {
            locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    fun requestNotificationAccess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            notificationGranted.value = true
            ServiceBookRepository.setNotificationsEnabled(!ServiceBookRepository.notificationsEnabled.value)
            return
        }
        val activity = context as? Activity
        val canShowRationale = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
        if (!canShowRationale && notificationPermissionWasRequested(context)) {
            LocationProvider.openAppSettings(context)
        } else {
            context.getSharedPreferences("servicebook_permissions", android.content.Context.MODE_PRIVATE)
                .edit().putBoolean("notifications_requested", true).apply()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val userProfile by ServiceBookRepository.userProfile.collectAsState()
    val car by ServiceBookRepository.car.collectAsState()
    val reminders by ServiceBookRepository.reminders.collectAsState()
    val notificationsEnabled by ServiceBookRepository.notificationsEnabled.collectAsState()
    val linkedProvidersState by ServiceBookRepository.linkedAuthProviders.collectAsState()
    val linkedProviders = linkedProvidersState.ifEmpty {
        setOfNotNull(ServiceBookRepository.getAuthProvider()?.lowercase())
    }

    var showEditProfileSheet by remember { mutableStateOf(false) }
    var showDriverGuideSheet by remember { mutableStateOf(false) }
    var firstName by remember(userProfile.firstName) { mutableStateOf(userProfile.firstName) }
    var lastName by remember(userProfile.lastName) { mutableStateOf(userProfile.lastName) }
    var birthDateDigits by remember(userProfile.birthDate) {
        mutableStateOf(userProfile.birthDate.filter { it.isDigit() })
    }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var requiresReauth by remember { mutableStateOf(false) }

    val initials = buildString {
        userProfile.firstName.trim().firstOrNull()?.let { append(it.uppercaseChar()) }
        userProfile.lastName.trim().firstOrNull()?.let { append(it.uppercaseChar()) }
    }.ifBlank { "АВ" }
    val displayName = listOf(userProfile.firstName, userProfile.lastName)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(" ")
        .ifBlank { "Пользователь" }
    val profileSubtitle = listOf(userProfile.phone.trim(), userProfile.birthDate.trim())
        .filter { it.isNotEmpty() }
        .joinToString(" · ")
        .ifBlank { "Нажмите, чтобы заполнить личные данные" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Профиль",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Clickable User Profile Card (opens Personal Data sheet)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    firstName = userProfile.firstName
                    lastName = userProfile.lastName
                    birthDateDigits = userProfile.birthDate.filter { it.isDigit() }
                    showEditProfileSheet = true
                },
            shape = RoundedCornerShape(18.dp),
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
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(NavyPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = SurfaceWhite
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = profileSubtitle,
                        fontSize = 13.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (linkedProviders.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if ("telegram" in linkedProviders) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Color(0xFFE9F0F8))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Telegram ✓",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyPrimary
                                    )
                                }
                            }
                            if ("yandex" in linkedProviders) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(OrangeLight)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Яндекс ID ✓",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OrangeAccent
                                    )
                                }
                            }
                        }
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Личные данные",
                    tint = TextTertiary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Active Car Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onMyCarClick() },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Активный автомобиль",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (car.brand.isNotBlank()) {
                            "${car.brand} ${car.model} · ${car.year}".trim()
                        } else {
                            "Не добавлен"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = if (car.brand.isNotBlank()) "Изменить ›" else "Добавить ›",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OrangeAccent
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Reminders Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onRemindersClick() },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Напоминания о ТО",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (reminders.isEmpty()) "Не настроены" else "Активных напоминаний: ${reminders.size}",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = TextTertiary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Push Notifications Toggle Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { requestNotificationAccess() },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Push-уведомления",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Напоминание обновить пробег и о сроке ТО",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (notificationsEnabled) GreenLight else Color(0xFFF0F2F5))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (notificationsEnabled) "ВКЛ" else "ВЫКЛ",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (notificationsEnabled) GreenSuccess else TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // GPS access is managed independently from manual city selection.
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { requestLocationAccess() },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Геолокация", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("Для погоды и сезонных советов · ${locationPrecision.value}", fontSize = 12.sp, color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (locationGranted.value) GreenLight else Color(0xFFF0F2F5))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (locationGranted.value) "ВКЛ" else "ВЫКЛ",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (locationGranted.value) GreenSuccess else TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Driver Guide Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showDriverGuideSheet = true },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Шпаргалка водителя",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Прикурить, лампочки приборки, перегрев, колесо",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = TextTertiary
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "Выйти из аккаунта",
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = RedDanger,
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    ServiceBookRepository.logout()
                    onLogout()
                }
                .padding(12.dp),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Удалить аккаунт и все данные",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = RedDanger,
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    deleteError = null
                    requiresReauth = false
                    showDeleteDialog = true
                }
                .padding(12.dp),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showEditProfileSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val isFirstNameValid = ValidationUtils.isValidName(firstName)
        val isLastNameValid = ValidationUtils.isValidName(lastName)
        val isBirthDateValid = birthDateDigits.isEmpty() || ValidationUtils.isValidBirthDateDigits(birthDateDigits)
        val authProvider = ServiceBookRepository.getAuthProvider()

        ModalBottomSheet(
            onDismissRequest = { showEditProfileSheet = false },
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
                    text = "Личные данные",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(14.dp))

                CustomInputField(
                    label = "Имя *",
                    value = firstName,
                    onlyLetters = true,
                    maxLength = 40,
                    isError = !isFirstNameValid,
                    errorMessage = "Только буквы, минимум 2 символа",
                    onValueChange = { firstName = it }
                )
                Spacer(modifier = Modifier.height(10.dp))

                CustomInputField(
                    label = "Фамилия *",
                    value = lastName,
                    onlyLetters = true,
                    maxLength = 40,
                    isError = !isLastNameValid,
                    errorMessage = "Только буквы, минимум 2 символа",
                    onValueChange = { lastName = it }
                )
                Spacer(modifier = Modifier.height(10.dp))

                CustomInputField(
                    label = "Дата рождения",
                    value = birthDateDigits,
                    placeholder = "ДД.ММ.ГГГГ",
                    onlyDigits = true,
                    maxLength = 8,
                    visualTransformation = DateVisualTransformation(),
                    isError = !isBirthDateValid,
                    errorMessage = "Возраст от 14 до 105 лет (ДД.ММ.ГГГГ)",
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                    ),
                    onValueChange = { birthDateDigits = it }
                )
                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = BackgroundLight)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Телефон: ${userProfile.phone.ifBlank { "не указан" }}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary
                        )
                        if (linkedProviders.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if ("telegram" in linkedProviders) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(Color(0xFFE9F0F8))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Telegram ✓",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NavyPrimary
                                        )
                                    }
                                }
                                if ("yandex" in linkedProviders) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(OrangeLight)
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Яндекс ID ✓",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = OrangeAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                PrimaryButton(
                    text = "Сохранить данные",
                    enabled = isFirstNameValid && isLastNameValid && isBirthDateValid,
                    onClick = {
                        val fullBirth = if (birthDateDigits.isEmpty()) "" else ValidationUtils.formatDigitsToDate(birthDateDigits)
                        ServiceBookRepository.updateUserProfile(firstName.trim(), lastName.trim(), fullBirth)
                        showEditProfileSheet = false
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                SecondaryButton(
                    text = "Закрыть",
                    onClick = { showEditProfileSheet = false }
                )
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showDriverGuideSheet) {
        DriverGuideSheet(onDismiss = { showDriverGuideSheet = false })
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) {
                    showDeleteDialog = false
                }
            },
            title = {
                Text(
                    text = "Удалить аккаунт и все данные?",
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Column {
                    Text(
                        text = "Вы собираетесь безвозвратно удалить аккаунт и все связанные с ним данные: автомобили, историю обслуживания, фотографии, документы и настройки. Восстановить данные после удаления будет невозможно.",
                        color = TextSecondary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                    if (isDeleting) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Удаление аккаунта...", fontSize = 13.sp, color = TextPrimary)
                        }
                    }
                    if (deleteError != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = deleteError!!,
                            color = RedDanger,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            },
            confirmButton = {
                if (requiresReauth) {
                    TextButton(
                        enabled = !isDeleting,
                        onClick = {
                            showDeleteDialog = false
                            ServiceBookRepository.logout()
                            onReauthenticateForDelete()
                        }
                    ) {
                        Text("Подтвердить вход", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    TextButton(
                        enabled = !isDeleting,
                        onClick = {
                            isDeleting = true
                            deleteError = null
                            coroutineScope.launch {
                                val sessionToken = ServiceBookRepository.getAuthSessionToken()
                                val authProvider = ServiceBookRepository.getAuthProvider()
                                if (!sessionToken.isNullOrBlank()) {
                                    try {
                                        AuthApiClient.deleteAccount(BuildConfig.AUTH_API_BASE_URL, sessionToken)
                                    } catch (error: AuthApiException) {
                                        isDeleting = false
                                        if (error.statusCode == 401) {
                                            requiresReauth = true
                                            deleteError = "Сессия истекла. Подтвердите вход заново, чтобы удалить аккаунт."
                                        } else {
                                            deleteError = error.message ?: "Не удалось удалить аккаунт. Проверьте подключение и повторите попытку."
                                        }
                                        return@launch
                                    } catch (error: Exception) {
                                        isDeleting = false
                                        deleteError = error.message ?: "Не удалось удалить аккаунт. Повторите попытку."
                                        return@launch
                                    }
                                } else if (authProvider == "telegram") {
                                    isDeleting = false
                                    requiresReauth = true
                                    deleteError = "Отсутствует активная серверная сессия. Подтвердите вход через Telegram заново для полного удаления аккаунта."
                                    return@launch
                                }

                                val yandexToken = ServiceBookRepository.getYandexAccessToken()
                                if (!yandexToken.isNullOrBlank()) {
                                    AuthApiClient.revokeYandexToken(yandexToken, "f2a2a3573a88413fab17c67ecc095622")
                                }

                                ServiceBookRepository.deleteAccountAndAllData(context)
                                isDeleting = false
                                showDeleteDialog = false
                                onAccountDeleted()
                            }
                        }
                    ) {
                        Text("Удалить аккаунт", color = RedDanger, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = { showDeleteDialog = false }
                ) {
                    Text("Отмена", color = TextPrimary)
                }
            }
        )
    }
}


private fun notificationPermissionWasRequested(context: android.content.Context): Boolean =
    context.getSharedPreferences("servicebook_permissions", android.content.Context.MODE_PRIVATE)
        .getBoolean("notifications_requested", false)

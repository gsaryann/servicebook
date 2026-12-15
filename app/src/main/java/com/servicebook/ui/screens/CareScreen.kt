package com.servicebook.ui.screens

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import com.servicebook.data.ServiceBookRepository
import com.servicebook.ui.care.ActionKind
import com.servicebook.ui.care.CARE_DISCLAIMER
import com.servicebook.ui.care.CareWeatherHolder
import com.servicebook.ui.care.LocationProvider
import com.servicebook.ui.care.PlaceSheet
import com.servicebook.ui.care.WEATHER_CREDIT
import com.servicebook.ui.care.WeatherAtmosphereBackdrop
import com.servicebook.ui.care.buildAdvice
import com.servicebook.ui.care.careUiState
import com.servicebook.ui.care.forecastTomorrowAdvice
import com.servicebook.ui.care.weatherOrNull
import com.servicebook.ui.components.PrimaryButton
import com.servicebook.ui.components.SecondaryButton
import com.servicebook.ui.components.TopBarHeader
import com.servicebook.ui.theme.BackgroundLight
import com.servicebook.ui.theme.NavyCard
import com.servicebook.ui.theme.NavyPrimary
import com.servicebook.ui.theme.OrangeAccent
import com.servicebook.ui.theme.OrangeLight
import com.servicebook.ui.theme.SurfaceWhite
import com.servicebook.ui.theme.TextPrimary
import com.servicebook.ui.theme.TextSecondary
import kotlinx.coroutines.launch

private fun seasonAdjectiveRu(season: AppSeason): String = when (season) {
    AppSeason.WINTER -> "Зимний"
    AppSeason.SPRING -> "Весенний"
    AppSeason.SUMMER -> "Летний"
    AppSeason.AUTUMN -> "Осенний"
}

@Composable
fun CareScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val loadResult by CareWeatherHolder.loadResult.collectAsState()
    val placeMode by CareWeatherHolder.placeMode.collectAsState()
    val manualCity by CareWeatherHolder.manualCity.collectAsState()
    val isLoading by CareWeatherHolder.isLoading.collectAsState()
    val cityError by CareWeatherHolder.cityError.collectAsState()
    val checkedIds by ServiceBookRepository.checkedChecklistIds.collectAsState()

    val today = remember { ServiceBookRepository.clock() }
    val weather = loadResult.weatherOrNull()
    val season = remember(today, weather) { effectiveSeason(today, weather) }
    val checklist = remember(season) { seasonalChecklistFor(season) }
    val doneCount = checklist.count { it.id in checkedIds }
    val adviceList = remember(season, weather, checkedIds, today) {
        buildAdvice(season, weather, checkedIds, today)
    }
    val tomorrowAdvice = remember(season, weather, checkedIds, today) {
        forecastTomorrowAdvice(season, weather, checkedIds, today)
    }
    val uiState = remember(loadResult, adviceList, today, placeMode) {
        careUiState(
            result = loadResult,
            advice = adviceList,
            today = today,
            placeMode = placeMode
        )
    }

    var expandedIndex by remember { mutableIntStateOf(0) }
    var showChecklistSheet by remember { mutableStateOf(false) }
    var guideTopicToOpen by remember { mutableStateOf<String?>(null) }
    var showPlaceSheet by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        CareWeatherHolder.markLocationPrompted(context)
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            scope.launch { CareWeatherHolder.chooseAuto(context) }
        }
    }

    fun requestLocationOrOpenSettings() {
        if (LocationProvider.hasAnyPermission(context)) {
            scope.launch { CareWeatherHolder.chooseAuto(context) }
            return
        }
        val activity = context as? Activity
        val alreadyPrompted = CareWeatherHolder.hasPromptedLocationOnce(context)
        val shouldShowRationale = activity != null && (
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION) ||
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        if (alreadyPrompted && !shouldShowRationale) {
            LocationProvider.openAppSettings(context)
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(Unit) {
        CareWeatherHolder.ensureInitialized(context)
        CareWeatherHolder.refresh(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .navigationBarsPadding()
    ) {
        TopBarHeader(
            title = "Забота об авто",
            showBack = true,
            onBackClick = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // 1. Weather Card or Unavailable Block
            if (uiState.weatherAvailable && weather != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        WeatherAtmosphereBackdrop(
                            condition = weather.condition,
                            isDay = weather.isDay,
                            windKph = weather.windKph,
                            modifier = Modifier.matchParentSize()
                        )
                        Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .clickable {
                                        CareWeatherHolder.clearCityError()
                                        showPlaceSheet = true
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = Color(0xFFBAE6FD),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = uiState.placeChipText.orEmpty(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SurfaceWhite
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = Color(0xFFBAC7D5),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            IconButton(
                                onClick = { scope.launch { CareWeatherHolder.refresh(context) } },
                                enabled = !isLoading,
                                modifier = Modifier.size(32.dp)
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = SurfaceWhite
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Обновить погоду",
                                        tint = Color(0xFFBAC7D5),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = uiState.temperatureText.orEmpty(),
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SurfaceWhite
                                )
                                Text(
                                    text = uiState.conditionText.orEmpty(),
                                    fontSize = 15.sp,
                                    color = Color(0xFFD5E1EE)
                                )
                            }
                            if (!uiState.updatedAgoText.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.12f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = uiState.updatedAgoText,
                                        fontSize = 11.sp,
                                        color = Color(0xFFFDE68A)
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BackgroundLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = NavyPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Погода недоступна",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Показываем советы по текущему сезону",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                PrimaryButton(
                                    text = "Разрешить",
                                    onClick = { requestLocationOrOpenSettings() }
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                SecondaryButton(
                                    text = "Выбрать город",
                                    onClick = {
                                        CareWeatherHolder.clearCityError()
                                        showPlaceSheet = true
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 2. Forecast row (hidden if no forecast days)
            if (!uiState.forecastText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Прогноз",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = uiState.forecastText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        if (tomorrowAdvice != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Стоит подготовить заранее: ${tomorrowAdvice.title}",
                                fontSize = 13.sp,
                                color = OrangeAccent,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // 3. "Что проверить сегодня" — up to 3 expandable advice cards
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Что проверить сегодня",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (uiState.advice.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                ) {
                    Text(
                        text = "Все пункты сезонного чек-листа отмечены.",
                        fontSize = 14.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                uiState.advice.forEachIndexed { index, advice ->
                    val isExpanded = expandedIndex == index
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clickable {
                                expandedIndex = if (isExpanded) -1 else index
                            },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = advice.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                    if (!advice.weatherReason.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(OrangeLight)
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = advice.weatherReason,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = OrangeAccent
                                            )
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = TextSecondary
                                )
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = advice.why,
                                        fontSize = 13.sp,
                                        color = TextSecondary,
                                        lineHeight = 18.sp
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    val buttonText = when (advice.actionKind) {
                                        ActionKind.CHECKLIST -> "В чек-листе"
                                        ActionKind.GUIDE -> "Инструкция"
                                    }
                                    SecondaryButton(
                                        text = buttonText,
                                        onClick = {
                                            when (advice.actionKind) {
                                                ActionKind.CHECKLIST -> showChecklistSheet = true
                                                ActionKind.GUIDE -> guideTopicToOpen = advice.topicId
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Checklist button (neutral wording without calendar season label)
            Spacer(modifier = Modifier.height(6.dp))
            PrimaryButton(
                text = "Чек-лист авто · $doneCount из ${checklist.size}",
                onClick = { showChecklistSheet = true }
            )

            // 5. Disclaimer and WeatherAPI.com credit
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = CARE_DISCLAIMER,
                fontSize = 12.sp,
                color = TextSecondary,
                lineHeight = 17.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = WEATHER_CREDIT,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(28.dp))
        }
    }

    if (showChecklistSheet) {
        SeasonalChecklistSheet(
            season = season,
            weather = weather,
            onDismiss = { showChecklistSheet = false }
        )
    }

    if (guideTopicToOpen != null) {
        DriverGuideSheet(
            onDismiss = { guideTopicToOpen = null },
            initialTopicId = guideTopicToOpen,
            weather = weather,
            onOpenChecklistItem = {
                guideTopicToOpen = null
                showChecklistSheet = true
            }
        )
    }

    if (showPlaceSheet) {
        PlaceSheet(
            currentPlace = weather?.place ?: manualCity,
            mode = placeMode,
            onAuto = {
                showPlaceSheet = false
                requestLocationOrOpenSettings()
            },
            onCityEntered = { city ->
                scope.launch {
                    val ok = CareWeatherHolder.chooseCity(context, city)
                    if (ok) {
                        showPlaceSheet = false
                    }
                }
            },
            error = cityError,
            isSearching = isLoading,
            onDismiss = {
                CareWeatherHolder.clearCityError()
                showPlaceSheet = false
            }
        )
    }
}

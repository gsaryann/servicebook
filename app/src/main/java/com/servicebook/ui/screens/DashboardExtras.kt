package com.servicebook.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicebook.data.ServiceBookRepository
import com.servicebook.data.weather.Condition
import com.servicebook.data.weather.Weather
import com.servicebook.ui.care.GUIDE_TO_CHECKLIST_ITEM
import com.servicebook.ui.care.WeatherAtmosphereBackdrop
import com.servicebook.ui.care.relevanceLabel
import com.servicebook.ui.components.SecondaryButton
import com.servicebook.ui.theme.BackgroundLight
import com.servicebook.ui.theme.ChipUnselected
import com.servicebook.ui.theme.NavyPrimary
import com.servicebook.ui.theme.OrangeAccent
import com.servicebook.ui.theme.OrangeLight
import com.servicebook.ui.theme.RedDanger
import com.servicebook.ui.theme.RedLight
import com.servicebook.ui.theme.SurfaceWhite
import com.servicebook.ui.theme.TextPrimary
import com.servicebook.ui.theme.TextSecondary
import java.time.LocalDate
import kotlin.math.sin

enum class AppSeason(
    val chipLabel: String,
    val sheetTitle: String,
    val sheetSubtitle: String,
    val gradientStart: Color,
    val gradientMid: Color,
    val gradientEnd: Color,
    val chipBg: Color,
    val chipBorder: Color,
    val chipText: Color
) {
    WINTER(
        chipLabel = "❄ Зима · чек-лист",
        sheetTitle = "Зима · чек-лист подготовки",
        sheetSubtitle = "Проверьте ключевые узлы до сильных морозов",
        gradientStart = Color(0xFF0F223D),
        gradientMid = Color(0xFF16325B),
        gradientEnd = Color(0xFF12233F),
        chipBg = Color(0x2938BDF8),
        chipBorder = Color(0x5238BDF8),
        chipText = Color(0xFFBAE6FD)
    ),
    SPRING(
        chipLabel = "Весна · чек-лист",
        sheetTitle = "Весна · проверка после зимы",
        sheetSubtitle = "Что стоит проверить после реагентов и перепадов температур",
        gradientStart = Color(0xFF102540),
        gradientMid = Color(0xFF153A52),
        gradientEnd = Color(0xFF13243F),
        chipBg = Color(0x2634D399),
        chipBorder = Color(0x4D34D399),
        chipText = Color(0xFFA7F3D0)
    ),
    SUMMER(
        chipLabel = "Лето · чек-лист",
        sheetTitle = "Лето · подготовка к жаре и трассе",
        sheetSubtitle = "Охлаждение, кондиционер и давление в шинах",
        gradientStart = Color(0xFF13243F),
        gradientMid = Color(0xFF1B3459),
        gradientEnd = Color(0xFF13243F),
        chipBg = Color(0x29FBBF24),
        chipBorder = Color(0x52FBBF24),
        chipText = Color(0xFFFDE68A)
    ),
    AUTUMN(
        chipLabel = "Осень · чек-лист",
        sheetTitle = "Осень · подготовка к дождям и холодам",
        sheetSubtitle = "Свет, щётки, резина и аккумулятор до первых заморозков",
        gradientStart = Color(0xFF122138),
        gradientMid = Color(0xFF242E47),
        gradientEnd = Color(0xFF13243F),
        chipBg = Color(0x2EE86339),
        chipBorder = Color(0x59E86339),
        chipText = Color(0xFFFDBA74)
    )
}

fun currentSeasonForMonth(month: Int = LocalDate.now().monthValue): AppSeason = when (month) {
    12, 1, 2 -> AppSeason.WINTER
    3, 4, 5 -> AppSeason.SPRING
    6, 7, 8 -> AppSeason.SUMMER
    else -> AppSeason.AUTUMN
}

fun seasonCycleId(date: LocalDate = LocalDate.now()): String = when (date.monthValue) {
    12 -> "winter-${date.year}"
    1, 2 -> "winter-${date.year - 1}"
    3, 4, 5 -> "spring-${date.year}"
    6, 7, 8 -> "summer-${date.year}"
    else -> "autumn-${date.year}"
}

/**
 * Adjusts the calendar season to the actual local climate when live weather is available
 * (e.g., Lagos at +30 C in December -> SUMMER; freezing snow in November -> WINTER).
 * Falls back to the calendar season when weather is unavailable.
 */
fun effectiveSeason(
    date: LocalDate = LocalDate.now(),
    weather: Weather? = null
): AppSeason {
    val calendar = currentSeasonForMonth(date.monthValue)
    if (weather == null) return calendar
    val temp = weather.tempC
    val isSnow = weather.condition == Condition.SNOW || weather.condition == Condition.SLEET
    return when (calendar) {
        AppSeason.WINTER -> when {
            temp >= 20.0 -> AppSeason.SUMMER
            temp >= 15.0 -> AppSeason.SPRING
            else -> AppSeason.WINTER
        }
        AppSeason.SPRING, AppSeason.AUTUMN -> when {
            temp <= -5.0 || (temp <= 0.0 && isSnow) -> AppSeason.WINTER
            temp >= 25.0 -> AppSeason.SUMMER
            else -> calendar
        }
        AppSeason.SUMMER -> when {
            temp <= 0.0 -> AppSeason.WINTER
            temp <= 5.0 -> AppSeason.AUTUMN
            else -> AppSeason.SUMMER
        }
    }
}

data class SeasonalCheckItem(val id: String, val title: String, val detail: String)

fun seasonalChecklistFor(season: AppSeason): List<SeasonalCheckItem> = when (season) {
    AppSeason.WINTER -> listOf(
        SeasonalCheckItem("w1", "Аккумулятор (АКБ)", "Напряжение покоя должно быть ≥ 12.6 В (при ≤ 12.2 В — подзарядить до морозов). Очистите клеммы от окислов."),
        SeasonalCheckItem("w2", "Свечи зажигания и катушки", "Изношенные свечи с увеличенным зазором резко ухудшают холодный пуск при −20 °C и ниже."),
        SeasonalCheckItem("w3", "Зимняя резина и давление", "Глубина протектора ≥ 4 мм. Проверяйте давление на холодных шинах — на морозе оно падает на 0.1–0.2 атм."),
        SeasonalCheckItem("w4", "Незамерзайка и зимние щётки", "Залейте жидкость до −25/−30 °C и прогоните форсунки, чтобы в трубках не осталось летней воды."),
        SeasonalCheckItem("w5", "Уплотнители дверей и замки", "Обработайте резиновые уплотнители силиконовой смазкой после мойки, чтобы двери не примерзали."),
        SeasonalCheckItem("w6", "Масло и антифриз", "Убедитесь, что вязкость масла подходит для зимы (5W-30 / 5W-40 / 0W-30), а уровень антифриза между MIN и MAX.")
    )
    AppSeason.SPRING -> listOf(
        SeasonalCheckItem("sp1", "Сезонная переобувка", "Меняйте резину на летнюю, когда среднесуточная температура стабильно держится выше +7 °C. Сделайте балансировку."),
        SeasonalCheckItem("sp2", "Мойка днища и колёсных арок", "Смойте зимние реагенты с подвески, тормозных трубок и порогов — это главная профилактика коррозии."),
        SeasonalCheckItem("sp3", "Подвеска и тормозная система", "Проверьте пыльники ШРУС, стойки стабилизатора, амортизаторы и остаток тормозных колодок после зимних ям."),
        SeasonalCheckItem("sp4", "Салонный и воздушный фильтры", "Замените салонный фильтр после зимы, чтобы не запотевали стёкла и кондиционер дул без запаха.")
    )
    AppSeason.SUMMER -> listOf(
        SeasonalCheckItem("su1", "Система охлаждения и радиаторы", "Проверьте уровень антифриза на холодном моторе и чистоту сот радиатора от пуха и пыли."),
        SeasonalCheckItem("su2", "Кондиционер", "Оцените скорость охлаждения салона; при слабом холоде проверьте давление фреона и состояние салонного фильтра."),
        SeasonalCheckItem("su3", "Шины и запаска перед трассой", "Выставьте давление по табличке на стойке двери, проверьте запаску/докатку, домкрат и баллонный ключ."),
        SeasonalCheckItem("su4", "Тормозная жидкость", "Меняется раз в 2 года — старая жидкость набирает влагу и может закипеть при активном торможении в жару.")
    )
    AppSeason.AUTUMN -> listOf(
        SeasonalCheckItem("au1", "Щётки стеклоочистителя и омыватель", "Поставьте свежие щётки до затяжных дождей и постепенно переходите на незамерзайку до первых ночных заморозков."),
        SeasonalCheckItem("au2", "Свет фар и обогревы", "Проверьте ближний/дальний свет, противотуманки, стоп-сигналы, обогрев заднего стекла и зеркал."),
        SeasonalCheckItem("au3", "Оценка зимней резины заранее", "Осмотрите шипы/протектор зимних шин (минимум 4 мм) и запишитесь на шиномонтаж до первого гололёда."),
        SeasonalCheckItem("au4", "Проверка АКБ до холодов", "Нагрузочной вилкой или мультиметром проверьте батарею — если ей больше 4–5 лет, лучше выявить слабость осенью.")
    )
}

@Composable
fun LiveSeasonMileageCard(
    mileage: Int,
    season: AppSeason = currentSeasonForMonth(),
    weather: Weather? = null,
    onUpdateMileageClick: () -> Unit,
    onSeasonChecklistClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "seasonFx")
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (season == AppSeason.AUTUMN) 2200 else 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "seasonProgress"
    )

    val padded = mileage.coerceIn(0, 999999).toString().padStart(6, '0')
    val firstNonZero = padded.indexOfFirst { it != '0' }.let { if (it == -1) 5 else it }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onUpdateMileageClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (weather == null) {
                        Modifier.background(
                            Brush.linearGradient(
                                colors = listOf(season.gradientStart, season.gradientMid, season.gradientEnd)
                            )
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            if (weather != null) {
                WeatherAtmosphereBackdrop(
                    condition = weather.condition,
                    isDay = weather.isDay,
                    windKph = weather.windKph,
                    modifier = Modifier.matchParentSize()
                )
            } else {
            // Subtle native Canvas seasonal atmosphere (zero external assets, 60fps)
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                when (season) {
                    AppSeason.WINTER -> {
                        val seeds = listOf(
                            Triple(0.08f, 0.0f, 3.2f),
                            Triple(0.22f, 0.35f, 2.2f),
                            Triple(0.38f, 0.15f, 3.6f),
                            Triple(0.55f, 0.65f, 2.6f),
                            Triple(0.72f, 0.25f, 3.0f),
                            Triple(0.86f, 0.50f, 2.4f),
                            Triple(0.94f, 0.80f, 2.0f)
                        )
                        seeds.forEach { (xFrac, phase, radius) ->
                            val yFrac = (progress + phase) % 1f
                            val drift = sin((yFrac * 6.28f) + xFrac * 10f) * 10f
                            val alpha = when {
                                yFrac < 0.15f -> yFrac / 0.15f
                                yFrac > 0.85f -> (1f - yFrac) / 0.15f
                                else -> 1f
                            } * 0.62f
                            drawCircle(
                                color = Color(0xFFE0F2FE).copy(alpha = alpha),
                                radius = radius,
                                center = Offset(w * xFrac + drift, h * yFrac)
                            )
                        }
                    }
                    AppSeason.AUTUMN -> {
                        val drops = listOf(0.14f to 0.0f, 0.32f to 0.35f, 0.52f to 0.15f, 0.70f to 0.6f, 0.86f to 0.25f)
                        drops.forEach { (xFrac, phase) ->
                            val yFrac = (progress + phase) % 1f
                            val alpha = (1f - kotlin.math.abs(yFrac - 0.5f) * 1.8f).coerceIn(0f, 0.45f)
                            val start = Offset(w * xFrac, h * yFrac)
                            val end = Offset(start.x - 6f, start.y + 18f)
                            drawLine(
                                color = Color(0xFFBAE6FD).copy(alpha = alpha),
                                start = start,
                                end = end,
                                strokeWidth = 2f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    AppSeason.SPRING -> {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0x3834D399), Color.Transparent),
                                center = Offset(w * 0.88f, h * 0.15f),
                                radius = w * 0.45f
                            ),
                            radius = w * 0.45f,
                            center = Offset(w * 0.88f, h * 0.15f)
                        )
                    }
                    AppSeason.SUMMER -> {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0x3DFBBF24), Color.Transparent),
                                center = Offset(w * 0.88f, h * 0.15f),
                                radius = w * 0.48f
                            ),
                            radius = w * 0.48f,
                            center = Offset(w * 0.88f, h * 0.15f)
                        )
                    }
                }
            }
            }

            Column(modifier = Modifier.padding(22.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Текущий пробег",
                        fontSize = 13.sp,
                        color = Color(0xFFBAC7D5)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(season.chipBg)
                            .border(1.dp, season.chipBorder, RoundedCornerShape(999.dp))
                            .clickable { onSeasonChecklistClick() }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = season.chipLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = season.chipText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    val odoText = buildAnnotatedString {
                        for (i in 0 until 6) {
                            if (i == 3) append(" ")
                            val isLead = i < firstNonZero
                            withStyle(
                                SpanStyle(
                                    color = if (isLead) Color.White.copy(alpha = 0.25f) else SurfaceWhite,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 36.sp,
                                    letterSpacing = 2.sp
                                )
                            ) {
                                append(padded[i])
                            }
                        }
                    }
                    Text(text = odoText)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "км",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFBAC7D5),
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Subtle decorative instrument ticks
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    for (i in 0 until 25) {
                        Box(
                            modifier = Modifier
                                .width(1.5.dp)
                                .height(if (i % 4 == 0) 8.dp else 4.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(Color.White.copy(alpha = 0.25f))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Обновить",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = SurfaceWhite
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.NorthEast,
                        contentDescription = null,
                        tint = SurfaceWhite,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

fun orderChecklistItems(
    items: List<SeasonalCheckItem>,
    weather: Weather?,
    checkedIds: Set<String> = emptySet()
): List<SeasonalCheckItem> {
    val (checked, unchecked) = items.partition { it.id in checkedIds }
    if (weather == null) return unchecked + checked
    val (uncheckedRelevant, uncheckedOther) = unchecked.partition { relevanceLabel(it.id, weather) != null }
    val (checkedRelevant, checkedOther) = checked.partition { relevanceLabel(it.id, weather) != null }
    return uncheckedRelevant + uncheckedOther + checkedRelevant + checkedOther
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeasonalChecklistSheet(
    season: AppSeason,
    weather: Weather? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val items = remember(season) { seasonalChecklistFor(season) }
    val checkedIds by ServiceBookRepository.checkedChecklistIds.collectAsState()
    val orderedItems = remember { orderChecklistItems(items, weather, checkedIds) }
    val doneCount = items.count { it.id in checkedIds }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = season.sheetTitle,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "$doneCount / ${items.size}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = season.sheetSubtitle,
                fontSize = 13.sp,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(16.dp))

            orderedItems.forEach { item ->
                val isChecked = item.id in checkedIds
                val relLabel = relevanceLabel(item.id, weather)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(BackgroundLight)
                        .clickable { ServiceBookRepository.toggleChecklistItem(item.id) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isChecked) NavyPrimary else SurfaceWhite)
                            .border(
                                width = 1.5.dp,
                                color = if (isChecked) NavyPrimary else Color(0xFFCBD5E1),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isChecked) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = SurfaceWhite,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        if (relLabel != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(OrangeLight)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = relLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OrangeAccent
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.detail,
                            fontSize = 12.sp,
                            color = TextSecondary,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            SecondaryButton(text = "Закрыть", onClick = onDismiss)
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

internal data class GuideTopic(
    val id: String,
    val chipLabel: String,
    val title: String,
    val warning: String? = null,
    val steps: List<String>
)

internal val DRIVER_GUIDE_TOPICS = listOf(
    GuideTopic(
        id = "jumpstart",
        chipLabel = "Прикурить авто",
        title = "Как безопасно «прикурить» автомобиль",
        warning = "Никогда не цепляйте чёрный провод на клемму «−» севшего АКБ и не заводите севшее авто при работающем моторе донора — скачок напряжения может сжечь ЭБУ.",
        steps = listOf(
            "1. Поставьте оба авто рядом (кузова не должны касаться). Заглушите оба двигателя, выключите фары, печку, обогревы и магнитолу.",
            "2. Красный провод (+): сначала подключите к клемме «+» севшего аккумулятора, затем к «+» аккумулятора донора.",
            "3. Чёрный провод (−): подключите к клемме «−» донора, а второй конец — на неокрашенный металл двигателя/кузова (массу) севшего авто подальше от АКБ.",
            "4. Заведите автомобиль-донор и дайте ему поработать 3–5 минут на ~1500 об/мин, чтобы слегка зарядить севшую батарею.",
            "5. Заглушите донор (ключ выключен!) и попробуйте завести севшее авто. Крутите стартер не дольше 5–7 секунд.",
            "6. Снимайте провода строго в обратном порядке: чёрный с массы → чёрный с донора → красный с донора → красный с ожившего авто."
        )
    ),
    GuideTopic(
        id = "lamps",
        chipLabel = "Лампочки приборки",
        title = "Что означают лампочки на приборной панели",
        warning = "Главное правило: КРАСНЫЙ значок — ехать нельзя (остановитесь и заглушите мотор). ЖЁЛТЫЙ — предупреждение, можно аккуратно доехать до сервиса.",
        steps = listOf(
            "Красная маслёнка (давление масла): немедленно остановитесь и заглушите двигатель! Езда без давления масла за 1–2 минуты уничтожит мотор. Проверьте уровень щупом.",
            "Красный градусник (перегрев): остановитесь, включите печку на максимум, не открывайте бачок антифриза на горячую.",
            "Красный аккумулятор: нет зарядки от генератора (обрыв ремня или отказ генератора). Выключите лишние потребители, на одном АКБ можно проехать ограниченное расстояние.",
            "Красный восклицательный знак (!): включён ручник ИЛИ критически низкий уровень тормозной жидкости. Если ручник опущен — ехать опасно!",
            "Жёлтый Check Engine: ошибка по двигателю/датчикам. Если горит ровно и мотор не троит — езжайте на диагностику; если мигает — пропуски зажигания, лучше остановиться.",
            "Жёлтые ABS / ESP: электронные помощники отключены, обычные тормоза работают, но тормозной путь на скользком покрытии увеличится."
        )
    ),
    GuideTopic(
        id = "frost",
        chipLabel = "Запуск в мороз",
        title = "Как завести машину в сильный мороз (−25 °C и ниже)",
        steps = listOf(
            "1. Перед запуском выключите печку, фары, подогревы и регистратор — вся энергия АКБ должна идти на стартер.",
            "2. На механике обязательно выжмите сцепление до пола — стартеру не придётся проворачивать загустевшее масло в коробке.",
            "3. Включите зажигание на 3–5 секунд, чтобы бензонасос накачал давление в рампу (на дизеле дождитесь погасания спирали свечей накала).",
            "4. Крутите стартер не дольше 5–7 секунд. Если мотор не схватил — сделайте паузу 30–60 секунд, чтобы не перегреть стартер и не залить свечи.",
            "5. После запуска дайте мотору поработать 3–5 минут на холостых и первые 2–3 км двигайтесь плавно без высоких оборотов."
        )
    ),
    GuideTopic(
        id = "overheat",
        chipLabel = "Перегрев мотора",
        title = "Что делать при перегреве двигателя",
        warning = "НИКОГДА не открывайте крышку расширительного бачка или радиатора на горячем моторе — кипящий антифриз под давлением вырвется фонтаном!",
        steps = listOf(
            "1. Сразу выключите кондиционер и включите печку на максимальную температуру и максимальный обдув (радиатор печки заберёт часть тепла у двигателя).",
            "2. Съезжайте на обочину, включите аварийку. Если стрелка в красной зоне или идёт пар — немедленно заглушите двигатель.",
            "3. Дайте мотору остыть минимум 20–30 минут. Только после этого аккуратно проверьте уровень антифриза и наличие течей под машиной.",
            "4. Если уровень пустой и видно течь — вызывайте эвакуатор. При незначительной нехватке можно временно долить дистиллированную воду до сервиса."
        )
    ),
    GuideTopic(
        id = "wheel",
        chipLabel = "Замена колеса",
        title = "Безопасная замена колеса / запаски",
        steps = listOf(
            "1. Остановитесь на ровной твёрдой поверхности, включите аварийку, поставьте знак аварийной остановки, ручник и 1-ю передачу (или P на АКПП).",
            "2. Подложите противооткатные упоры (или камни) под колесо по диагонали от пробитого.",
            "3. Пока машина стоит на земле, сорвите болты/гайки на пол-оборота против часовой стрелки.",
            "4. Установите домкрат строго в штатное место на пороге, поднимите авто так, чтобы колесо оторвалось на 3–5 см, и открутите болты.",
            "5. Поставьте запаску, наживите болты, опустите авто и затяните болты крест-накрест. Через 50–100 км проверьте затяжку ещё раз."
        )
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverGuideSheet(
    onDismiss: () -> Unit,
    initialTopicId: String? = null,
    weather: Weather? = null,
    onOpenChecklistItem: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTopicId by remember {
        mutableStateOf(
            initialTopicId?.takeIf { id -> DRIVER_GUIDE_TOPICS.any { it.id == id } }
                ?: DRIVER_GUIDE_TOPICS.first().id
        )
    }
    val topic = DRIVER_GUIDE_TOPICS.firstOrNull { it.id == selectedTopicId } ?: DRIVER_GUIDE_TOPICS.first()
    val topicRelevance = relevanceLabel(topic.id, weather)
    val currentSeasonItems = remember(weather) {
        seasonalChecklistFor(effectiveSeason(ServiceBookRepository.clock(), weather))
    }
    val linkedChecklistItem = remember(topic.id, currentSeasonItems) {
        val targetId = GUIDE_TO_CHECKLIST_ITEM[topic.id]
        if (targetId != null) currentSeasonItems.firstOrNull { it.id == targetId } else null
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Text(
                text = "Шпаргалка водителя",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Пошаговые офлайн-подсказки для частых ситуаций на дороге",
                fontSize = 13.sp,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(14.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DRIVER_GUIDE_TOPICS) { item ->
                    val isSelected = item.id == selectedTopicId
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSelected) NavyPrimary else ChipUnselected)
                            .clickable { selectedTopicId = item.id }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = item.chipLabel,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) SurfaceWhite else TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = topic.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )

            if (topicRelevance != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(OrangeLight)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = topicRelevance,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OrangeAccent
                    )
                }
            }

            if (linkedChecklistItem != null && onOpenChecklistItem != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BackgroundLight)
                        .clickable { onOpenChecklistItem(linkedChecklistItem.id) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Связано с чек-листом",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextSecondary
                        )
                        Text(
                            text = linkedChecklistItem.title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NavyPrimary
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.NorthEast,
                        contentDescription = null,
                        tint = NavyPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (topic.warning != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(RedLight)
                        .padding(12.dp)
                ) {
                    Text(
                        text = topic.warning,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RedDanger,
                        lineHeight = 17.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            topic.steps.forEach { step ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BackgroundLight)
                        .padding(12.dp)
                ) {
                    Text(
                        text = step,
                        fontSize = 13.sp,
                        color = TextPrimary,
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            SecondaryButton(text = "Закрыть", onClick = onDismiss)
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

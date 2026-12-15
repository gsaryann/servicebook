package com.servicebook.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Speed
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicebook.data.ServiceBookRepository
import com.servicebook.model.ServiceRecord
import com.servicebook.ui.components.CustomInputField
import com.servicebook.ui.components.MultilineInputField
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
import com.servicebook.ui.theme.SurfaceWhite
import com.servicebook.ui.theme.TextPrimary
import com.servicebook.ui.theme.TextSecondary
import com.servicebook.util.ImageUtils
import com.servicebook.util.UniversalImageView
import com.servicebook.util.ValidationUtils
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class WorkTemplate(
    val title: String,
    val subtitle: String,
    val category: String,
    val icon: ImageVector,
    val defaultDrawable: String
)

val defaultTemplates = listOf(
    WorkTemplate("Замена масла", "Моторное масло и масляный фильтр", "Масло", Icons.Default.FormatColorFill, "receipt_oil"),
    WorkTemplate("Фильтры", "Воздушный, салонный или топливный", "Фильтры", Icons.Default.FilterAlt, "receipt_oil"),
    WorkTemplate("Тормозные колодки", "Передние или задние", "Тормоза", Icons.Default.Speed, "receipt_brakes"),
    WorkTemplate("Жидкости и антифриз", "Антифриз, тормозная жидкость, ГУР", "Жидкости", Icons.Default.Opacity, "receipt_oil"),
    WorkTemplate("Шины и колёса", "Шиномонтаж, сезонная замена", "Шины", Icons.Default.DirectionsCar, "receipt_tires"),
    WorkTemplate("Другая работа", "Своя запись обслуживания", "Другое", Icons.Default.Add, "receipt_oil")
)

internal fun composeRecordSelection(
    selectedIndices: Set<Int>,
    customTitle: String,
    customWorks: List<String> = emptyList()
): Pair<String, String> {
    val customIndex = defaultTemplates.lastIndex
    val sorted = selectedIndices.filter { it in defaultTemplates.indices }.sorted()
    val allCustom = buildList<String> {
        customWorks.map { it.trim() }.filter { it.isNotEmpty() }.forEach { item ->
            if (none { it.equals(item, ignoreCase = true) }) add(item)
        }
        val pending = customTitle.trim()
        if (pending.isNotEmpty() && none { it.equals(pending, ignoreCase = true) }) {
            add(pending)
        }
    }
    if (sorted.isEmpty()) {
        return defaultTemplates.first().category to defaultTemplates.first().title
    }
    val names = buildList {
        sorted.forEach { idx ->
            if (idx == customIndex) {
                addAll(allCustom)
            } else {
                add(defaultTemplates[idx].title)
            }
        }
    }
    if (names.isEmpty()) {
        val chosen = defaultTemplates[sorted.first()]
        return chosen.category to chosen.title
    }
    if (names.size == 1) {
        val onlyIdx = sorted.first()
        val cat = if (onlyIdx == customIndex) "Другое" else defaultTemplates[onlyIdx].category
        return cat to names.first()
    }
    return "ТО" to "Комплексное ТО: ${names.joinToString(", ")}"
}

@Composable
fun StepProgressBar(step: Int) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (i in 1..3) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (i <= step) OrangeAccent else Color(0xFFD1D5DB))
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "ШАГ $step ИЗ 3",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = OrangeAccent,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun AddRecordStep1Screen(
    onNext: (category: String, title: String) -> Unit,
    onCancel: () -> Unit
) {
    val car by ServiceBookRepository.car.collectAsState()
    val customIndex = defaultTemplates.lastIndex
    var selectedIndices by remember { mutableStateOf(setOf(0)) }
    var customTitle by remember { mutableStateOf("") }
    var customWorks by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedQuickTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var touchedCustomTitle by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(bottom = 20.dp)
    ) {
        TopBarHeader(
            title = "Новая запись",
            showBack = false,
            actionText = "Отмена",
            onActionClick = onCancel
        )

        StepProgressBar(step = 1)

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Что делали?",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${car.brand} ${car.model} · можно выбрать сразу несколько работ",
                fontSize = 14.sp,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(20.dp))

            defaultTemplates.forEachIndexed { index, template ->
                val isSelected = index in selectedIndices
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) OrangeAccent else Color.Transparent,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable {
                            selectedIndices = if (isSelected) {
                                selectedIndices - index
                            } else {
                                selectedIndices + index
                            }
                        },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) OrangeLight else SurfaceWhite
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) SurfaceWhite else Color(0xFFF3F5F8)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = template.icon,
                                contentDescription = null,
                                tint = if (isSelected) OrangeAccent else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = template.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) OrangeAccent else TextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = template.subtitle,
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) OrangeAccent else Color.Transparent)
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSelected) OrangeAccent else Color(0xFFCBD5E1),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = SurfaceWhite,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (customIndex in selectedIndices) {
                val quickTags = listOf(
                    "Свечи зажигания",
                    "Аккумулятор",
                    "Ремень ГРМ",
                    "Диагностика",
                    "Развал-схождение"
                )
                val addPendingCustomWork: () -> Unit = {
                    val trimmed = customTitle.trim()
                    if (ValidationUtils.isMeaningfulText(trimmed)) {
                        if (customWorks.none { it.equals(trimmed, ignoreCase = true) } &&
                            selectedQuickTags.none { it.equals(trimmed, ignoreCase = true) }
                        ) {
                            customWorks = customWorks + trimmed
                        }
                        customTitle = ""
                        touchedCustomTitle = false
                    } else {
                        touchedCustomTitle = true
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        CustomInputField(
                            label = "Своя работа",
                            value = customTitle,
                            maxLength = 60,
                            placeholder = "Например: Лампа ближнего света",
                            isError = touchedCustomTitle &&
                                customWorks.isEmpty() &&
                                selectedQuickTags.isEmpty() &&
                                !ValidationUtils.isMeaningfulText(customTitle),
                            errorMessage = "Укажите работу или выберите тег ниже",
                            onValueChange = {
                                customTitle = it
                                touchedCustomTitle = true
                            }
                        )
                    }
                    val canAddChip = ValidationUtils.isMeaningfulText(customTitle)
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (canAddChip) NavyPrimary else NavyPrimary.copy(alpha = 0.35f))
                            .clickable(enabled = canAddChip) { addPendingCustomWork() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Добавить работу",
                            tint = SurfaceWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                if (customWorks.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        customWorks.forEach { work ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(NavyPrimary)
                                    .clickable { customWorks = customWorks.filterNot { it == work } }
                                    .padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = work,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SurfaceWhite
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Убрать",
                                    tint = Color(0xFFCBD5E1),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickTags.forEach { tag ->
                        val isTagSelected = tag in selectedQuickTags
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isTagSelected) OrangeAccent else SurfaceWhite)
                                .border(
                                    width = 1.dp,
                                    color = if (isTagSelected) OrangeAccent else Color(0xFFE0E4EA),
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable {
                                    selectedQuickTags = if (isTagSelected) {
                                        selectedQuickTags - tag
                                    } else {
                                        selectedQuickTags + tag
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (isTagSelected) "✓ $tag" else tag,
                                fontSize = 13.sp,
                                fontWeight = if (isTagSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isTagSelected) Color.White else TextPrimary
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        Box(modifier = Modifier.padding(horizontal = 24.dp)) {
            val allCustomWorks = remember(customWorks, selectedQuickTags) {
                selectedQuickTags.toList() + customWorks
            }
            val hasAnyCustom = allCustomWorks.isNotEmpty() || ValidationUtils.isMeaningfulText(customTitle)
            val isCustomValid = customIndex !in selectedIndices || hasAnyCustom
            val totalCount = (selectedIndices - customIndex).size +
                if (customIndex in selectedIndices) {
                    allCustomWorks.size + if (ValidationUtils.isMeaningfulText(customTitle)) 1 else 0
                } else 0
            val canProceed = selectedIndices.isNotEmpty() && isCustomValid
            val nextLabel = if (totalCount > 1) "Далее · выбрано $totalCount" else "Далее"
            PrimaryButton(
                text = nextLabel,
                enabled = canProceed,
                onClick = {
                    val (finalCategory, finalTitle) = composeRecordSelection(
                        selectedIndices = selectedIndices,
                        customTitle = customTitle,
                        customWorks = allCustomWorks
                    )
                    onNext(finalCategory, finalTitle)
                }
            )
        }
    }
}

internal data class CategoryPlaceholders(
    val titlePlaceholder: String,
    val pricePlaceholder: String,
    val notePlaceholder: String
)

internal fun placeholdersForCategory(category: String): CategoryPlaceholders {
    return when (category.trim().lowercase()) {
        "масло" -> CategoryPlaceholders(
            titlePlaceholder = "Например: Замена масла двигателя",
            pricePlaceholder = "Например: 4500",
            notePlaceholder = "Например: синтетика 5W-40, 3,5 л + фильтр"
        )
        "тормоза" -> CategoryPlaceholders(
            titlePlaceholder = "Например: Замена передних колодок",
            pricePlaceholder = "Например: 6200",
            notePlaceholder = "Например: передние колодки TRW, смазка направляющих"
        )
        "шины" -> CategoryPlaceholders(
            titlePlaceholder = "Например: Сезонный шиномонтаж",
            pricePlaceholder = "Например: 2800",
            notePlaceholder = "Например: R16, балансировка 4 колёс, давление 2.2 атм"
        )
        "фильтры" -> CategoryPlaceholders(
            titlePlaceholder = "Например: Замена воздушного и салонного фильтра",
            pricePlaceholder = "Например: 1800",
            notePlaceholder = "Например: угольный салонный + воздушный Mann"
        )
        "жидкости" -> CategoryPlaceholders(
            titlePlaceholder = "Например: Замена антифриза G12+",
            pricePlaceholder = "Например: 3200",
            notePlaceholder = "Например: полная замена 6 л, промывка системы"
        )
        "то" -> CategoryPlaceholders(
            titlePlaceholder = "Например: Плановое ТО 70 000 км",
            pricePlaceholder = "Например: 12500",
            notePlaceholder = "Например: масло 5W-40, фильтры, проверка подвески"
        )
        else -> CategoryPlaceholders(
            titlePlaceholder = "Например: Замена свечей зажигания",
            pricePlaceholder = "Например: 3500",
            notePlaceholder = "Например: артикулы деталей, сервис или гарантия"
        )
    }
}

private fun pluralizeReminderWord(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..19 -> "напоминаний"
        mod10 == 1 -> "напоминание"
        mod10 in 2..4 -> "напоминания"
        else -> "напоминаний"
    }
}

@Composable
fun AddRecordStep2Screen(
    category: String,
    title: String,
    onNext: (
        date: String,
        mileage: Int,
        price: Int,
        note: String,
        finalCategory: String,
        finalTitle: String,
        extraReminderIds: Set<String>
    ) -> Unit,
    onBack: () -> Unit,
    onCancel: () -> Unit
) {
    val car by ServiceBookRepository.car.collectAsState()
    val reminders by ServiceBookRepository.reminders.collectAsState()
    val todayFormatted = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    }
    val placeholders = remember(category) { placeholdersForCategory(category) }
    var date by remember { mutableStateOf(todayFormatted) }
    var mileageText by remember { mutableStateOf(if (car.mileage > 0) car.mileage.toString() else "") }
    var priceText by remember { mutableStateOf("") }
    var touchedPrice by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var extraAccordionExpanded by remember { mutableStateOf(false) }
    var selectedExtraReminderIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val extraDueReminders = remember(reminders, title, category) {
        reminders.filter { rem ->
            val daysUntil = ValidationUtils.daysUntilDate(rem.targetDate)
            val isDueOrSoon = rem.isOverdue || rem.remainingKm <= 1000 || (daysUntil != null && daysUntil <= 14L)
            isDueOrSoon && !ServiceBookRepository.reminderMatchesRecord(rem.title, title, category)
        }.sortedWith(
            compareByDescending<com.servicebook.model.MaintenanceReminder> { it.isOverdue || it.remainingKm <= 0 }
                .thenBy { it.remainingKm }
        )
    }
    val selectedExtraReminders = remember(extraDueReminders, selectedExtraReminderIds) {
        extraDueReminders.filter { it.id in selectedExtraReminderIds }
    }
    val displayTitle = remember(title, selectedExtraReminders) {
        if (selectedExtraReminders.isEmpty()) {
            title
        } else {
            val extraNames = selectedExtraReminders.joinToString(", ") { it.title }
            if (title.startsWith("Комплексное ТО:")) "$title, $extraNames"
            else "Комплексное ТО: $title, $extraNames"
        }
    }
    val finalCategory = if (selectedExtraReminders.isNotEmpty()) "ТО" else category

    val minYear = car.year.takeIf { it >= ValidationUtils.MIN_CAR_YEAR } ?: ValidationUtils.MIN_CAR_YEAR
    val isDateValid = ValidationUtils.isValidPastOrTodayDate(date, minYear = minYear)
    val mileageInt = mileageText.toIntOrNull() ?: 0
    val isMileageValid = ValidationUtils.isValidMileage(mileageInt)
    val priceInt = priceText.toIntOrNull() ?: -1
    val isPriceValid = ValidationUtils.isValidPrice(priceInt)

    val isFormValid = isDateValid && isMileageValid && isPriceValid

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(bottom = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        TopBarHeader(
            title = "Новая запись",
            showBack = true,
            onBackClick = onBack,
            actionText = "Отмена",
            onActionClick = onCancel
        )

        StepProgressBar(step = 2)

        Spacer(modifier = Modifier.height(16.dp))

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(
                text = "Детали работы",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = displayTitle,
                fontSize = 15.sp,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(24.dp))

            CustomInputField(
                label = "Дата проведения *",
                value = date,
                placeholder = "ДД.ММ.ГГГГ",
                isError = !isDateValid,
                errorMessage = "Корректная дата от $minYear г. и не в будущем",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                onValueChange = { date = ValidationUtils.formatDateInput(it) }
            )
            Spacer(modifier = Modifier.height(14.dp))

            CustomInputField(
                label = "Пробег на момент ТО *",
                value = mileageText,
                placeholder = "Например: ${if (car.mileage > 0) car.mileage else 50000}",
                onlyDigits = true,
                maxLength = 7,
                suffixText = "км",
                isError = !isMileageValid,
                errorMessage = "Укажите пробег от 1 до 2 000 000 км",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                onValueChange = { mileageText = it }
            )
            Spacer(modifier = Modifier.height(14.dp))

            CustomInputField(
                label = "Стоимость работы и запчастей *",
                value = priceText,
                placeholder = placeholders.pricePlaceholder,
                onlyDigits = true,
                maxLength = 8,
                suffixText = "₽",
                isError = touchedPrice && !isPriceValid,
                errorMessage = "Укажите сумму от 0 до 10 000 000 ₽",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                onValueChange = {
                    priceText = it
                    touchedPrice = true
                }
            )
            Spacer(modifier = Modifier.height(14.dp))

            MultilineInputField(
                label = "Заметка (необязательно)",
                value = note,
                maxLength = 300,
                boxHeight = 96.dp,
                placeholder = placeholders.notePlaceholder,
                onValueChange = { note = it }
            )

            if (extraDueReminders.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { extraAccordionExpanded = !extraAccordionExpanded }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Ещё ${extraDueReminders.size} ${pluralizeReminderWord(extraDueReminders.size)} к этому пробегу",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (selectedExtraReminders.isEmpty()) {
                                        "Нажмите, чтобы добавить к визиту"
                                    } else {
                                        "Добавлено: ${selectedExtraReminders.joinToString(", ") { it.title }}"
                                    },
                                    fontSize = 12.sp,
                                    color = if (selectedExtraReminders.isEmpty()) TextSecondary else OrangeAccent,
                                    fontWeight = if (selectedExtraReminders.isEmpty()) FontWeight.Normal else FontWeight.Medium
                                )
                            }
                            Icon(
                                imageVector = if (extraAccordionExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = TextSecondary
                            )
                        }

                        AnimatedVisibility(visible = extraAccordionExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                extraDueReminders.forEach { rem ->
                                    val isChecked = rem.id in selectedExtraReminderIds
                                    val isOverdue = rem.isOverdue || rem.remainingKm <= 0
                                    val metaText = when {
                                        rem.remainingKm < 0 -> "просрочено на ${formatMileage(-rem.remainingKm)} км"
                                        rem.overdueDays > 0 -> "просрочено на ${rem.overdueDays} дн."
                                        rem.remainingKm == 0 -> "пора на обслуживание"
                                        else -> "через ${formatMileage(rem.remainingKm)} км"
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(BackgroundLight)
                                            .clickable {
                                                selectedExtraReminderIds = if (isChecked) {
                                                    selectedExtraReminderIds - rem.id
                                                } else {
                                                    selectedExtraReminderIds + rem.id
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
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
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = rem.title,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary
                                            )
                                            Text(
                                                text = metaText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isOverdue) RedDanger else OrangeAccent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            PrimaryButton(
                text = if (selectedExtraReminders.isEmpty()) {
                    "Далее — добавить чек"
                } else {
                    "Далее · выбрано ${1 + selectedExtraReminders.size}"
                },
                enabled = isFormValid,
                onClick = {
                    onNext(
                        date,
                        mileageInt,
                        priceInt,
                        note,
                        finalCategory,
                        displayTitle,
                        selectedExtraReminderIds
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRecordStep3Screen(
    category: String,
    title: String,
    date: String,
    mileage: Int,
    price: Int,
    note: String,
    extraReminderIds: Set<String> = emptySet(),
    onSaved: () -> Unit,
    onBack: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var hasPhoto by remember { mutableStateOf(false) }
    var photoFileName by remember { mutableStateOf("") }
    var photoFileSize by remember { mutableStateOf("") }
    var photoFilePath by remember { mutableStateOf<String?>(null) }
    val chosenDrawableName = remember {
        when (category) {
            "Тормоза" -> "receipt_brakes"
            "Шины" -> "receipt_tires"
            else -> "receipt_oil"
        }
    }

    var showSourceSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Camera Launcher
    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            val (path, size) = ImageUtils.saveBitmapToFile(context, bitmap, "receipt")
            photoFilePath = path
            photoFileSize = size
            photoFileName = File(path).name
            hasPhoto = true
            showSourceSheet = false
        }
    }

    // Gallery Picker Launcher
    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val res = ImageUtils.saveUriToFile(context, uri, "receipt")
            if (res != null) {
                photoFilePath = res.first
                photoFileSize = res.second
                photoFileName = File(res.first).name
                hasPhoto = true
                showSourceSheet = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(bottom = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        TopBarHeader(
            title = "Новая запись",
            showBack = true,
            onBackClick = onBack,
            actionText = "Отмена",
            onActionClick = onCancel
        )

        StepProgressBar(step = 3)

        Spacer(modifier = Modifier.height(16.dp))

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(
                text = "Сохраните чек",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Сделайте снимок на камеру или выберите из галереи.",
                fontSize = 15.sp,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(20.dp))

            // PHOTO PREVIEW
            if (hasPhoto) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(6.dp, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                ) {
                    UniversalImageView(
                        filePath = photoFilePath,
                        drawableName = chosenDrawableName,
                        contentDescription = "Чек",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = photoFileName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = "Прикреплён · $photoFileSize",
                    fontSize = 13.sp,
                    color = GreenSuccess
                )

                Spacer(modifier = Modifier.height(18.dp))

                SecondaryButton(
                    text = "Переснять или выбрать другое фото",
                    onClick = { showSourceSheet = true }
                )
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showSourceSheet = true },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, OrangeAccent.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(OrangeLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = OrangeAccent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Прикрепить фото чека или заказ-наряда",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Снять на камеру или загрузить из галереи",
                            fontSize = 13.sp,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            PrimaryButton(
                text = "Сохранить запись",
                onClick = {
                    val record = ServiceRecord(
                        title = title,
                        category = category,
                        date = date,
                        mileage = mileage,
                        price = price,
                        note = note,
                        receiptFileName = if (hasPhoto) photoFileName else "",
                        receiptFileSize = if (hasPhoto) photoFileSize else "",
                        receiptDrawableName = chosenDrawableName,
                        receiptFilePath = photoFilePath
                    )
                    ServiceBookRepository.addRecord(record, extraReminderIds)
                    onSaved()
                }
            )

            if (!hasPhoto) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Сохранить без фото чека",
                    fontSize = 14.sp,
                    color = TextSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val record = ServiceRecord(
                                title = title,
                                category = category,
                                date = date,
                                mileage = mileage,
                                price = price,
                                note = note,
                                receiptFileName = "",
                                receiptDrawableName = ""
                            )
                            ServiceBookRepository.addRecord(record, extraReminderIds)
                            onSaved()
                        }
                        .padding(8.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (showSourceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSourceSheet = false },
            sheetState = sheetState,
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(24.dp)
            ) {
                Text(
                    text = "Добавить фото",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Сделайте реальный снимок чека или выберите файл",
                    fontSize = 14.sp,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(24.dp))

                PrimaryButton(
                    text = "Сделать снимок на камеру",
                    onClick = {
                        takePhotoLauncher.launch(null)
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                SecondaryButton(
                    text = "Выбрать фото из галереи",
                    onClick = {
                        pickImageLauncher.launch("image/*")
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                SecondaryButton(
                    text = "Отмена",
                    onClick = { showSourceSheet = false }
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}


@Composable
fun RecordSuccessScreen(
    title: String = "Замена масла",
    onOpenHistory: () -> Unit,
    onGoToMain: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(GreenLight),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = GreenSuccess,
                modifier = Modifier.size(44.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Запись добавлена!",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Работа «$title» успешно сохранена в сервисную книжку и документы автомобиля.",
            fontSize = 15.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp
        )

        Spacer(modifier = Modifier.height(36.dp))

        PrimaryButton(
            text = "Перейти к истории",
            onClick = onOpenHistory
        )

        Spacer(modifier = Modifier.height(12.dp))

        SecondaryButton(
            text = "На главную",
            onClick = onGoToMain
        )
    }
}

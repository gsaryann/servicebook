package com.servicebook.ui.screens

import androidx.compose.foundation.Image
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicebook.data.ServiceBookRepository
import com.servicebook.ui.components.CustomInputField
import com.servicebook.ui.components.MultilineInputField
import com.servicebook.ui.components.PrimaryButton
import com.servicebook.ui.components.SecondaryButton
import com.servicebook.ui.components.TopBarHeader
import com.servicebook.ui.theme.BackgroundLight
import com.servicebook.ui.theme.ChipUnselected
import com.servicebook.ui.theme.GreenSuccess
import com.servicebook.ui.theme.NavyCard
import com.servicebook.ui.theme.NavyPrimary
import com.servicebook.ui.theme.RedDanger
import com.servicebook.ui.theme.RedLight
import com.servicebook.ui.theme.SurfaceWhite
import com.servicebook.ui.theme.TextPrimary
import com.servicebook.ui.theme.TextSecondary
import com.servicebook.ui.theme.TextTertiary

import com.servicebook.util.UniversalImageView

val categoriesList = listOf("Все", "Масло", "Тормоза", "Шины", "Другое")

private data class CategoryVisual(
    val icon: ImageVector,
    val containerColor: Color,
    val iconTint: Color
)

private fun categoryVisualFor(category: String): CategoryVisual {
    return when (category.trim().lowercase()) {
        "масло" -> CategoryVisual(
            icon = Icons.Default.WaterDrop,
            containerColor = Color(0xFFFEF3C7),
            iconTint = Color(0xFFD97706)
        )
        "тормоза" -> CategoryVisual(
            icon = Icons.Default.Speed,
            containerColor = Color(0xFFFFEEEE),
            iconTint = Color(0xFFD32F2F)
        )
        "шины" -> CategoryVisual(
            icon = Icons.Default.DirectionsCar,
            containerColor = Color(0xFFE9F0F8),
            iconTint = Color(0xFF1E3A68)
        )
        else -> CategoryVisual(
            icon = Icons.Default.Build,
            containerColor = Color(0xFFF0F2F5),
            iconTint = Color(0xFF4B5563)
        )
    }
}

@Composable
fun HistoryScreen(
    onRecordClick: (String) -> Unit,
    onAddFirstRecord: () -> Unit,
    deletedToastMessage: String? = null
) {
    val car by ServiceBookRepository.car.collectAsState()
    val records by ServiceBookRepository.records.collectAsState()

    var selectedCategory by remember { mutableStateOf("Все") }

    val filteredRecords = if (selectedCategory == "Все") {
        records
    } else {
        records.filter { it.category == selectedCategory }
    }

    val totalCost = filteredRecords.sumOf { it.price.toLong() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Title
        Text(
            text = "История",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (car.brand.isNotBlank()) {
                "${car.brand} ${car.model} · ${records.size} ${if (records.size == 1) "работа" else "работ"}"
            } else {
                "${records.size} ${if (records.size == 1) "работа" else "работ"}"
            },
            fontSize = 14.sp,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Category Filter Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categoriesList) { cat ->
                val isSelected = cat == selectedCategory
                val dotColor = if (cat == "Все") null else categoryVisualFor(cat).iconTint
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) NavyPrimary else ChipUnselected)
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (dotColor != null) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) SurfaceWhite else dotColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = cat,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) SurfaceWhite else TextPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (records.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE9EDF2)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = NavyPrimary,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "Пока ни одной записи",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Добавьте первое обслуживание.\nДаже прошлые работы пригодятся\nдля полной истории автомобиля.",
                        fontSize = 14.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    PrimaryButton(
                        text = "+ Добавить первую запись",
                        onClick = onAddFirstRecord
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Это займёт всего три шага",
                        fontSize = 13.sp,
                        color = TextTertiary
                    )
                }
            }
        } else {
            // Spend Banner
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = NavyCard)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Расходы за 2026 год",
                        fontSize = 13.sp,
                        color = Color(0xFFBAC7D5)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val formattedTotal = String.format(java.util.Locale.US, "%,d", totalCost).replace(",", " ")
                    Text(
                        text = "$formattedTotal ₽",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = SurfaceWhite
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (deletedToastMessage != null) {
                Text(
                    text = deletedToastMessage,
                    color = GreenSuccess,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            // Records List
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredRecords) { record ->
                    val visual = categoryVisualFor(record.category)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onRecordClick(record.id) },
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
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(visual.containerColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = visual.icon,
                                    contentDescription = record.category,
                                    tint = visual.iconTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            val parsedTitle = remember(record.title) { parseComplexRecordTitle(record.title) }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = parsedTitle.headline,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    lineHeight = 20.sp
                                )
                                if (parsedTitle.items.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = parsedTitle.items.joinToString(", "),
                                        fontSize = 12.sp,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${record.date} · ${formatMileage(record.mileage)} км",
                                    fontSize = 13.sp,
                                    color = TextSecondary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${formatPrice(record.price)} ₽",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = TextTertiary
                            )
                        }
                    }
                }
            }
        }
    }
}

internal data class FormattedRecordTitle(
    val headline: String,
    val items: List<String>
)

internal fun parseComplexRecordTitle(rawTitle: String): FormattedRecordTitle {
    val prefix = "Комплексное ТО:"
    if (!rawTitle.startsWith(prefix, ignoreCase = true)) {
        return FormattedRecordTitle(rawTitle, emptyList())
    }
    val items = rawTitle.substring(prefix.length)
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (items.size <= 1) {
        return FormattedRecordTitle(items.firstOrNull() ?: rawTitle, emptyList())
    }
    val word = when {
        items.size % 100 in 11..19 -> "работ"
        items.size % 10 == 1 -> "работа"
        items.size % 10 in 2..4 -> "работы"
        else -> "работ"
    }
    return FormattedRecordTitle("Комплексное ТО (${items.size} $word)", items)
}

@Composable
fun RecordDetailsScreen(
    recordId: String,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    onOpenReceipt: (String) -> Unit,
    onEditClick: (String) -> Unit = {}
) {
    val records by ServiceBookRepository.records.collectAsState()
    val car by ServiceBookRepository.car.collectAsState()
    val record = records.firstOrNull { it.id == recordId }
    val context = LocalContext.current

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }

    if (record == null) {
        LaunchedEffect(isDeleting) {
            if (!isDeleting) onBack()
        }
        return
    }

    val receiptDrawableId = remember(record.receiptDrawableName) {
        val name = if (record.receiptDrawableName.isNotEmpty()) record.receiptDrawableName else "receipt_oil"
        val id = context.resources.getIdentifier(name, "drawable", context.packageName)
        if (id != 0) id else context.resources.getIdentifier("receipt_oil", "drawable", context.packageName)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        TopBarHeader(
            title = "Запись",
            showBack = true,
            onBackClick = onBack
        )

        val parsedDetailsTitle = remember(record.title) { parseComplexRecordTitle(record.title) }

        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "${car.brand} ${car.model}",
                fontSize = 14.sp,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = parsedDetailsTitle.headline,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Детали обслуживания",
                fontSize = 15.sp,
                color = TextSecondary
            )

            if (parsedDetailsTitle.items.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Выполненные работы",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSecondary
                        )
                        parsedDetailsTitle.items.forEach { work ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(com.servicebook.ui.theme.OrangeAccent)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = work,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Дата", color = TextSecondary, fontSize = 14.sp)
                        Text(text = record.date, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Пробег", color = TextSecondary, fontSize = 14.sp)
                        Text(text = "${formatMileage(record.mileage)} км", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Стоимость", color = TextSecondary, fontSize = 14.sp)
                        Text(text = "${formatPrice(record.price)} ₽", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                    }
                }
            }

            if (record.note.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Заметка",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = record.note,
                    fontSize = 15.sp,
                    color = TextPrimary
                )
            }

            if (record.receiptFileName.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Прикреплённый чек",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(4.dp, RoundedCornerShape(16.dp))
                        .clickable { onOpenReceipt(record.receiptDocId ?: record.receiptFileName) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                ) {
                    Column {
                        UniversalImageView(
                            filePath = record.receiptFilePath,
                            drawableName = record.receiptDrawableName,
                            contentDescription = "Чек",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
                                contentDescription = null,
                                tint = NavyPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = record.receiptFileName,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = TextTertiary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }

        // Action Buttons
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            PrimaryButton(
                text = "Редактировать запись",
                onClick = { onEditClick(record.id) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            SecondaryButton(
                text = "Удалить запись",
                onClick = { showDeleteConfirm = true },
                containerColor = RedLight,
                contentColor = RedDanger,
                borderColor = Color.Transparent
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Перед удалением запросим подтверждение",
                fontSize = 12.sp,
                color = TextTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Удалить запись?",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "«${record.title}» · ${record.date}\nЗапись будет удалена безвозвратно.\nЧек останется в документах.",
                    fontSize = 14.sp,
                    color = TextSecondary,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                PrimaryButton(
                    text = "Удалить запись",
                    onClick = {
                        isDeleting = true
                        showDeleteConfirm = false
                        ServiceBookRepository.deleteRecord(record.id)
                        onDeleted()
                    },
                    containerColor = RedDanger,
                    contentColor = Color.White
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

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun EditRecordScreen(
    recordId: String,
    onSaved: () -> Unit,
    onBack: () -> Unit
) {
    val records by ServiceBookRepository.records.collectAsState()
    val record = records.firstOrNull { it.id == recordId }
    if (record == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val context = LocalContext.current
    var title by remember(record.id) { mutableStateOf(record.title) }
    var category by remember(record.id) { mutableStateOf(record.category) }
    var date by remember(record.id) { mutableStateOf(record.date) }
    var mileageText by remember(record.id) { mutableStateOf(record.mileage.toString()) }
    var priceText by remember(record.id) { mutableStateOf(record.price.toString()) }
    var note by remember(record.id) { mutableStateOf(record.note) }
    var receiptFileName by remember(record.id) { mutableStateOf(record.receiptFileName) }
    var receiptFileSize by remember(record.id) { mutableStateOf(record.receiptFileSize) }
    var receiptFilePath by remember(record.id) { mutableStateOf(record.receiptFilePath) }
    var showPhotoSourceSheet by remember { mutableStateOf(false) }
    val photoSheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val hasPhoto = receiptFileName.isNotBlank() || !receiptFilePath.isNullOrBlank()

    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            val (path, size) = com.servicebook.util.ImageUtils.saveBitmapToFile(context, bitmap, "receipt")
            receiptFilePath = path
            receiptFileName = java.io.File(path).name
            receiptFileSize = size
        }
    }

    val pickGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val res = com.servicebook.util.ImageUtils.saveUriToFile(context, uri, "receipt")
            if (res != null) {
                receiptFilePath = res.first
                receiptFileName = java.io.File(res.first).name
                receiptFileSize = res.second
            }
        }
    }

    val availableCategories = listOf("ТО", "Масло", "Фильтры", "Тормоза", "Жидкости", "Шины", "Другое")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .navigationBarsPadding()
            .padding(bottom = 20.dp)
    ) {
        TopBarHeader(
            title = "Редактировать запись",
            showBack = true,
            onBackClick = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .imePadding()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            val car by ServiceBookRepository.car.collectAsState()
            val minYear = car.year.takeIf { it >= com.servicebook.util.ValidationUtils.MIN_CAR_YEAR }
                ?: com.servicebook.util.ValidationUtils.MIN_CAR_YEAR
            val cleanMileage = mileageText.filter { it.isDigit() }.toIntOrNull() ?: 0
            val cleanPrice = priceText.filter { it.isDigit() }.toIntOrNull() ?: 0
            val isTitleValid = com.servicebook.util.ValidationUtils.isMeaningfulText(title)
            val isDateValid = com.servicebook.util.ValidationUtils.isValidPastOrTodayDate(date, minYear = minYear)
            val isMileageValid = com.servicebook.util.ValidationUtils.isValidMileage(cleanMileage)
            val isPriceValid = com.servicebook.util.ValidationUtils.isValidPrice(cleanPrice)

            val editPlaceholders = remember(category) { placeholdersForCategory(category) }

            CustomInputField(
                label = "Название работы *",
                value = title,
                maxLength = 140,
                placeholder = editPlaceholders.titlePlaceholder,
                isError = !isTitleValid,
                errorMessage = "Укажите название работы",
                onValueChange = { title = it }
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text(text = "Категория", fontSize = 13.sp, color = TextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableCategories) { cat ->
                    val isSelected = cat == category
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSelected) NavyPrimary else ChipUnselected)
                            .clickable { category = cat }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = cat,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) SurfaceWhite else TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            CustomInputField(
                label = "Дата *",
                value = date,
                placeholder = "ДД.ММ.ГГГГ",
                isError = !isDateValid,
                errorMessage = "Корректная дата от $minYear г. и не в будущем",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                onValueChange = { date = com.servicebook.util.ValidationUtils.formatDateInput(it) }
            )

            Spacer(modifier = Modifier.height(14.dp))
            CustomInputField(
                label = "Пробег *",
                value = mileageText,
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
                label = "Стоимость",
                value = priceText,
                onlyDigits = true,
                maxLength = 8,
                suffixText = "₽",
                isError = !isPriceValid,
                errorMessage = "Сумма не может превышать 10 000 000 ₽",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                onValueChange = { priceText = it }
            )

            Spacer(modifier = Modifier.height(14.dp))
            MultilineInputField(
                label = "Заметка",
                value = note,
                maxLength = 300,
                boxHeight = 96.dp,
                placeholder = editPlaceholders.notePlaceholder,
                onValueChange = { note = it }
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text(text = "Фото чека / заказ-наряда", fontSize = 13.sp, color = TextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            if (hasPhoto) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        UniversalImageView(
                            filePath = receiptFilePath,
                            drawableName = record.receiptDrawableName.ifBlank { "receipt_oil" },
                            contentDescription = "Фото чека",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                SecondaryButton(
                                    text = "Заменить фото",
                                    onClick = { showPhotoSourceSheet = true }
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                SecondaryButton(
                                    text = "Убрать",
                                    onClick = {
                                        receiptFilePath = null
                                        receiptFileName = ""
                                        receiptFileSize = ""
                                    },
                                    containerColor = RedLight,
                                    contentColor = RedDanger,
                                    borderColor = Color.Transparent
                                )
                            }
                        }
                    }
                }
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showPhotoSourceSheet = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = com.servicebook.ui.theme.OrangeAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Добавить фото чека",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = com.servicebook.ui.theme.OrangeAccent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }

        val carForSave by ServiceBookRepository.car.collectAsState()
        val saveMinYear = carForSave.year.takeIf { it >= com.servicebook.util.ValidationUtils.MIN_CAR_YEAR }
            ?: com.servicebook.util.ValidationUtils.MIN_CAR_YEAR
        val cleanMileage = mileageText.filter { it.isDigit() }.toIntOrNull() ?: 0
        val cleanPrice = priceText.filter { it.isDigit() }.toIntOrNull() ?: 0
        val canSave = com.servicebook.util.ValidationUtils.isMeaningfulText(title) &&
            com.servicebook.util.ValidationUtils.isValidPastOrTodayDate(date, minYear = saveMinYear) &&
            com.servicebook.util.ValidationUtils.isValidMileage(cleanMileage) &&
            com.servicebook.util.ValidationUtils.isValidPrice(cleanPrice)

        Box(modifier = Modifier.padding(horizontal = 24.dp)) {
            PrimaryButton(
                text = "Сохранить изменения",
                enabled = canSave,
                onClick = {
                    ServiceBookRepository.updateRecord(
                        record.copy(
                            title = title.trim(),
                            category = category,
                            date = date.trim(),
                            mileage = cleanMileage,
                            price = cleanPrice,
                            note = note.trim(),
                            receiptFileName = receiptFileName,
                            receiptFileSize = receiptFileSize,
                            receiptFilePath = receiptFilePath
                        )
                    )
                    onSaved()
                }
            )
        }
    }

    if (showPhotoSourceSheet) {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { showPhotoSourceSheet = false },
            sheetState = photoSheetState,
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "Добавить фото чека",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(BackgroundLight)
                        .clickable {
                            showPhotoSourceSheet = false
                            takePhotoLauncher.launch(null)
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = NavyPrimary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Сделать фото камерой", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(BackgroundLight)
                        .clickable {
                            showPhotoSourceSheet = false
                            pickGalleryLauncher.launch("image/*")
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = NavyPrimary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Выбрать из галереи", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(14.dp))
                SecondaryButton(text = "Отмена", onClick = { showPhotoSourceSheet = false })
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

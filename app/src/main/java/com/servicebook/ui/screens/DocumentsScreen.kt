package com.servicebook.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicebook.data.ServiceBookRepository
import com.servicebook.model.DocumentFilter
import com.servicebook.model.DocumentItem
import com.servicebook.ui.components.CustomInputField
import com.servicebook.ui.components.PrimaryButton
import com.servicebook.ui.components.SecondaryButton
import com.servicebook.ui.components.TopBarHeader
import com.servicebook.ui.theme.BackgroundLight
import com.servicebook.ui.theme.ChipUnselected
import com.servicebook.ui.theme.NavyPrimary
import com.servicebook.ui.theme.OrangeAccent
import com.servicebook.ui.theme.RedDanger
import com.servicebook.ui.theme.RedLight
import com.servicebook.ui.theme.SurfaceWhite
import com.servicebook.ui.theme.TextPrimary
import com.servicebook.ui.theme.TextSecondary
import com.servicebook.util.ImageUtils
import com.servicebook.util.UniversalImageView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentsScreen(
    onOpenDocument: (docId: String, filterName: String) -> Unit
) {
    val context = LocalContext.current
    val car by ServiceBookRepository.car.collectAsState()
    val documents by ServiceBookRepository.documents.collectAsState()
    var selectedFilter by remember { mutableStateOf(DocumentFilter.ALL) }

    var showAddDocSheet by rememberSaveable { mutableStateOf(false) }
    var docIsReceipt by rememberSaveable { mutableStateOf(true) }
    var docTitleInput by rememberSaveable { mutableStateOf("") }
    var editingDoc by remember { mutableStateOf<DocumentItem?>(null) }
    var editTitleInput by remember { mutableStateOf("") }
    var editIsReceipt by remember { mutableStateOf(true) }
    var showDeleteDocConfirm by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val editSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun resolveDocTitle(subject: String, isReceipt: Boolean): String {
        return ServiceBookRepository.formatDocumentTitle(subject, isReceipt)
    }

    // Camera Launcher for Documents
    val takeDocPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            val (path, size) = ImageUtils.saveBitmapToFile(context, bitmap, "doc_camera")
            ServiceBookRepository.addDocument(
                title = resolveDocTitle(docTitleInput, docIsReceipt),
                format = "JPG",
                size = size,
                isReceipt = docIsReceipt,
                filePath = path
            )
            docTitleInput = ""
            showAddDocSheet = false
        }
    }

    // Gallery Launcher for Documents
    val pickDocImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val res = ImageUtils.saveUriToFile(context, uri, "doc_gallery")
            if (res != null) {
                ServiceBookRepository.addDocument(
                    title = resolveDocTitle(docTitleInput, docIsReceipt),
                    format = "JPG",
                    size = res.second,
                    isReceipt = docIsReceipt,
                    filePath = res.first
                )
                docTitleInput = ""
                showAddDocSheet = false
            }
        }
    }

    // PDF File Picker for Documents
    val pickDocPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val res = ImageUtils.saveUriToFile(context, uri, "doc_pdf", "pdf")
            if (res != null) {
                ServiceBookRepository.addDocument(
                    title = resolveDocTitle(docTitleInput, docIsReceipt),
                    format = "PDF",
                    size = res.second,
                    isReceipt = docIsReceipt,
                    filePath = res.first
                )
                docTitleInput = ""
                showAddDocSheet = false
            }
        }
    }

    val filteredDocs = when (selectedFilter) {
        DocumentFilter.ALL -> documents
        DocumentFilter.RECEIPTS -> documents.filter { it.isReceipt }
        DocumentFilter.ORDERS -> documents.filter { !it.isReceipt }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Text(
            text = "Документы",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (car.brand.isNotBlank()) {
                "${car.brand} ${car.model} · ${documents.size} ${if (documents.size == 1) "файл" else "файлов"}"
            } else {
                "${documents.size} ${if (documents.size == 1) "файл" else "файлов"}"
            },
            fontSize = 14.sp,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Filters
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(DocumentFilter.values()) { filter ->
                val isSelected = filter == selectedFilter
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) NavyPrimary else ChipUnselected)
                        .clickable { selectedFilter = filter }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = filter.label,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) SurfaceWhite else TextPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filteredDocs) { doc ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenDocument(doc.id, selectedFilter.name) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
                            contentDescription = null,
                            tint = if (doc.isReceipt) OrangeAccent else NavyPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = doc.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                lineHeight = 20.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${com.servicebook.util.ValidationUtils.formatRelativeDate(doc.date)} · ${doc.fileFormat} · ${doc.fileSize}",
                                fontSize = 13.sp,
                                color = TextSecondary
                            )
                        }
                        IconButton(
                            onClick = {
                                editingDoc = doc
                                editTitleInput = doc.title
                                editIsReceipt = doc.isReceipt
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(BackgroundLight)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Редактировать документ",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color(0xFFE9F0F8))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Чеки связаны с работами",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Добавляйте фото при создании записи или загрузите документ отдельно через камеру или галерею.",
                            fontSize = 13.sp,
                            color = TextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        PrimaryButton(
            text = "+ Добавить документ",
            onClick = {
                docIsReceipt = selectedFilter != DocumentFilter.ORDERS
                docTitleInput = ""
                showAddDocSheet = true
            }
        )
    }

    if (showAddDocSheet) {
        val quickChips = if (docIsReceipt) {
            listOf("Замена масла", "Запчасти", "Шиномонтаж", "Мойка", "Фильтры")
        } else {
            listOf("ТО", "Диагностика", "Тормоза", "Подвеска", "Электрика")
        }
        val prefixLabel = if (docIsReceipt) "Чек" else "Заказ-наряд"

        ModalBottomSheet(
            onDismissRequest = { showAddDocSheet = false },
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
                    text = "Добавить документ",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Выберите папку, задайте название и прикрепите файл",
                    fontSize = 14.sp,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(true to "Чеки", false to "Заказ-наряды").forEach { (isReceiptOption, label) ->
                        val isSelected = docIsReceipt == isReceiptOption
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isSelected) NavyPrimary else ChipUnselected)
                                .clickable { docIsReceipt = isReceiptOption }
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = label,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) SurfaceWhite else TextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                CustomInputField(
                    label = "За что документ? (будет: «$prefixLabel · ...»)",
                    value = docTitleInput,
                    maxLength = 60,
                    placeholder = if (docIsReceipt) "Например: Замена масла" else "Например: ТО-60 000 или Диагностика",
                    onValueChange = { docTitleInput = it }
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickChips) { chip ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFFE9F0F8))
                                .clickable { docTitleInput = chip }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = chip,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NavyPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                PrimaryButton(
                    text = "Сделать снимок на камеру",
                    onClick = {
                        takeDocPhotoLauncher.launch(null)
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                SecondaryButton(
                    text = "Выбрать фото из галереи",
                    onClick = {
                        pickDocImageLauncher.launch("image/*")
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                SecondaryButton(
                    text = "Выбрать PDF-файл",
                    onClick = {
                        pickDocPdfLauncher.launch(arrayOf("application/pdf"))
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                SecondaryButton(
                    text = "Отмена",
                    onClick = { showAddDocSheet = false }
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    val currentEditDoc = editingDoc
    if (currentEditDoc != null) {
        ModalBottomSheet(
            onDismissRequest = { editingDoc = null },
            sheetState = editSheetState,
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
                    text = "Редактировать документ",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(16.dp))

                CustomInputField(
                    label = "Название документа *",
                    value = editTitleInput,
                    maxLength = 60,
                    placeholder = if (editIsReceipt) "Чек · Замена масла" else "Заказ-наряд · ТО",
                    isError = !com.servicebook.util.ValidationUtils.isMeaningfulText(editTitleInput),
                    errorMessage = "Укажите название документа",
                    onValueChange = { editTitleInput = it }
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(true to "Чеки", false to "Заказ-наряды").forEach { (isReceiptOption, label) ->
                        val isSelected = editIsReceipt == isReceiptOption
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isSelected) NavyPrimary else ChipUnselected)
                                .clickable { editIsReceipt = isReceiptOption }
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = label,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) SurfaceWhite else TextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                PrimaryButton(
                    text = "Сохранить изменения",
                    enabled = com.servicebook.util.ValidationUtils.isMeaningfulText(editTitleInput),
                    onClick = {
                        ServiceBookRepository.updateDocument(
                            docId = currentEditDoc.id,
                            title = editTitleInput.trim(),
                            isReceipt = editIsReceipt
                        )
                        editingDoc = null
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(RedLight)
                        .clickable { showDeleteDocConfirm = true }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Удалить документ",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RedDanger
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showDeleteDocConfirm && currentEditDoc != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDocConfirm = false },
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Удалить документ?",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "Документ «${currentEditDoc.title}» будет удалён без возможности восстановления.",
                    fontSize = 14.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                PrimaryButton(
                    text = "Удалить",
                    onClick = {
                        ServiceBookRepository.deleteDocument(currentEditDoc.id, context = context)
                        showDeleteDocConfirm = false
                        editingDoc = null
                    }
                )
            },
            dismissButton = {
                SecondaryButton(
                    text = "Отмена",
                    onClick = { showDeleteDocConfirm = false }
                )
            }
        )
    }
}

@Composable
fun DocumentViewerScreen(
    docId: String,
    filterMode: String = "SINGLE",
    onBack: () -> Unit,
    onOpenRecord: (String) -> Unit = {}
) {
    val documents by ServiceBookRepository.documents.collectAsState()
    val records by ServiceBookRepository.records.collectAsState()

    val viewerDocs = remember(documents, docId, filterMode) {
        when (filterMode) {
            DocumentFilter.ALL.name -> documents
            DocumentFilter.RECEIPTS.name -> documents.filter { it.isReceipt }
            DocumentFilter.ORDERS.name -> documents.filter { !it.isReceipt }
            else -> listOfNotNull(documents.firstOrNull { it.id == docId })
        }.let { list ->
            if (list.any { it.id == docId }) list
            else listOfNotNull(documents.firstOrNull { it.id == docId })
        }
    }
    val allowSwipe = filterMode != "SINGLE" && viewerDocs.size > 1
    val initialIndex = remember(docId, viewerDocs) {
        viewerDocs.indexOfFirst { it.id == docId }.coerceAtLeast(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        TopBarHeader(
            title = "Просмотр файла",
            showBack = true,
            onBackClick = onBack
        )

        if (viewerDocs.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Документ не найден или был удалён.",
                    fontSize = 15.sp,
                    color = TextSecondary
                )
            }
        } else {
            val pagerState = rememberPagerState(initialPage = initialIndex) { viewerDocs.size }
            val coroutineScope = rememberCoroutineScope()
            val activeDoc = viewerDocs[pagerState.currentPage.coerceIn(0, viewerDocs.lastIndex)]
            val linkedRecord = remember(activeDoc.id, records) {
                ServiceBookRepository.findRecordForDocument(activeDoc.id)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = activeDoc.title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val relDate = com.servicebook.util.ValidationUtils.formatRelativeDate(activeDoc.date)
                    val counterSuffix = if (allowSwipe) " · Файл ${pagerState.currentPage + 1} из ${viewerDocs.size}" else ""
                    Text(
                        text = "${relDate.ifBlank { "Сегодня" }} · ${activeDoc.fileSize.ifBlank { "2,1 МБ" }}$counterSuffix",
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Box(modifier = Modifier.fillMaxWidth()) {
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = allowSwipe,
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                        val pageDoc = viewerDocs[page]
                        val isPdf = pageDoc.fileFormat.equals("PDF", ignoreCase = true) ||
                            pageDoc.filePath?.endsWith(".pdf", ignoreCase = true) == true
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        ) {
                            if (isPdf) {
                                PdfInlinePreview(filePath = pageDoc.filePath)
                            } else {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .shadow(8.dp, RoundedCornerShape(16.dp)),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                                ) {
                                    UniversalImageView(
                                        filePath = pageDoc.filePath,
                                        drawableName = pageDoc.drawableResName,
                                        contentDescription = "Фото документа",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(380.dp)
                                            .clip(RoundedCornerShape(16.dp)),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                            }
                        }
                    }

                    if (allowSwipe) {
                        if (pagerState.currentPage > 0) {
                            IconButton(
                                onClick = {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 6.dp)
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(NavyPrimary.copy(alpha = 0.78f))
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Предыдущий файл",
                                    tint = SurfaceWhite
                                )
                            }
                        }
                        if (pagerState.currentPage < viewerDocs.lastIndex) {
                            IconButton(
                                onClick = {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 6.dp)
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(NavyPrimary.copy(alpha = 0.78f))
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Следующий файл",
                                    tint = SurfaceWhite
                                )
                            }
                        }
                    }
                }

                if (linkedRecord != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clickable { onOpenRecord(linkedRecord.id) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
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
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFE9F0F8)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = null,
                                    tint = NavyPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Связанная запись в истории",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OrangeAccent
                                )
                                Text(
                                    text = linkedRecord.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${linkedRecord.date} · ${formatMileage(linkedRecord.mileage)} км · ${formatPrice(linkedRecord.price)} ₽",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Открыть запись",
                                tint = TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Документ сохранён в электронную сервисную книжку",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            SecondaryButton(
                text = "Закрыть",
                onClick = onBack
            )
        }
    }
}

@Composable
private fun PdfInlinePreview(filePath: String?) {
    val pages = remember(filePath) {
        if (filePath.isNullOrBlank()) return@remember emptyList<Bitmap>()
        val file = File(filePath)
        if (!file.exists()) return@remember emptyList<Bitmap>()
        val rendered = mutableListOf<Bitmap>()
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            val limit = renderer.pageCount.coerceAtMost(10)
            for (i in 0 until limit) {
                renderer.openPage(i).use { page ->
                    val width = (page.width * 2).coerceIn(600, 1440)
                    val height = (page.height.toFloat() / page.width.coerceAtLeast(1) * width).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    Canvas(bmp).drawColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    rendered.add(bmp)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            try { renderer?.close() } catch (_: Exception) {}
            try { pfd?.close() } catch (_: Exception) {}
        }
        rendered
    }

    if (pages.isEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Не удалось открыть PDF-файл.",
                    fontSize = 14.sp,
                    color = TextSecondary
                )
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            pages.forEachIndexed { index, bitmap ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(4.dp, RoundedCornerShape(14.dp)),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Страница ${index + 1}",
                            modifier = Modifier.fillMaxWidth(),
                            contentScale = ContentScale.FillWidth
                        )
                        if (pages.size > 1) {
                            Text(
                                text = "Страница ${index + 1} из ${pages.size}",
                                fontSize = 12.sp,
                                color = TextSecondary,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

package com.servicebook.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.PhotoCamera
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.servicebook.data.ServiceBookRepository
import com.servicebook.model.NoteItem
import com.servicebook.ui.components.CustomInputField
import com.servicebook.ui.components.MultilineInputField
import com.servicebook.ui.components.PrimaryButton
import com.servicebook.ui.components.SecondaryButton
import com.servicebook.ui.components.verticalScrollbar
import kotlinx.coroutines.launch
import com.servicebook.ui.theme.BackgroundLight
import com.servicebook.ui.theme.InputBackground
import com.servicebook.ui.theme.NavyPrimary
import com.servicebook.ui.theme.RedDanger
import com.servicebook.ui.theme.RedLight
import com.servicebook.ui.theme.SurfaceWhite
import com.servicebook.ui.theme.TextPrimary
import com.servicebook.ui.theme.TextSecondary
import com.servicebook.ui.theme.TextTertiary
import com.servicebook.util.ImageUtils
import com.servicebook.util.UniversalImageView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen() {
    val context = LocalContext.current
    val car by ServiceBookRepository.car.collectAsState()
    val notes by ServiceBookRepository.notes.collectAsState()

    var showEditorSheet by rememberSaveable { mutableStateOf(false) }
    var editingNoteId by rememberSaveable { mutableStateOf<String?>(null) }
    var draftTitle by rememberSaveable { mutableStateOf("") }
    var draftBody by rememberSaveable { mutableStateOf("") }
    var draftImages by rememberSaveable { mutableStateOf(listOf<String>()) }
    var touchedTitle by rememberSaveable { mutableStateOf(false) }

    val maxPhotos = ServiceBookRepository.MAX_NOTE_IMAGES
    val canAddMorePhotos = draftImages.size < maxPhotos

    var viewingNoteId by remember { mutableStateOf<String?>(null) }
    var fullScreenGallery by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    var notePendingDelete by remember { mutableStateOf<NoteItem?>(null) }

    val editorSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val viewerSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null && draftImages.size < maxPhotos) {
            val (path, _) = ImageUtils.saveBitmapToFile(context, bitmap, "note_cam")
            draftImages = (draftImages + path).take(maxPhotos)
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = maxPhotos)
    ) { uris ->
        if (uris.isNotEmpty() && draftImages.size < maxPhotos) {
            val remaining = maxPhotos - draftImages.size
            val addedPaths = uris.take(remaining).mapNotNull { uri ->
                ImageUtils.saveUriToFile(context, uri, "note_gal")?.first
            }
            if (addedPaths.isNotEmpty()) {
                draftImages = (draftImages + addedPaths).take(maxPhotos)
            }
        }
    }

    fun openNewNote() {
        editingNoteId = null
        draftTitle = ""
        draftBody = ""
        draftImages = emptyList()
        touchedTitle = false
        showEditorSheet = true
    }

    fun openEditNote(note: NoteItem) {
        viewingNoteId = null
        editingNoteId = note.id
        draftTitle = note.title
        draftBody = note.body
        draftImages = note.imagePaths.take(maxPhotos)
        touchedTitle = false
        showEditorSheet = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Text(
            text = "Заметки",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (car.brand.isNotBlank()) {
                "${car.brand} ${car.model} · ${notes.size} ${if (notes.size == 1) "заметка" else "заметок"}"
            } else {
                "${notes.size} ${if (notes.size == 1) "заметка" else "заметок"}"
            },
            fontSize = 14.sp,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (notes.isEmpty()) {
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
                            imageVector = Icons.Default.EditNote,
                            contentDescription = null,
                            tint = NavyPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = "Пока нет заметок",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Записывайте артикулы деталей, наблюдения по стукам или прикрепляйте фото узлов автомобиля.",
                        fontSize = 14.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    PrimaryButton(
                        text = "+ Новая заметка",
                        onClick = { openNewNote() }
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notes, key = { it.id }) { note ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewingNoteId = note.id },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = note.title,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = TextTertiary
                                )
                            }
                            if (note.body.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = note.body,
                                    fontSize = 13.sp,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 18.sp
                                )
                            }
                            if (note.imagePaths.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(note.imagePaths) { path ->
                                        UniversalImageView(
                                            filePath = path,
                                            contentDescription = "Фото заметки",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(BackgroundLight)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = com.servicebook.util.ValidationUtils.formatRelativeDate(note.date),
                                fontSize = 12.sp,
                                color = TextTertiary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            PrimaryButton(
                text = "+ Новая заметка",
                onClick = { openNewNote() }
            )
        }
    }

    // View Note Sheet
    val viewingNote = notes.firstOrNull { it.id == viewingNoteId }
    if (viewingNote != null) {
        ModalBottomSheet(
            onDismissRequest = { viewingNoteId = null },
            sheetState = viewerSheetState,
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                Text(
                    text = viewingNote.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = com.servicebook.util.ValidationUtils.formatRelativeDate(viewingNote.date),
                    fontSize = 12.sp,
                    color = TextTertiary
                )
                if (viewingNote.body.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val bodyScrollState = rememberScrollState()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(BackgroundLight)
                            .verticalScrollbar(bodyScrollState)
                            .padding(start = 14.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(bodyScrollState)
                        ) {
                            Text(
                                text = viewingNote.body,
                                fontSize = 14.sp,
                                color = TextPrimary,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }
                if (viewingNote.imagePaths.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(viewingNote.imagePaths) { index, path ->
                            UniversalImageView(
                                filePath = path,
                                contentDescription = "Фото заметки",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BackgroundLight)
                                    .clickable { fullScreenGallery = viewingNote.imagePaths to index }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                PrimaryButton(
                    text = "Редактировать",
                    onClick = { openEditNote(viewingNote) }
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(RedLight)
                        .clickable { notePendingDelete = viewingNote }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Удалить заметку",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RedDanger
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Add / Edit Note Sheet
    if (showEditorSheet) {
        ModalBottomSheet(
            onDismissRequest = { showEditorSheet = false },
            sheetState = editorSheetState,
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
                    text = if (editingNoteId == null) "Новая заметка" else "Редактировать заметку",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(16.dp))

                CustomInputField(
                    label = "Заголовок *",
                    value = draftTitle,
                    maxLength = 80,
                    placeholder = "Например: Артикулы фильтров",
                    isError = touchedTitle && draftTitle.trim().isEmpty(),
                    errorMessage = "Укажите заголовок заметки",
                    onValueChange = {
                        draftTitle = it
                        touchedTitle = true
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                MultilineInputField(
                    label = "Текст заметки",
                    value = draftBody,
                    onValueChange = { draftBody = it },
                    placeholder = "Описание, наблюдения, номера запчастей...",
                    maxLength = 1000,
                    boxHeight = 132.dp
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Фото (${draftImages.size} / $maxPhotos)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    if (!canAddMorePhotos) {
                        Text(
                            text = "Максимум $maxPhotos фото",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (canAddMorePhotos) Color(0xFFE9F0F8) else Color(0xFFF0F2F5))
                            .clickable(enabled = canAddMorePhotos) { takePhotoLauncher.launch(null) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.PhotoCamera,
                                contentDescription = null,
                                tint = if (canAddMorePhotos) NavyPrimary else TextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Камера",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (canAddMorePhotos) NavyPrimary else TextTertiary
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (canAddMorePhotos) Color(0xFFE9F0F8) else Color(0xFFF0F2F5))
                            .clickable(enabled = canAddMorePhotos) {
                                pickImageLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AddPhotoAlternate,
                                contentDescription = null,
                                tint = if (canAddMorePhotos) NavyPrimary else TextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Галерея",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (canAddMorePhotos) NavyPrimary else TextTertiary
                            )
                        }
                    }
                }

                if (draftImages.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(draftImages) { index, path ->
                            Box(modifier = Modifier.size(72.dp)) {
                                UniversalImageView(
                                    filePath = path,
                                    contentDescription = "Прикреплённое фото",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(BackgroundLight)
                                        .clickable { fullScreenGallery = draftImages to index }
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .clickable { draftImages = draftImages.filterIndexed { i, _ -> i != index } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Убрать фото",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                PrimaryButton(
                    text = "Сохранить заметку",
                    enabled = draftTitle.trim().isNotEmpty(),
                    onClick = {
                        val id = editingNoteId
                        if (id == null) {
                            ServiceBookRepository.addNote(
                                title = draftTitle,
                                body = draftBody,
                                imagePaths = draftImages
                            )
                        } else {
                            ServiceBookRepository.updateNote(
                                noteId = id,
                                title = draftTitle,
                                body = draftBody,
                                imagePaths = draftImages,
                                context = context
                            )
                        }
                        showEditorSheet = false
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                SecondaryButton(
                    text = "Отмена",
                    onClick = { showEditorSheet = false }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Delete Confirmation Dialog
    val pendingDel = notePendingDelete
    if (pendingDel != null) {
        AlertDialog(
            onDismissRequest = { notePendingDelete = null },
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Удалить заметку?",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "Заметка «${pendingDel.title}» и прикреплённые к ней фото будут удалены.",
                    fontSize = 14.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                PrimaryButton(
                    text = "Удалить",
                    onClick = {
                        ServiceBookRepository.deleteNote(pendingDel.id, context = context)
                        notePendingDelete = null
                        viewingNoteId = null
                    }
                )
            },
            dismissButton = {
                SecondaryButton(
                    text = "Отмена",
                    onClick = { notePendingDelete = null }
                )
            }
        )
    }

    // Full-screen swipeable photo gallery dialog with left/right arrows
    val galleryPair = fullScreenGallery
    if (galleryPair != null && galleryPair.first.isNotEmpty()) {
        val photos = galleryPair.first
        val initialIdx = galleryPair.second.coerceIn(0, photos.lastIndex)
        val pagerState = rememberPagerState(initialPage = initialIdx) { photos.size }
        val coroutineScope = rememberCoroutineScope()

        Dialog(
            onDismissRequest = { fullScreenGallery = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        UniversalImageView(
                            filePath = photos[page],
                            contentDescription = "Фото ${page + 1} из ${photos.size}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 64.dp)
                        )
                    }
                }

                // Top bar: counter pill + Close button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (photos.size > 1) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.18f))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${pagerState.currentPage + 1} / ${photos.size}",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    IconButton(
                        onClick = { fullScreenGallery = null },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f))
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = Color.White)
                    }
                }

                // Left / Right navigation arrows when multiple photos exist
                if (photos.size > 1) {
                    if (pagerState.currentPage > 0) {
                        IconButton(
                            onClick = {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                }
                            },
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 10.dp)
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Предыдущее фото",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    if (pagerState.currentPage < photos.lastIndex) {
                        IconButton(
                            onClick = {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            },
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 10.dp)
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Следующее фото",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

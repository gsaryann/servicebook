package com.servicebook.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicebook.data.ServiceBookRepository
import com.servicebook.model.AttachmentDraft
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
import com.servicebook.util.ImageUtils
import com.servicebook.util.UniversalImageView
import java.io.File

/**
 * Unified attachment picker matching DocumentsScreen standards:
 * supports up to [maxAttachments] items (Camera photo, multi-select Gallery photos, and PDF files),
 * with Receipt / Work-Order type selection and optional custom title.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachmentSection(
    attachments: List<AttachmentDraft>,
    defaultTitle: String,
    fallbackDrawableName: String = "receipt_oil",
    maxAttachments: Int = ServiceBookRepository.MAX_RECORD_ATTACHMENTS,
    onAttachmentsChange: (List<AttachmentDraft>) -> Unit
) {
    val context = LocalContext.current
    var showSourceSheet by remember { mutableStateOf(false) }
    var draftIsReceipt by remember { mutableStateOf(true) }
    var draftTitleInput by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val remainingSlots = (maxAttachments - attachments.size).coerceAtLeast(0)

    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null && attachments.size < maxAttachments) {
            val (path, size) = ImageUtils.saveBitmapToFile(context, bitmap, "doc_camera")
            val newDraft = AttachmentDraft(
                filePath = path,
                fileName = File(path).name,
                fileFormat = "JPG",
                fileSize = size,
                isReceipt = draftIsReceipt,
                title = draftTitleInput.trim()
            )
            onAttachmentsChange(attachments + newDraft)
            draftTitleInput = ""
            showSourceSheet = false
        }
    }

    val pickGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty() && remainingSlots > 0) {
            val added = mutableListOf<AttachmentDraft>()
            uris.take(remainingSlots).forEach { uri ->
                val res = ImageUtils.saveUriToFile(context, uri, "doc_gallery")
                if (res != null) {
                    added.add(
                        AttachmentDraft(
                            filePath = res.first,
                            fileName = File(res.first).name,
                            fileFormat = "JPG",
                            fileSize = res.second,
                            isReceipt = draftIsReceipt,
                            title = draftTitleInput.trim()
                        )
                    )
                }
            }
            if (added.isNotEmpty()) {
                onAttachmentsChange((attachments + added).take(maxAttachments))
                draftTitleInput = ""
                showSourceSheet = false
            }
        }
    }

    val pickPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && attachments.size < maxAttachments) {
            val res = ImageUtils.saveUriToFile(context, uri, "doc_pdf", "pdf")
            if (res != null) {
                val newDraft = AttachmentDraft(
                    filePath = res.first,
                    fileName = File(res.first).name,
                    fileFormat = "PDF",
                    fileSize = res.second,
                    isReceipt = draftIsReceipt,
                    title = draftTitleInput.trim()
                )
                onAttachmentsChange(attachments + newDraft)
                draftTitleInput = ""
                showSourceSheet = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Документы и чеки",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Text(
                text = "${attachments.size} из $maxAttachments",
                fontSize = 12.sp,
                color = TextSecondary
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        attachments.forEachIndexed { index, item ->
            val isPdf = item.fileFormat.equals("PDF", ignoreCase = true) ||
                item.filePath?.endsWith(".pdf", ignoreCase = true) == true
            val shownTitle = ServiceBookRepository.formatDocumentTitle(
                item.title.ifBlank { defaultTitle },
                isReceipt = item.isReceipt
            )
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isPdf) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(RedLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = "PDF",
                                tint = RedDanger,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    } else {
                        UniversalImageView(
                            filePath = item.filePath,
                            drawableName = fallbackDrawableName,
                            contentDescription = shownTitle,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = shownTitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = listOfNotNull(
                                    item.fileFormat.uppercase().takeIf { it.isNotBlank() },
                                    item.fileSize.takeIf { it.isNotBlank() }
                                ).joinToString(" · "),
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (item.isReceipt) OrangeLight else Color(0xFFE9F0F8))
                                    .clickable {
                                        val updated = attachments.toMutableList()
                                        updated[index] = item.copy(isReceipt = !item.isReceipt)
                                        onAttachmentsChange(updated)
                                    }
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (item.isReceipt) "Чек" else "Заказ-наряд",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (item.isReceipt) OrangeAccent else NavyPrimary
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            onAttachmentsChange(attachments.filterIndexed { i, _ -> i != index })
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Удалить файл",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (attachments.size < maxAttachments) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showSourceSheet = true },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                border = BorderStroke(1.2.dp, OrangeAccent.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = OrangeAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (attachments.isEmpty()) "Добавить фото или PDF" else "Добавить ещё фото или PDF",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OrangeAccent
                    )
                }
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
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "Добавить документ",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Type selector (matches DocumentsScreen)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(true to "Чек", false to "Заказ-наряд").forEach { (isRec, label) ->
                        val selected = draftIsReceipt == isRec
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (selected) NavyPrimary else ChipUnselected)
                                .clickable { draftIsReceipt = isRec }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) SurfaceWhite else TextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                CustomInputField(
                    label = "Название (необязательно)",
                    value = draftTitleInput,
                    maxLength = 60,
                    placeholder = "По умолчанию — название работы",
                    onValueChange = { draftTitleInput = it }
                )

                Spacer(modifier = Modifier.height(14.dp))

                SheetSourceOption(
                    icon = Icons.Default.CameraAlt,
                    title = "Сделать фото камерой",
                    subtitle = "Сфотографировать чек или наряд",
                    onClick = { takePhotoLauncher.launch(null) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                SheetSourceOption(
                    icon = Icons.Default.PhotoLibrary,
                    title = "Выбрать из галереи",
                    subtitle = "Можно выбрать сразу до $remainingSlots фото",
                    onClick = { pickGalleryLauncher.launch("image/*") }
                )
                Spacer(modifier = Modifier.height(8.dp))
                SheetSourceOption(
                    icon = Icons.AutoMirrored.Filled.InsertDriveFile,
                    title = "Выбрать PDF-файл",
                    subtitle = "Электронный чек или заказ-наряд",
                    onClick = { pickPdfLauncher.launch(arrayOf("application/pdf")) }
                )

                Spacer(modifier = Modifier.height(14.dp))
                SecondaryButton(text = "Отмена", onClick = { showSourceSheet = false })
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SheetSourceOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BackgroundLight)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(SurfaceWhite),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NavyPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
    }
}

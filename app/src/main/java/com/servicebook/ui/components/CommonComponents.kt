package com.servicebook.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicebook.ui.navigation.BottomTab
import com.servicebook.ui.theme.BorderStroke
import com.servicebook.ui.theme.InputBackground
import com.servicebook.ui.theme.NavyPrimary
import com.servicebook.ui.theme.RedDanger
import com.servicebook.ui.theme.SurfaceWhite
import com.servicebook.ui.theme.TextPrimary
import com.servicebook.ui.theme.TextSecondary
import com.servicebook.ui.theme.TextTertiary

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = NavyPrimary,
    contentColor: Color = Color.White
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.5f),
            disabledContentColor = contentColor.copy(alpha = 0.7f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = SurfaceWhite,
    contentColor: Color = TextPrimary,
    borderColor: Color = BorderStroke
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun CustomInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    readOnly: Boolean = false,
    isError: Boolean = false,
    errorMessage: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    onlyDigits: Boolean = false,
    onlyLetters: Boolean = false,
    maxLength: Int? = null,
    prefixText: String? = null,
    suffixText: String? = null
) {
    var textFieldValueState by remember {
        mutableStateOf(TextFieldValue(text = value, selection = TextRange(value.length)))
    }

    if (textFieldValueState.text != value) {
        textFieldValueState = textFieldValueState.copy(
            text = value,
            selection = TextRange(value.length)
        )
    }

    val handleTfvChange: (TextFieldValue) -> Unit = { newTfv ->
        var filteredText = newTfv.text
        if (onlyDigits) {
            filteredText = filteredText.filter { it.isDigit() }
        } else if (onlyLetters) {
            filteredText = filteredText.filter { it.isLetter() || it == ' ' || it == '-' }
        }
        if (maxLength != null && filteredText.length > maxLength) {
            filteredText = filteredText.take(maxLength)
        }

        val newSelection = if (filteredText.length != newTfv.text.length) {
            TextRange(newTfv.selection.start.coerceIn(0, filteredText.length))
        } else {
            newTfv.selection
        }

        textFieldValueState = newTfv.copy(text = filteredText, selection = newSelection)
        if (filteredText != value) {
            onValueChange(filteredText)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (readOnly) Color(0xFFE9EDF2) else InputBackground)
                .border(
                    width = if (isError) 1.5.dp else 1.dp,
                    color = if (isError) RedDanger else Color.Transparent,
                    shape = RoundedCornerShape(14.dp)
                )
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (prefixText != null) {
                    Text(
                        text = prefixText,
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (textFieldValueState.text.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            color = TextTertiary,
                            fontSize = 15.sp
                        )
                    }
                    BasicTextField(
                        value = textFieldValueState,
                        onValueChange = handleTfvChange,
                        readOnly = readOnly,
                        singleLine = true,
                        cursorBrush = SolidColor(NavyPrimary),
                        visualTransformation = visualTransformation,
                        textStyle = TextStyle(
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        keyboardOptions = keyboardOptions,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (suffixText != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = suffixText,
                        color = TextSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        if (isError && errorMessage != null) {
            Text(
                text = errorMessage,
                color = RedDanger,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }
    }
}

fun Modifier.verticalScrollbar(
    scrollState: ScrollState,
    width: Dp = 3.dp,
    thumbColor: Color = NavyPrimary
): Modifier = composed {
    val targetAlpha = if (scrollState.isScrollInProgress) 0.52f else 0.24f
    val alpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = if (scrollState.isScrollInProgress) 120 else 350),
        label = "scrollbarAlpha"
    )
    drawWithContent {
        drawContent()
        val maxScroll = scrollState.maxValue
        if (maxScroll > 0) {
            val barWidthPx = width.toPx()
            val verticalInsetPx = 10.dp.toPx()
            val endInsetPx = 5.dp.toPx()
            val trackHeight = (size.height - verticalInsetPx * 2).coerceAtLeast(1f)
            val totalContentHeight = trackHeight + maxScroll
            val maxThumbHeight = (trackHeight * 0.55f).coerceAtLeast(24.dp.toPx().coerceAtMost(trackHeight))
            val minThumbHeight = 24.dp.toPx().coerceAtMost(maxThumbHeight)
            val thumbHeight = ((trackHeight / totalContentHeight) * trackHeight)
                .coerceIn(minThumbHeight, maxThumbHeight)
            val scrollFraction = (scrollState.value.toFloat() / maxScroll.toFloat()).coerceIn(0f, 1f)
            val thumbTop = verticalInsetPx + scrollFraction * (trackHeight - thumbHeight)
            val x = size.width - barWidthPx - endInsetPx
            val radius = CornerRadius(barWidthPx / 2f, barWidthPx / 2f)

            drawRoundRect(
                color = thumbColor.copy(alpha = alpha),
                topLeft = Offset(x, thumbTop),
                size = Size(barWidthPx, thumbHeight),
                cornerRadius = radius
            )
        }
    }
}

@Composable
fun MultilineInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    maxLength: Int = 500,
    boxHeight: Dp = 116.dp,
    showCounter: Boolean = true
) {
    val scrollState = rememberScrollState()
    val focusRequester = remember { FocusRequester() }
    val interactionSource = remember { MutableInteractionSource() }
    Column(modifier = modifier.fillMaxWidth()) {
        if (label.isNotEmpty() || showCounter) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (label.isNotEmpty()) {
                    Text(
                        text = label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary
                    )
                }
                if (showCounter) {
                    Text(
                        text = "${value.length} / $maxLength",
                        fontSize = 12.sp,
                        color = TextTertiary
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(boxHeight)
                .clip(RoundedCornerShape(14.dp))
                .background(InputBackground)
                .verticalScrollbar(scrollState)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) { focusRequester.requestFocus() }
                .padding(start = 14.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
        ) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 14.sp,
                    color = TextTertiary,
                    lineHeight = 20.sp
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = { onValueChange(it.take(maxLength)) },
                    cursorBrush = SolidColor(NavyPrimary),
                    textStyle = TextStyle(
                        color = TextPrimary,
                        fontSize = 15.sp,
                        lineHeight = 21.sp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = (boxHeight - 24.dp).coerceAtLeast(40.dp))
                        .focusRequester(focusRequester)
                )
            }
        }
    }
}

@Composable
fun TopBarHeader(
    title: String = "ServiceBook",
    showBack: Boolean = false,
    onBackClick: () -> Unit = {},
    actionText: String? = null,
    onActionClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBack) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад",
                    tint = TextPrimary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
        }

        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )

        if (actionText != null) {
            Text(
                text = actionText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = NavyPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onActionClick() }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun AppBottomNavigation(
    currentTab: BottomTab,
    onTabSelected: (BottomTab) -> Unit
) {
    NavigationBar(
        containerColor = SurfaceWhite,
        tonalElevation = 8.dp
    ) {
        val navColors = NavigationBarItemDefaults.colors(
            selectedIconColor = NavyPrimary,
            selectedTextColor = NavyPrimary,
            unselectedIconColor = TextTertiary,
            unselectedTextColor = TextTertiary,
            indicatorColor = Color(0xFFE9F0F8)
        )
        NavigationBarItem(
            selected = currentTab == BottomTab.DASHBOARD,
            onClick = { onTabSelected(BottomTab.DASHBOARD) },
            icon = { Icon(Icons.Default.DirectionsCar, contentDescription = "Главная") },
            label = { Text("Главная", fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            colors = navColors
        )
        NavigationBarItem(
            selected = currentTab == BottomTab.HISTORY,
            onClick = { onTabSelected(BottomTab.HISTORY) },
            icon = { Icon(Icons.Default.History, contentDescription = "История") },
            label = { Text("История", fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            colors = navColors
        )
        NavigationBarItem(
            selected = currentTab == BottomTab.DOCUMENTS,
            onClick = { onTabSelected(BottomTab.DOCUMENTS) },
            icon = { Icon(Icons.AutoMirrored.Filled.InsertDriveFile, contentDescription = "Документы") },
            label = { Text("Документы", fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            colors = navColors
        )
        NavigationBarItem(
            selected = currentTab == BottomTab.NOTES,
            onClick = { onTabSelected(BottomTab.NOTES) },
            icon = { Icon(Icons.Default.EditNote, contentDescription = "Заметки") },
            label = { Text("Заметки", fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            colors = navColors
        )
        NavigationBarItem(
            selected = currentTab == BottomTab.PROFILE,
            onClick = { onTabSelected(BottomTab.PROFILE) },
            icon = { Icon(Icons.Default.Person, contentDescription = "Профиль") },
            label = { Text("Профиль", fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            colors = navColors
        )
    }
}

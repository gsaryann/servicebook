package com.servicebook.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicebook.data.ServiceBookRepository
import com.servicebook.ui.components.CustomInputField
import com.servicebook.ui.components.PrimaryButton
import com.servicebook.ui.components.SecondaryButton
import com.servicebook.ui.components.TopBarHeader
import com.servicebook.ui.theme.BackgroundLight
import com.servicebook.ui.theme.BorderStroke
import com.servicebook.ui.theme.InputBackground
import com.servicebook.ui.theme.NavyPrimary
import com.servicebook.ui.theme.RedDanger
import com.servicebook.ui.theme.SurfaceWhite
import com.servicebook.ui.theme.TextPrimary
import com.servicebook.ui.theme.TextSecondary
import com.servicebook.ui.theme.TextTertiary
import com.servicebook.util.DateVisualTransformation
import com.servicebook.util.PhoneVisualTransformation
import com.servicebook.util.ValidationUtils

@Composable
fun LoginScreen(
    onTelegramClick: () -> Unit,
    onYandexClick: () -> Unit,
    onRegisterClick: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var phoneDigits by remember { mutableStateOf("") }
    var phoneError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        TopBarHeader(showBack = true, onBackClick = onBack)

        Spacer(modifier = Modifier.height(10.dp))

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(
                text = "Вход в ServiceBook",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Введите ваш номер телефона для входа через Telegram или войдите через Яндекс ID.",
                fontSize = 15.sp,
                color = TextSecondary,
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(28.dp))

            CustomInputField(
                label = "Номер телефона",
                value = phoneDigits,
                placeholder = "999 123-45-67",
                prefixText = "+7 ",
                onlyDigits = true,
                maxLength = 10,
                visualTransformation = PhoneVisualTransformation(),
                isError = phoneError != null,
                errorMessage = phoneError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                onValueChange = {
                    phoneDigits = it
                    phoneError = null
                }
            )

            Spacer(modifier = Modifier.height(20.dp))

            PrimaryButton(
                text = "Получить код в Telegram",
                onClick = {
                    if (phoneDigits.length != 10) {
                        phoneError = "Введите 10 цифр номера"
                    } else if (!ServiceBookRepository.isPhoneRegistered(phoneDigits)) {
                        phoneError = "Пользователь с таким номером не зарегистрирован. Нажмите «Зарегистрироваться» ниже."
                    } else {
                        val authCode = ServiceBookRepository.generateNewAuthCode()
                        try {
                            val fullPhoneParam = "7$phoneDigits"
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/authservicebookbot?start=auth_${authCode}_$fullPhoneParam"))
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            // ignore
                        }
                        onTelegramClick()
                    }
                }
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = BorderStroke)
                Text(
                    text = "или",
                    modifier = Modifier.padding(horizontal = 12.dp),
                    color = TextTertiary,
                    fontSize = 13.sp
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = BorderStroke)
            }

            Spacer(modifier = Modifier.height(20.dp))

            SecondaryButton(
                text = "Войти через Яндекс ID",
                onClick = onYandexClick
            )

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "Нет аккаунта? Зарегистрироваться",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onRegisterClick() }
                    .padding(8.dp),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Продолжая, вы принимаете условия сервиса и политику конфиденциальности.",
                fontSize = 12.sp,
                color = TextTertiary,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun RegisterScreen(
    onContinueTelegram: () -> Unit,
    onContinueYandex: () -> Unit,
    onRegistered: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val savedProfile by ServiceBookRepository.userProfile.collectAsState()
    val isLoggedIn by ServiceBookRepository.isLoggedIn.collectAsState()

    var firstName by remember(savedProfile.firstName) { mutableStateOf(savedProfile.firstName) }
    var lastName by remember(savedProfile.lastName) { mutableStateOf(savedProfile.lastName) }
    var birthDateDigits by remember(savedProfile.birthDate) {
        mutableStateOf(savedProfile.birthDate.filter { it.isDigit() })
    }
    var phoneDigits by remember(savedProfile.phone) {
        mutableStateOf(savedProfile.phone.filter { it.isDigit() }.takeLast(10))
    }
    var agreed by remember { mutableStateOf(true) }

    var touchedFirstName by remember { mutableStateOf(false) }
    var touchedLastName by remember { mutableStateOf(false) }
    var touchedBirthDate by remember { mutableStateOf(false) }
    var touchedPhone by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(savedProfile) {
        if (savedProfile.firstName.isNotBlank()) firstName = savedProfile.firstName
        if (savedProfile.lastName.isNotBlank()) lastName = savedProfile.lastName
        val bDigits = savedProfile.birthDate.filter { it.isDigit() }
        if (bDigits.isNotBlank()) birthDateDigits = bDigits
        val pDigits = savedProfile.phone.filter { it.isDigit() }.takeLast(10)
        if (pDigits.isNotBlank()) phoneDigits = pDigits
    }

    val isFirstNameValid = ValidationUtils.isValidName(firstName)
    val isLastNameValid = ValidationUtils.isValidName(lastName)
    val isBirthDateValid = ValidationUtils.isValidDateDigits(birthDateDigits)
    val isPhoneAlreadyRegistered = phoneDigits.length == 10 && !isLoggedIn && ServiceBookRepository.isPhoneRegistered(phoneDigits)
    val isPhoneValid = phoneDigits.length == 10 && !isPhoneAlreadyRegistered

    val isFormValid = isFirstNameValid && isLastNameValid && isBirthDateValid && isPhoneValid && agreed

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        TopBarHeader(showBack = true, onBackClick = onBack)

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(
                text = "Создайте аккаунт",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Заполните данные профиля.\nДальше добавим ваш автомобиль в книжку.",
                fontSize = 15.sp,
                color = TextSecondary,
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            CustomInputField(
                label = "Имя *",
                value = firstName,
                placeholder = "Введите ваше имя",
                onlyLetters = true,
                isError = touchedFirstName && !isFirstNameValid,
                errorMessage = "Минимум 2 буквы, только кириллица или латиница",
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text
                ),
                onValueChange = {
                    firstName = it
                    touchedFirstName = true
                }
            )
            Spacer(modifier = Modifier.height(12.dp))

            CustomInputField(
                label = "Фамилия *",
                value = lastName,
                placeholder = "Введите вашу фамилию",
                onlyLetters = true,
                isError = touchedLastName && !isLastNameValid,
                errorMessage = "Минимум 2 буквы, только кириллица или латиница",
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text
                ),
                onValueChange = {
                    lastName = it
                    touchedLastName = true
                }
            )
            Spacer(modifier = Modifier.height(12.dp))

            CustomInputField(
                label = "Дата рождения *",
                value = birthDateDigits,
                placeholder = "ДД.ММ.ГГГГ",
                onlyDigits = true,
                maxLength = 8,
                visualTransformation = DateVisualTransformation(),
                isError = touchedBirthDate && !isBirthDateValid,
                errorMessage = "Укажите реальную дату рождения (например, 15051995)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                onValueChange = {
                    birthDateDigits = it
                    touchedBirthDate = true
                }
            )
            Spacer(modifier = Modifier.height(12.dp))

            CustomInputField(
                label = "Номер телефона *",
                value = phoneDigits,
                prefixText = "+7",
                placeholder = "(999) 000-00-00",
                onlyDigits = true,
                maxLength = 10,
                visualTransformation = PhoneVisualTransformation(),
                isError = (touchedPhone && !isPhoneValid) || isPhoneAlreadyRegistered,
                errorMessage = if (isPhoneAlreadyRegistered) "Этот номер уже зарегистрирован. Войдите в аккаунт" else "Введите 10 цифр номера (например, 9991234567)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                onValueChange = {
                    phoneDigits = it
                    touchedPhone = true
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { agreed = !agreed },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (agreed) NavyPrimary else SurfaceWhite)
                        .border(1.dp, if (agreed) NavyPrimary else BorderStroke, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (agreed) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = SurfaceWhite,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Принимаю условия и даю согласие на обработку персональных данных",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    lineHeight = 16.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (isLoggedIn) {
                PrimaryButton(
                    text = "Завершить регистрацию",
                    enabled = isFormValid,
                    onClick = {
                        val fullPhone = "+7 (${phoneDigits.take(3)}) ${phoneDigits.drop(3).take(3)}-${phoneDigits.drop(6).take(2)}-${phoneDigits.drop(8)}"
                        val fullBirth = ValidationUtils.formatDigitsToDate(birthDateDigits)
                        ServiceBookRepository.completeRegistrationAndLogin(firstName, lastName, fullBirth, fullPhone)
                        onRegistered()
                    }
                )
            } else {
                PrimaryButton(
                    text = "Продолжить в Telegram",
                    enabled = isFormValid,
                    onClick = {
                        val fullPhone = "+7 (${phoneDigits.take(3)}) ${phoneDigits.drop(3).take(3)}-${phoneDigits.drop(6).take(2)}-${phoneDigits.drop(8)}"
                        val fullBirth = ValidationUtils.formatDigitsToDate(birthDateDigits)
                        ServiceBookRepository.prepareRegistration(firstName, lastName, fullBirth, fullPhone)
                        val authCode = ServiceBookRepository.generateNewAuthCode()
                        try {
                            val fullPhoneParam = "7$phoneDigits"
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/authservicebookbot?start=auth_${authCode}_$fullPhoneParam"))
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            // ignore
                        }
                        onContinueTelegram()
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                SecondaryButton(
                    text = "Заполнить через Яндекс ID",
                    onClick = onContinueYandex
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "После подтверждения вы сразу перейдёте к добавлению авто",
                fontSize = 12.sp,
                color = TextTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun TelegramAuthScreen(
    isRegistration: Boolean = false,
    onSuccess: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var code by remember { mutableStateOf("") }
    var codeTextFieldValue by remember {
        mutableStateOf(TextFieldValue("", TextRange.Zero))
    }
    var isError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 20.dp)
    ) {
        TopBarHeader(showBack = true, onBackClick = onBack)

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(
                text = "Введите код",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Введите 4-значный код подтверждения из Telegram-бота ServiceBook.",
                fontSize = 15.sp,
                color = TextSecondary,
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Action to launch real Telegram
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val authCode = ServiceBookRepository.activeAuthCode.ifBlank { ServiceBookRepository.generateNewAuthCode() }
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/authservicebookbot?start=auth_$authCode"))
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            // ignore
                        }
                    },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE9F0F8))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF2AABEE)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Открыть бота в Telegram",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Нажмите для перехода в диалог с ботом",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Код подтверждения",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (i in 0 until 4) {
                        val isCurrentCell = i == code.length
                        val isCellFilled = i < code.length
                        val digit = code.getOrNull(i)?.toString() ?: ""

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(InputBackground)
                                .border(
                                    width = if (isError) 1.5.dp else if (isCurrentCell) 2.dp else 1.dp,
                                    color = when {
                                        isError -> RedDanger
                                        isCurrentCell -> NavyPrimary
                                        isCellFilled -> NavyPrimary.copy(alpha = 0.6f)
                                        else -> BorderStroke
                                    },
                                    shape = RoundedCornerShape(16.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (digit.isNotEmpty()) {
                                Text(
                                    text = digit,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isError) RedDanger else TextPrimary
                                )
                            } else if (isCurrentCell) {
                                Box(
                                    modifier = Modifier
                                        .width(16.dp)
                                        .height(2.5.dp)
                                        .background(NavyPrimary, RoundedCornerShape(2.dp))
                                )
                            } else {
                                Text(
                                    text = "—",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = TextTertiary
                                )
                            }
                        }
                    }
                }

                BasicTextField(
                    value = codeTextFieldValue,
                    onValueChange = { newTfv ->
                        val digits = newTfv.text.filter { it.isDigit() }.take(4)
                        code = digits
                        codeTextFieldValue = TextFieldValue(digits, TextRange(digits.length))
                        isError = false
                    },
                    cursorBrush = SolidColor(Color.Transparent),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    textStyle = TextStyle(color = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                )
            }

            if (isError) {
                Text(
                    text = "Неверный код! Введите 4 цифры из сообщения бота в Telegram.",
                    color = RedDanger,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                )
            } else {
                Text(
                    text = "Введите 4-значный код из сообщения бота",
                    color = TextTertiary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            PrimaryButton(
                text = "Подтвердить",
                enabled = code.length == 4,
                onClick = {
                    if (ServiceBookRepository.verifyAuthCode(code)) {
                        isError = false
                        if (isRegistration) {
                            ServiceBookRepository.completeRegistrationAndLogin()
                        } else {
                            ServiceBookRepository.completeLogin(ServiceBookRepository.userProfile.value.phone)
                        }
                        onSuccess()
                    } else {
                        isError = true
                    }
                }
            )

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "Код действует 5 минут.\nЕсли вы не получили код, нажмите «Открыть бота в Telegram» выше.",
                fontSize = 12.sp,
                color = TextTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun YandexAuthScreen(
    onFoundAccount: () -> Unit,
    onFirstEntry: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val openYandexBrowser = {
        try {
            val yandexAuthUri = Uri.parse("https://oauth.yandex.ru/authorize?response_type=token&client_id=f2a2a3573a88413fab17c67ecc095622")
            val intent = Intent(Intent.ACTION_VIEW, yandexAuthUri)
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://passport.yandex.ru/auth")))
            } catch (_: Exception) {}
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 20.dp)
    ) {
        TopBarHeader(
            title = "Вернуться в ServiceBook",
            showBack = true,
            onBackClick = onBack
        )

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(
                text = "Вход через Яндекс ID",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Авторизация в вашем Яндекс-аккаунте",
                fontSize = 14.sp,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(24.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFC3F1D)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Я",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Страница Яндекса открыта",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Войдите под вашим Яндекс-аккаунтом в браузере. После входа нажмите кнопку «Продолжить» ниже для перехода в ServiceBook.",
                        fontSize = 14.sp,
                        color = TextSecondary,
                        lineHeight = 22.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            PrimaryButton(
                text = "Открыть авторизацию Яндекс ID",
                onClick = openYandexBrowser
            )

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "При входе создаётся защищённая сессия на вашем устройстве.",
                fontSize = 12.sp,
                color = TextTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun CheckDataScreen(
    onConfirm: () -> Unit,
    onBack: () -> Unit
) {
    val savedProfile = ServiceBookRepository.userProfile.value
    var firstName by remember { mutableStateOf(savedProfile.firstName) }
    var lastName by remember { mutableStateOf(savedProfile.lastName) }
    var birthDateDigits by remember { mutableStateOf(savedProfile.birthDate.filter { it.isDigit() }) }
    val phone = savedProfile.phone.ifBlank { "+7 (999) 123-45-67" }

    val isFirstNameValid = ValidationUtils.isValidName(firstName)
    val isLastNameValid = ValidationUtils.isValidName(lastName)
    val isBirthDateValid = ValidationUtils.isValidDateDigits(birthDateDigits)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        TopBarHeader(showBack = true, onBackClick = onBack)

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(
                text = "Проверьте данные",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Имя и фамилию можно изменить.\nТелефон получен из Яндекса.",
                fontSize = 15.sp,
                color = TextSecondary,
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(24.dp))

            CustomInputField(
                label = "Имя * · можно изменить",
                value = firstName,
                placeholder = "Введите имя",
                onlyLetters = true,
                isError = firstName.isNotBlank() && !isFirstNameValid,
                errorMessage = "Только буквы, минимум 2 символа",
                onValueChange = { firstName = it }
            )
            Spacer(modifier = Modifier.height(14.dp))

            CustomInputField(
                label = "Фамилия * · можно изменить",
                value = lastName,
                placeholder = "Введите фамилию",
                onlyLetters = true,
                isError = lastName.isNotBlank() && !isLastNameValid,
                errorMessage = "Только буквы, минимум 2 символа",
                onValueChange = { lastName = it }
            )
            Spacer(modifier = Modifier.height(14.dp))

            CustomInputField(
                label = "Дата рождения *",
                value = birthDateDigits,
                placeholder = "ДД.ММ.ГГГГ",
                onlyDigits = true,
                maxLength = 8,
                visualTransformation = DateVisualTransformation(),
                isError = birthDateDigits.isNotBlank() && !isBirthDateValid,
                errorMessage = "Укажите реальную дату рождения",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                onValueChange = { birthDateDigits = it }
            )
            Spacer(modifier = Modifier.height(14.dp))

            CustomInputField(
                label = "Телефон · только чтение",
                value = phone,
                readOnly = true,
                onValueChange = {}
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Телефон нельзя изменить в ServiceBook.\nПродолжая, принимаю условия сервиса и политику конфиденциальности.",
                fontSize = 12.sp,
                color = TextTertiary,
                lineHeight = 16.sp
            )

            Spacer(modifier = Modifier.height(32.dp))

            PrimaryButton(
                text = "Всё верно — создать аккаунт",
                enabled = isFirstNameValid && isLastNameValid && isBirthDateValid,
                onClick = {
                    val fullBirth = ValidationUtils.formatDigitsToDate(birthDateDigits)
                    ServiceBookRepository.prepareRegistration(firstName, lastName, fullBirth, phone)
                    ServiceBookRepository.completeRegistrationAndLogin()
                    onConfirm()
                }
            )
        }
    }
}

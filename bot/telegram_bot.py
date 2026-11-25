import json
import os
import random
import time
import urllib.parse
import urllib.request

# Токен бота от @BotFather
BOT_TOKEN = os.getenv("BOT_TOKEN", "").strip()
API_URL = f"https://api.telegram.org/bot{BOT_TOKEN}" if BOT_TOKEN else ""
# Прокси на порту 10809 (v2ray/xray HTTP proxy) для обхода блокировок РКН к api.telegram.org
PROXY_URL = os.getenv("TELEGRAM_PROXY_URL", "").strip()
# Файл сессий для хранения подтвержденных номеров и кодов
SESSIONS_FILE = os.path.join(os.path.dirname(__file__), "auth_sessions.json")

# URL веб-страницы GitHub Pages для бесшовного редиректа обратно в Android-приложение
APP_REDIRECT_URL = "https://gsaryann.github.io/servicebook/"

def get_app_button():
    return {
        "inline_keyboard": [
            [{"text": "🚗 Открыть ServiceBook", "url": APP_REDIRECT_URL}]
        ]
    }

# Временные ожидающие запросы из диплинков приложения: {chat_id: {"code": code, "expected_phone": expected_phone}}
PENDING_REQUESTS = {}

def normalize_phone(phone_str: str) -> str:
    """Оставляет последние 10 цифр номера для надёжного сравнения."""
    if not phone_str:
        return ""
    digits = "".join(ch for ch in str(phone_str) if ch.isdigit())
    if len(digits) >= 10:
        return digits[-10:]
    return digits

def format_phone_display(phone_str: str) -> str:
    """Форматирует номер для красивого отображения в сообщениях."""
    if not phone_str:
        return ""
    digits = "".join(ch for ch in str(phone_str) if ch.isdigit())
    if len(digits) == 10:
        return f"+7 ({digits[:3]}) {digits[3:6]}-{digits[6:8]}-{digits[8:]}"
    elif len(digits) == 11 and (digits.startswith("7") or digits.startswith("8")):
        d = digits[1:]
        return f"+7 ({d[:3]}) {d[3:6]}-{d[6:8]}-{d[8:]}"
    return str(phone_str)

def load_sessions() -> dict:
    if os.path.exists(SESSIONS_FILE):
        try:
            with open(SESSIONS_FILE, "r", encoding="utf-8") as f:
                return json.load(f)
        except Exception:
            return {}
    return {}

def save_sessions(sessions: dict):
    try:
        with open(SESSIONS_FILE, "w", encoding="utf-8") as f:
            json.dump(sessions, f, ensure_ascii=False, indent=2)
    except Exception as e:
        print(f"[Ошибка сохранения сессий]: {e}")

def setup_proxy():
    if PROXY_URL:
        proxy_handler = urllib.request.ProxyHandler({
            "http": PROXY_URL,
            "https": PROXY_URL
        })
        opener = urllib.request.build_opener(proxy_handler)
        urllib.request.install_opener(opener)
        print(f"[Прокси] Используется прокси: {PROXY_URL}")

def make_request(method: str, params: dict = None) -> dict:
    url = f"{API_URL}/{method}"
    headers = {"Content-Type": "application/json"}
    data = json.dumps(params or {}).encode("utf-8")
    req = urllib.request.Request(url, data=data, headers=headers)
    timeout_val = 35 if (params and "timeout" in params) else 15
    try:
        with urllib.request.urlopen(req, timeout=timeout_val) as response:
            return json.loads(response.read().decode("utf-8"))
    except Exception as e:
        err_str = str(e)
        if "10060" in err_str or "timed out" in err_str.lower():
            print("[Блокировка РКН / Ошибка 10060]: Провайдер блокирует прямое HTTPS-подключение к api.telegram.org.")
            print("👉 Решение: Убедитесь, что v2ray/xray работает на порту 10808.")
        else:
            # Never print exception text: urllib errors can contain the bot-token URL.
            print(f"[Ошибка запроса {method}]: {type(e).__name__}")
        return {}

def send_message(chat_id: int, text: str, reply_markup: dict = None):
    payload = {
        "chat_id": chat_id,
        "text": text,
        "parse_mode": "HTML"
    }
    if reply_markup:
        payload["reply_markup"] = reply_markup
    return make_request("sendMessage", payload)

def run_bot():
    if not BOT_TOKEN:
        raise RuntimeError("BOT_TOKEN is not set. Configure it as an environment variable.")
    setup_proxy()

    print("=" * 60)
    print("ServiceBook Telegram Auth Bot запущен...")
    print("Бот: @authservicebookbot")
    print("=" * 60)

    last_update_id = 0
    sessions = load_sessions()

    while True:
        try:
            updates = make_request("getUpdates", {"offset": last_update_id + 1, "timeout": 20})
            if not updates or not updates.get("ok"):
                time.sleep(2)
                continue

            for update in updates.get("result", []):
                last_update_id = update["update_id"]

                if "message" not in update:
                    continue

                msg = update["message"]
                chat_id = msg["chat"]["id"]
                user_first_name = msg.get("from", {}).get("first_name", "Пользователь")

                # 1. Команда /reset или сброс привязки
                if "text" in msg and msg["text"].strip().lower() in ["/reset", "сброс", "/clear"]:
                    sessions.pop(str(chat_id), None)
                    PENDING_REQUESTS.pop(chat_id, None)
                    save_sessions(sessions)
                    send_message(
                        chat_id,
                        "🔄 <b>Привязка аккаунта сброшена.</b>\n\nТеперь вы можете подтвердить новый номер телефона через приложение ServiceBook.",
                        {"remove_keyboard": True}
                    )
                    continue

                # 2. Если пользователь отправил /start
                if "text" in msg and msg["text"].startswith("/start"):
                    parts = msg["text"].strip().split()
                    
                    has_app_payload = False
                    code = None
                    expected_phone = None

                    if len(parts) > 1:
                        param = parts[1]
                        if param.startswith("auth_"):
                            payload = param.removeprefix("auth_")
                            subparts = payload.split("_")
                            code = subparts[0]
                            if len(subparts) > 1:
                                expected_phone = subparts[1]
                            if code.isdigit() and len(code) == 4:
                                has_app_payload = True
                        elif param.isdigit() and len(param) == 4:
                            code = param
                            has_app_payload = True

                    # А. Обычный /start без параметров из приложения (пользователь просто открыл бота)
                    if not has_app_payload:
                        PENDING_REQUESTS.pop(chat_id, None)
                        if str(chat_id) in sessions and sessions[str(chat_id)].get("verified"):
                            # Пользователь уже подтвержден: выдаём свежий код для входа
                            fresh_code = str(random.randint(1000, 9999))
                            sessions[str(chat_id)]["code"] = fresh_code
                            save_sessions(sessions)

                            ready_text = (
                                f"🚗 <b>Вход в ServiceBook</b>\n\n"
                                f"Здравствуйте, {user_first_name}!\n"
                                "Ваш Telegram-аккаунт подтверждён.\n\n"
                                "Ваш проверочный код для входа:\n"
                                f"🔢 <b><pre>{fresh_code}</pre></b>\n\n"
                                "Введите этот код в приложении на экране подтверждения.\n\n"
                                "<i>(Если хотите привязать другой номер, отправьте /reset)</i>"
                            )
                            send_message(chat_id, ready_text, get_app_button())
                            print(f"[{user_first_name}] Обычный /start. Выдан код {fresh_code}.")
                        else:
                            info_text = (
                                "🚗 <b>ServiceBook — Электронная сервисная книжка</b>\n\n"
                                "Этот бот используется для подтверждения номера телефона и входа в мобильное приложение <b>ServiceBook</b>.\n\n"
                                "📲 <b>Как войти:</b>\n"
                                "1. Откройте приложение <b>ServiceBook</b> на телефоне.\n"
                                "2. Введите ваш номер и нажмите <b>«Получить код в Telegram»</b>.\n"
                                "3. Вы будете автоматически перенаправлены в этот чат для подтверждения."
                            )
                            send_message(chat_id, info_text, {"remove_keyboard": True})
                            print(f"[{user_first_name}] Запустил бота без приложения. Показана подсказка.")
                        continue

                    # Б. Переход из приложения с параметрами:
                    # Если этот аккаунт уже был подтвержден ранее:
                    if str(chat_id) in sessions and sessions[str(chat_id)].get("verified"):
                        saved = sessions[str(chat_id)]
                        saved_phone = saved.get("phone", "")
                        PENDING_REQUESTS.pop(chat_id, None)

                        # СВЕРКА НОМЕРА: если из приложения передан номер, проверяем совпадение
                        if expected_phone and normalize_phone(saved_phone) != normalize_phone(expected_phone):
                            mismatch_text = (
                                "❌ <b>Несовпадение аккаунта Telegram</b>\n\n"
                                "Номер телефона этого Telegram-аккаунта не совпадает с номером, указанным в приложении ServiceBook.\n\n"
                                "🔒 <b>В целях безопасности проверочный код не выдан.</b>\n\n"
                                "<b>Как войти:</b>\n"
                                "• Перейдите по ссылке авторизации с Telegram-аккаунта, на который оформлен номер из приложения;\n"
                                "• Либо вернитесь в приложение ServiceBook и укажите номер вашего текущего Telegram-аккаунта;\n"
                                "• Если вы сменили номер телефона, отправьте команду /reset."
                            )
                            send_message(chat_id, mismatch_text, {"remove_keyboard": True})
                            print(f"[{user_first_name}] БЛОКИРОВКА /start: несовпадение номеров")
                            continue

                        # Номера совпали — сохраняем и выдаём код
                        sessions[str(chat_id)]["code"] = code
                        save_sessions(sessions)

                        already_text = (
                            "✅ <b>Номер телефона подтверждён!</b>\n\n"
                            "Ваш проверочный код для входа в ServiceBook:\n"
                            f"🔢 <b><pre>{code}</pre></b>\n\n"
                            "Введите этот код в приложении на экране подтверждения."
                        )
                        send_message(chat_id, already_text, get_app_button())
                        print(f"[{user_first_name}] Переход из приложения. Номер совпал, выдан код {code}.")
                        continue

                    # В. Переход из приложения, но номер ещё не подтверждён — сохраняем ожидание и просим контакт
                    PENDING_REQUESTS[chat_id] = {
                        "code": code,
                        "expected_phone": expected_phone,
                        "timestamp": time.time()
                    }
                    auth_text = (
                        f"🚗 <b>Вход в ServiceBook</b>\n\n"
                        f"Здравствуйте, {user_first_name}!\n"
                        "Вы запросили код для входа в приложение ServiceBook.\n\n"
                        "Для подтверждения личности нажмите кнопку <b>«📱 Подтвердить номер телефона»</b> внизу экрана 👇"
                    )
                    keyboard = {
                        "keyboard": [
                            [{"text": "📱 Подтвердить номер телефона", "request_contact": True}]
                        ],
                        "resize_keyboard": True,
                        "one_time_keyboard": True
                    }
                    send_message(chat_id, auth_text, keyboard)
                    print(f"[{user_first_name}] Перешёл из приложения. Ожидаем номер телефона...")

                # 3. Пользователь нажал кнопку и отправил свой контакт
                elif "contact" in msg:
                    contact = msg["contact"]
                    phone = contact.get("phone_number", "")
                    if not phone.startswith("+"):
                        phone = "+" + phone

                    req = PENDING_REQUESTS.pop(chat_id, {})
                    code = req.get("code") or str(random.randint(1000, 9999))
                    expected_phone = req.get("expected_phone")

                    # СВЕРКА НОМЕРА ПРИ ОТПРАВКЕ КОНТАКТА
                    if expected_phone and normalize_phone(phone) != normalize_phone(expected_phone):
                        fail_text = (
                            "❌ <b>Несовпадение аккаунта Telegram</b>\n\n"
                            "Номер телефона этого Telegram-аккаунта не совпадает с номером, указанным в приложении ServiceBook.\n\n"
                            "🔒 <b>В целях безопасности проверочный код не выдан.</b>\n\n"
                            "<b>Что нужно сделать:</b>\n"
                            "1. Вернитесь в приложение ServiceBook.\n"
                            "2. Укажите правильный номер телефона, к которому привязан ваш текущий Telegram-аккаунт."
                        )
                        send_message(chat_id, fail_text, {"remove_keyboard": True})
                        print(f"[{user_first_name}] ОТКЛОНЕНО: несовпадение номеров")
                        continue

                    sessions[str(chat_id)] = {
                        "phone": phone,
                        "first_name": contact.get("first_name", user_first_name),
                        "last_name": contact.get("last_name", ""),
                        "code": code,
                        "verified": True,
                        "timestamp": time.time()
                    }
                    save_sessions(sessions)

                    success_text = (
                        "✅ <b>Номер телефона успешно подтверждён!</b>\n\n"
                        "Ваш проверочный код для входа в ServiceBook:\n"
                        f"🔢 <b><pre>{code}</pre></b>\n\n"
                        "<i>Введите этот 4-значный код в приложении ServiceBook на экране подтверждения.</i>"
                    )
                    send_message(chat_id, success_text, get_app_button())
                    print(f"[УСПЕХ] Пользователь {user_first_name} ({phone}) подтвердил номер! Код: {code}")

                # 4. Пользователь написал текст после подтверждения номера
                elif str(chat_id) in sessions and sessions[str(chat_id)].get("verified"):
                    fresh_code = str(random.randint(1000, 9999))
                    sessions[str(chat_id)]["code"] = fresh_code
                    save_sessions(sessions)

                    verified_reminder = (
                        "✅ <b>Ваш Telegram-аккаунт подтверждён!</b>\n\n"
                        "Ваш проверочный код для входа:\n"
                        f"🔢 <b><pre>{fresh_code}</pre></b>\n\n"
                        "Введите этот код в приложении на экране подтверждения."
                    )
                    send_message(chat_id, verified_reminder, get_app_button())

                # 5. Пользователь написал текст до подтверждения номера
                elif "text" in msg:
                    not_verified_text = (
                        "⚠️ <b>Номер телефона ещё не подтверждён!</b>\n\n"
                        "Код входа выдаётся только после подтверждения номера.\n"
                        "Пожалуйста, нажмите кнопку <b>«📱 Подтвердить номер телефона»</b> внизу."
                    )
                    keyboard = {
                        "keyboard": [
                            [{"text": "📱 Подтвердить номер телефона", "request_contact": True}]
                        ],
                        "resize_keyboard": True,
                        "one_time_keyboard": True
                    }
                    send_message(chat_id, not_verified_text, keyboard)

        except Exception as e:
            print(f"[Ошибка в цикле бота]: {e}")
            time.sleep(3)

if __name__ == "__main__":
    run_bot()

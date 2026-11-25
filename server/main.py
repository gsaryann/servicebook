"""Local ServiceBook authentication API. Demo-ready; use HTTPS and a managed DB in production."""
from __future__ import annotations

import hashlib
import os
import secrets
import sqlite3
import time
from contextlib import contextmanager
from pathlib import Path
from typing import Literal

from dotenv import load_dotenv
from fastapi import Depends, FastAPI, Header, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

BASE_DIR = Path(__file__).resolve().parent
load_dotenv(BASE_DIR / ".env")
DB_PATH = Path(os.getenv("DATABASE_PATH", str(BASE_DIR / "servicebook_auth.sqlite3")))
BOT_SECRET = os.getenv("INTERNAL_BOT_SECRET", "").strip()
REQUEST_TTL = max(60, min(int(os.getenv("AUTH_REQUEST_TTL_SECONDS", "300")), 900))

app = FastAPI(title="ServiceBook Auth API", version="1.0.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],  # Local demo only. Restrict this before public deployment.
    allow_credentials=False,
    allow_methods=["GET", "POST"],
    allow_headers=["Content-Type", "X-Bot-Secret"],
)


@contextmanager
def db():
    DB_PATH.parent.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(DB_PATH, timeout=10)
    conn.row_factory = sqlite3.Row
    try:
        yield conn
        conn.commit()
    finally:
        conn.close()


def init_db() -> None:
    with db() as conn:
        conn.executescript("""
        PRAGMA journal_mode=WAL;
        CREATE TABLE IF NOT EXISTS users (
            phone TEXT PRIMARY KEY,
            telegram_user_id INTEGER NOT NULL UNIQUE,
            created_at INTEGER NOT NULL
        );
        CREATE TABLE IF NOT EXISTS auth_requests (
            request_id TEXT PRIMARY KEY,
            phone TEXT NOT NULL,
            mode TEXT NOT NULL CHECK(mode IN ('register','login')),
            status TEXT NOT NULL CHECK(status IN ('pending','approved','rejected','expired')),
            created_at INTEGER NOT NULL,
            expires_at INTEGER NOT NULL,
            telegram_user_id INTEGER,
            session_hash TEXT
        );
        CREATE INDEX IF NOT EXISTS idx_auth_requests_expiry ON auth_requests(expires_at);
        """)


@app.on_event("startup")
def startup() -> None:
    if not BOT_SECRET or len(BOT_SECRET) < 32:
        raise RuntimeError("Set INTERNAL_BOT_SECRET to a random value of at least 32 characters in server/.env")
    init_db()


def normalize_phone(value: str) -> str:
    digits = "".join(ch for ch in value if ch.isdigit())
    if len(digits) == 11 and digits[0] in "78":
        digits = digits[1:]
    if len(digits) != 10:
        raise HTTPException(status_code=422, detail="Введите корректный номер телефона")
    return digits


def require_bot(x_bot_secret: str | None = Header(default=None)) -> None:
    if not x_bot_secret or not secrets.compare_digest(x_bot_secret, BOT_SECRET):
        raise HTTPException(status_code=401, detail="Unauthorized")


class CreateAuthRequest(BaseModel):
    phone: str = Field(min_length=10, max_length=24)
    mode: Literal["register", "login"]


class AuthRequestOut(BaseModel):
    request_id: str
    bot_url: str
    expires_in: int


class BotApprove(BaseModel):
    request_id: str
    telegram_user_id: int
    contact_user_id: int | None = None
    contact_phone: str | None = None
    decision: Literal["approve", "reject"] = "approve"


@app.get("/health")
def health():
    return {"status": "ok", "service": "servicebook-auth"}


@app.post("/auth/requests", response_model=AuthRequestOut)
def create_auth_request(payload: CreateAuthRequest):
    phone = normalize_phone(payload.phone)
    now = int(time.time())
    request_id = secrets.token_urlsafe(24)
    with db() as conn:
        conn.execute("UPDATE auth_requests SET status='expired' WHERE status='pending' AND expires_at < ?", (now,))
        user = conn.execute("SELECT telegram_user_id FROM users WHERE phone=?", (phone,)).fetchone()
        if payload.mode == "register" and user:
            raise HTTPException(status_code=409, detail="Этот номер уже зарегистрирован. Выберите вход.")
        if payload.mode == "login" and not user:
            raise HTTPException(status_code=404, detail="Аккаунт с таким номером не найден.")
        conn.execute(
            "INSERT INTO auth_requests(request_id,phone,mode,status,created_at,expires_at) VALUES(?,?,?,'pending',?,?)",
            (request_id, phone, payload.mode, now, now + REQUEST_TTL),
        )
    return AuthRequestOut(
        request_id=request_id,
        bot_url=f"https://t.me/authservicebookbot?start=sb_{request_id}",
        expires_in=REQUEST_TTL,
    )


@app.get("/auth/requests/{request_id}")
def get_auth_status(request_id: str):
    with db() as conn:
        row = conn.execute(
            "SELECT status,expires_at,session_hash FROM auth_requests WHERE request_id=?",
            (request_id,),
        ).fetchone()
        if not row:
            raise HTTPException(status_code=404, detail="Запрос не найден")
        if row["status"] == "pending" and row["expires_at"] < int(time.time()):
            conn.execute("UPDATE auth_requests SET status='expired' WHERE request_id=?", (request_id,))
            return {"status": "expired"}
        if row["status"] == "approved":
            # Demo session is an opaque bearer token; hash is never returned from DB.
            # Token is returned exactly once from the in-memory completion cache below.
            token = COMPLETED_TOKENS.pop(request_id, None)
            if token:
                return {"status": "approved", "access_token": token}
            return {"status": "approved", "access_token": None}
        return {"status": row["status"]}


COMPLETED_TOKENS: dict[str, str] = {}


@app.get("/internal/auth/requests/{request_id}", dependencies=[Depends(require_bot)])
def get_request_for_bot(request_id: str):
    with db() as conn:
        row = conn.execute(
            "SELECT request_id,phone,mode,status,expires_at FROM auth_requests WHERE request_id=?",
            (request_id,),
        ).fetchone()
        if not row:
            raise HTTPException(status_code=404, detail="Запрос не найден")
        if row["status"] != "pending" or row["expires_at"] < int(time.time()):
            raise HTTPException(status_code=410, detail="Запрос истёк или уже обработан")
        user = conn.execute("SELECT telegram_user_id FROM users WHERE phone=?", (row["phone"],)).fetchone()
        return {
            "request_id": row["request_id"],
            "phone": row["phone"],
            "mode": row["mode"],
            "known_telegram_user_id": user["telegram_user_id"] if user else None,
            "expires_at": row["expires_at"],
        }


@app.post("/internal/auth/approve", dependencies=[Depends(require_bot)])
def approve_request(payload: BotApprove):
    now = int(time.time())
    with db() as conn:
        row = conn.execute(
            "SELECT phone,mode,status,expires_at FROM auth_requests WHERE request_id=?",
            (payload.request_id,),
        ).fetchone()
        if not row:
            raise HTTPException(status_code=404, detail="Запрос не найден")
        if row["status"] != "pending" or row["expires_at"] < now:
            conn.execute("UPDATE auth_requests SET status='expired' WHERE request_id=? AND status='pending'", (payload.request_id,))
            raise HTTPException(status_code=410, detail="Запрос истёк или уже обработан")
        if payload.decision == "reject":
            conn.execute("UPDATE auth_requests SET status='rejected' WHERE request_id=?", (payload.request_id,))
            return {"status": "rejected"}

        user = conn.execute("SELECT telegram_user_id FROM users WHERE phone=?", (row["phone"],)).fetchone()
        if row["mode"] == "register":
            if payload.contact_user_id != payload.telegram_user_id or not payload.contact_phone:
                raise HTTPException(status_code=403, detail="Поделитесь собственным контактом Telegram")
            if normalize_phone(payload.contact_phone) != row["phone"]:
                raise HTTPException(status_code=403, detail="Номер Telegram не совпадает с номером регистрации")
            if user:
                raise HTTPException(status_code=409, detail="Номер уже зарегистрирован")
            try:
                conn.execute(
                    "INSERT INTO users(phone,telegram_user_id,created_at) VALUES(?,?,?)",
                    (row["phone"], payload.telegram_user_id, now),
                )
            except sqlite3.IntegrityError:
                raise HTTPException(status_code=409, detail="Этот Telegram-аккаунт уже привязан")
        else:
            if not user or user["telegram_user_id"] != payload.telegram_user_id:
                raise HTTPException(status_code=403, detail="Telegram-аккаунт не привязан к этому номеру")

        token = secrets.token_urlsafe(32)
        token_hash = hashlib.sha256(token.encode()).hexdigest()
        conn.execute(
            "UPDATE auth_requests SET status='approved',telegram_user_id=?,session_hash=? WHERE request_id=?",
            (payload.telegram_user_id, token_hash, payload.request_id),
        )
        COMPLETED_TOKENS[payload.request_id] = token
    return {"status": "approved"}


@app.post("/internal/auth/reject", dependencies=[Depends(require_bot)])
def reject_request(payload: dict):
    request_id = str(payload.get("request_id", ""))
    with db() as conn:
        result = conn.execute(
            "UPDATE auth_requests SET status='rejected' WHERE request_id=? AND status='pending' AND expires_at>=?",
            (request_id, int(time.time())),
        )
        if result.rowcount != 1:
            raise HTTPException(status_code=404, detail="Активный запрос не найден")
    return {"status": "rejected"}

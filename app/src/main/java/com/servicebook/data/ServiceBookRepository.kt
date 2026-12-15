package com.servicebook.data

import android.content.Context
import android.content.SharedPreferences
import com.servicebook.model.AttachmentDraft
import com.servicebook.model.Car
import com.servicebook.model.DocumentItem
import com.servicebook.model.MaintenanceReminder
import com.servicebook.model.NoteItem
import com.servicebook.model.ServiceRecord
import com.servicebook.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class LoginResult {
    SUCCESS,
    DRAFT_RESTORED,
    NEED_PROFILE
}

data class PendingAuthSession(
    val requestId: String,
    val botUrl: String,
    val phone: String,
    val mode: String,
    val expiresIn: Int,
    val deadlineMs: Long,
    val clientToken: String
)

object ServiceBookRepository {

    private const val PREFS_NAME = "servicebook_prefs"
    private const val KEY_IS_LOGGED_IN = "is_logged_in"
    private const val KEY_LAST_PHONE = "last_active_phone"
    private const val KEY_AUTH_SESSION_TOKEN = "auth_session_token"
    private const val KEY_YANDEX_ACCESS_TOKEN = "yandex_access_token"
    private const val KEY_AUTH_PROVIDER = "auth_provider"

    private var sharedPrefs: SharedPreferences? = null
    private var appContext: Context? = null
    var clock: () -> LocalDate = { LocalDate.now() }

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _cars = MutableStateFlow<List<Car>>(emptyList())
    val cars: StateFlow<List<Car>> = _cars.asStateFlow()

    private val _activeCarId = MutableStateFlow("car-1")
    val activeCarId: StateFlow<String> = _activeCarId.asStateFlow()

    private val _car = MutableStateFlow(Car("", "", 0, "", 0))
    val car: StateFlow<Car> = _car.asStateFlow()

    private val _userProfile = MutableStateFlow(UserProfile("", "", "", ""))
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    private var allRecords = mutableListOf<ServiceRecord>()
    private var allReminders = mutableListOf<MaintenanceReminder>()
    private var allDocuments = mutableListOf<DocumentItem>()
    private var allNotes = mutableListOf<NoteItem>()

    private val _records = MutableStateFlow<List<ServiceRecord>>(emptyList())
    val records: StateFlow<List<ServiceRecord>> = _records.asStateFlow()

    private val _reminders = MutableStateFlow<List<MaintenanceReminder>>(emptyList())
    val reminders: StateFlow<List<MaintenanceReminder>> = _reminders.asStateFlow()

    private val _documents = MutableStateFlow<List<DocumentItem>>(emptyList())
    val documents: StateFlow<List<DocumentItem>> = _documents.asStateFlow()

    private val _notes = MutableStateFlow<List<NoteItem>>(emptyList())
    val notes: StateFlow<List<NoteItem>> = _notes.asStateFlow()

    private var allChecklistCheckedIds = mutableSetOf<String>()
    private val _checkedChecklistIds = MutableStateFlow<Set<String>>(emptySet())
    val checkedChecklistIds: StateFlow<Set<String>> = _checkedChecklistIds.asStateFlow()

    private val _linkedAuthProviders = MutableStateFlow<Set<String>>(emptySet())
    val linkedAuthProviders: StateFlow<Set<String>> = _linkedAuthProviders.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(true)
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private fun syncActiveCarFlows() {
        val list = _cars.value
        val active = list.firstOrNull { it.id == _activeCarId.value } ?: list.firstOrNull()
        val activeId = if (active != null) {
            _activeCarId.value = active.id
            _car.value = active
            active.id
        } else {
            _activeCarId.value = "car-1"
            _car.value = Car("", "", 0, "", 0)
            "car-1"
        }
        _records.value = allRecords.filter { it.carId == activeId }
        _reminders.value = allReminders.filter { it.carId == activeId }
        _documents.value = allDocuments.filter { it.carId == activeId }
        _notes.value = allNotes.filter { it.carId == activeId }
        val cycle = com.servicebook.ui.screens.seasonCycleId(clock())
        val prefix = "$activeId:$cycle:"
        _checkedChecklistIds.value = allChecklistCheckedIds
            .filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix) }
            .toSet()
    }

    fun toggleChecklistItem(itemId: String) {
        val cycle = com.servicebook.ui.screens.seasonCycleId(clock())
        val scopedKey = "${_activeCarId.value}:$cycle:$itemId"
        if (!allChecklistCheckedIds.add(scopedKey)) {
            allChecklistCheckedIds.remove(scopedKey)
        }
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    fun findRecordForDocument(docId: String): ServiceRecord? {
        val activeId = _activeCarId.value
        val direct = allRecords.firstOrNull {
            it.carId == activeId && (it.receiptDocId == docId || docId in it.attachmentDocIds)
        }
        if (direct != null) return direct
        val doc = allDocuments.firstOrNull { it.id == docId } ?: return null
        if (!doc.filePath.isNullOrBlank()) {
            return allRecords.firstOrNull { it.carId == activeId && it.receiptFilePath == doc.filePath }
        }
        return null
    }

    fun getDocumentsForRecord(record: ServiceRecord): List<DocumentItem> {
        val ids = buildList {
            record.attachmentDocIds.forEach { if (it.isNotBlank() && it !in this) add(it) }
            record.receiptDocId?.takeIf { it.isNotBlank() && it !in this }?.let { add(it) }
        }
        if (ids.isEmpty()) return emptyList()
        val byId = allDocuments.associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }

    fun getPhoneKey(phone: String): String {
        val digits = phone.filter { it.isDigit() }
        return if (digits.length >= 10) digits.takeLast(10) else digits
    }

    fun isPhoneRegistered(rawPhoneDigits: String): Boolean {
        val key = getPhoneKey(rawPhoneDigits)
        if (key.length != 10) return false
        val prefs = sharedPrefs ?: return false
        return prefs.contains("account_$key")
    }

    fun initForTesting(prefs: SharedPreferences) {
        sharedPrefs = prefs
        _isLoggedIn.value = false
        _userProfile.value = UserProfile("", "", "", "")
        _cars.value = emptyList()
        _activeCarId.value = "car-1"
        allRecords = mutableListOf()
        allDocuments = mutableListOf()
        allReminders = mutableListOf()
        allNotes = mutableListOf()
        allChecklistCheckedIds = mutableSetOf()
        _car.value = Car("", "", 0, "", 0)
        _records.value = emptyList()
        _documents.value = emptyList()
        _reminders.value = emptyList()
        _notes.value = emptyList()
        _checkedChecklistIds.value = emptySet()
        _linkedAuthProviders.value = emptySet()
        _notificationsEnabled.value = true
    }

    fun saveRegistrationDraft(firstName: String, lastName: String, birthDate: String, phone: String) {
        val prefs = sharedPrefs ?: return
        val key = getPhoneKey(phone)
        if (key.isBlank()) return
        val draftObj = JSONObject().apply {
            put("firstName", firstName.trim())
            put("lastName", lastName.trim())
            put("birthDate", birthDate.trim())
            put("phone", phone.trim())
            put("savedAt", System.currentTimeMillis())
        }
        prefs.edit().putString("draft_registration_$key", draftObj.toString()).apply()
    }

    fun getRegistrationDraft(phone: String): UserProfile? {
        val prefs = sharedPrefs ?: return null
        val key = getPhoneKey(phone)
        if (key.isBlank()) return null
        val jsonStr = prefs.getString("draft_registration_$key", null) ?: return null
        return try {
            val obj = JSONObject(jsonStr)
            val first = obj.optString("firstName", "").trim()
            val last = obj.optString("lastName", "").trim()
            val birth = obj.optString("birthDate", "").trim()
            val ph = obj.optString("phone", phone).trim()
            if (first.isNotBlank() || last.isNotBlank()) {
                UserProfile(first, last, birth, ph)
            } else null
        } catch (_: Exception) {
            null
        }
    }

    fun clearRegistrationDraft(phone: String) {
        val prefs = sharedPrefs ?: return
        val key = getPhoneKey(phone)
        if (key.isBlank()) return
        prefs.edit().remove("draft_registration_$key").apply()
    }

    fun savePendingAuth(
        requestId: String,
        botUrl: String,
        phone: String,
        mode: String,
        expiresIn: Int,
        clientToken: String
    ) {
        val prefs = sharedPrefs ?: return
        val deadlineMs = System.currentTimeMillis() + expiresIn.coerceAtLeast(1) * 1_000L
        prefs.edit().apply {
            putString("pending_auth_request_id", requestId)
            putString("pending_auth_bot_url", botUrl)
            putString("pending_auth_phone", phone)
            putString("pending_auth_mode", mode)
            putInt("pending_auth_expires_in", expiresIn)
            putLong("pending_auth_deadline_ms", deadlineMs)
            putString("pending_auth_client_token", clientToken)
            apply()
        }
    }

    fun getPendingAuth(): PendingAuthSession? {
        val prefs = sharedPrefs ?: return null
        val requestId = prefs.getString("pending_auth_request_id", null) ?: return null
        val deadlineMs = prefs.getLong("pending_auth_deadline_ms", 0L)
        if (deadlineMs <= System.currentTimeMillis()) {
            clearPendingAuth()
            return null
        }
        val botUrl = prefs.getString("pending_auth_bot_url", "") ?: ""
        val phone = prefs.getString("pending_auth_phone", "") ?: ""
        val mode = prefs.getString("pending_auth_mode", "login") ?: "login"
        val expiresIn = prefs.getInt("pending_auth_expires_in", 300)
        val clientToken = prefs.getString("pending_auth_client_token", "") ?: ""
        return PendingAuthSession(requestId, botUrl, phone, mode, expiresIn, deadlineMs, clientToken)
    }

    fun clearPendingAuth() {
        val prefs = sharedPrefs ?: return
        prefs.edit().apply {
            remove("pending_auth_request_id")
            remove("pending_auth_bot_url")
            remove("pending_auth_phone")
            remove("pending_auth_mode")
            remove("pending_auth_expires_in")
            remove("pending_auth_deadline_ms")
            remove("pending_auth_client_token")
            apply()
        }
    }

    fun getOrCreateAuthAttemptToken(phone: String, mode: String): String {
        val phoneKey = getPhoneKey(phone)
        val prefs = sharedPrefs
        if (prefs != null) {
            val savedToken = prefs.getString("attempt_auth_token", null)
            val savedPhone = prefs.getString("attempt_auth_phone_key", null)
            val savedMode = prefs.getString("attempt_auth_mode", null)
            val savedAt = prefs.getLong("attempt_auth_created_at", 0L)
            if (!savedToken.isNullOrBlank() &&
                savedPhone == phoneKey &&
                savedMode == mode &&
                System.currentTimeMillis() - savedAt < 300_000L
            ) {
                return savedToken
            }
        }
        val newToken = java.util.UUID.randomUUID().toString()
        prefs?.edit()?.apply {
            putString("attempt_auth_token", newToken)
            putString("attempt_auth_phone_key", phoneKey)
            putString("attempt_auth_mode", mode)
            putLong("attempt_auth_created_at", System.currentTimeMillis())
            apply()
        }
        return newToken
    }

    fun clearAuthAttemptToken() {
        val prefs = sharedPrefs ?: return
        prefs.edit().apply {
            remove("attempt_auth_token")
            remove("attempt_auth_phone_key")
            remove("attempt_auth_mode")
            remove("attempt_auth_created_at")
            apply()
        }
    }

    fun saveAuthSessionToken(token: String) {
        if (token.isBlank()) return
        sharedPrefs?.edit()?.putString(KEY_AUTH_SESSION_TOKEN, token)?.apply()
        saveAuthProvider("telegram")
    }

    fun getAuthSessionToken(): String? =
        sharedPrefs?.getString(KEY_AUTH_SESSION_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun clearAuthSessionToken() {
        sharedPrefs?.edit()?.remove(KEY_AUTH_SESSION_TOKEN)?.apply()
    }

    fun saveYandexAccessToken(token: String) {
        if (token.isBlank()) return
        sharedPrefs?.edit()?.putString(KEY_YANDEX_ACCESS_TOKEN, token)?.apply()
    }

    fun getYandexAccessToken(): String? =
        sharedPrefs?.getString(KEY_YANDEX_ACCESS_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun clearYandexAccessToken() {
        sharedPrefs?.edit()?.remove(KEY_YANDEX_ACCESS_TOKEN)?.apply()
    }

    fun saveAuthProvider(provider: String) {
        val normalized = provider.trim().lowercase()
        if (normalized.isBlank()) return
        sharedPrefs?.edit()?.putString(KEY_AUTH_PROVIDER, normalized)?.apply()
        _linkedAuthProviders.value = _linkedAuthProviders.value + normalized
        if (_isLoggedIn.value) {
            saveCurrentAccount()
        }
    }

    fun getAuthProvider(): String? =
        sharedPrefs?.getString(KEY_AUTH_PROVIDER, null)?.takeIf { it.isNotBlank() }

    fun init(context: Context) {
        appContext = context.applicationContext
        MileageNotificationHelper.createChannel(appContext!!)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sharedPrefs = prefs

        val loggedIn = prefs.getBoolean(KEY_IS_LOGGED_IN, false)
        val lastPhone = prefs.getString(KEY_LAST_PHONE, "") ?: ""

        if (loggedIn && lastPhone.isNotBlank()) {
            val loaded = loadAccountByPhone(lastPhone)
            _isLoggedIn.value = loaded
        } else {
            _isLoggedIn.value = false
            _userProfile.value = UserProfile("", "", "", "")
            _car.value = Car("", "", 0, "", 0)
            _records.value = emptyList()
            _documents.value = emptyList()
            _reminders.value = emptyList()
        }
    }

    fun loadAccountByPhone(phone: String): Boolean {
        val key = getPhoneKey(phone)
        val prefs = sharedPrefs ?: return false
        val jsonStr = prefs.getString("account_$key", null) ?: return false

        return try {
            val userObj = JSONObject(jsonStr)
            val first = userObj.optString("firstName", "")
            val last = userObj.optString("lastName", "")
            val birth = userObj.optString("birthDate", "")
            val fullPhone = userObj.optString("phone", phone)
            _userProfile.value = UserProfile(first, last, birth, fullPhone)

            parseAccountDetails(userObj)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun parseAccountDetails(userObj: JSONObject) {
        val loadedCars = mutableListOf<Car>()
        val carsArray = userObj.optJSONArray("cars")
        if (carsArray != null) {
            for (i in 0 until carsArray.length()) {
                val cObj = carsArray.optJSONObject(i) ?: continue
                val brand = cObj.optString("brand", "")
                val model = cObj.optString("model", "")
                if (brand.isNotBlank() || model.isNotBlank()) {
                    loadedCars.add(
                        Car(
                            brand = brand,
                            model = model,
                            year = cObj.optInt("year", 2020),
                            engine = cObj.optString("engine", ""),
                            mileage = cObj.optInt("mileage", 0),
                            id = cObj.optString("id", "car-${i + 1}").ifBlank { "car-${i + 1}" }
                        )
                    )
                }
            }
        }
        if (loadedCars.isEmpty()) {
            val carObj = userObj.optJSONObject("car")
            if (carObj != null) {
                val brand = carObj.optString("brand", "")
                val model = carObj.optString("model", "")
                val year = carObj.optInt("year", 2020)
                val engine = carObj.optString("engine", "")
                val mileage = carObj.optInt("mileage", 0)
                if (brand.isNotBlank() || model.isNotBlank()) {
                    loadedCars.add(
                        Car(
                            brand = brand,
                            model = model,
                            year = year,
                            engine = engine,
                            mileage = mileage,
                            id = carObj.optString("id", "car-1").ifBlank { "car-1" }
                        )
                    )
                }
            }
        }
        _cars.value = loadedCars
        val savedActiveId = userObj.optString("activeCarId", "")
        _activeCarId.value = if (loadedCars.any { it.id == savedActiveId }) {
            savedActiveId
        } else {
            loadedCars.firstOrNull()?.id ?: "car-1"
        }

        val recList = mutableListOf<ServiceRecord>()
        val recArray = userObj.optJSONArray("records")
        if (recArray != null) {
            for (i in 0 until recArray.length()) {
                val r = recArray.getJSONObject(i)
                recList.add(
                    ServiceRecord(
                        id = r.getString("id"),
                        title = r.getString("title"),
                        category = r.getString("category"),
                        date = r.getString("date"),
                        mileage = r.getInt("mileage"),
                        price = r.getInt("price"),
                        note = r.optString("note", ""),
                        receiptFileName = r.optString("receiptFileName", ""),
                        receiptFileSize = r.optString("receiptFileSize", ""),
                        receiptDrawableName = r.optString("receiptDrawableName", "receipt_oil"),
                        receiptFilePath = if (r.has("receiptFilePath") && !r.isNull("receiptFilePath")) r.getString("receiptFilePath") else null,
                        carId = r.optString("carId", "car-1").ifBlank { "car-1" },
                        receiptDocId = if (r.has("receiptDocId") && !r.isNull("receiptDocId")) r.optString("receiptDocId").ifBlank { null } else null,
                        attachmentDocIds = buildList {
                            val attArr = r.optJSONArray("attachmentDocIds")
                            if (attArr != null) {
                                for (j in 0 until attArr.length()) {
                                    val id = attArr.optString(j, "").trim()
                                    if (id.isNotEmpty() && id !in this) add(id)
                                }
                            }
                            if (isEmpty() && r.has("receiptDocId") && !r.isNull("receiptDocId")) {
                                r.optString("receiptDocId").trim().takeIf { it.isNotEmpty() }?.let { add(it) }
                            }
                        }
                    )
                )
            }
        }
        allRecords = recList

        val docList = mutableListOf<DocumentItem>()
        val docArray = userObj.optJSONArray("documents")
        if (docArray != null) {
            val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
            for (i in 0 until docArray.length()) {
                val d = docArray.getJSONObject(i)
                val docId = d.optString("id", "doc-$i")
                val rawDate = d.optString("date", "")
                val filePath = if (d.has("filePath") && !d.isNull("filePath")) d.getString("filePath") else null
                val resolvedDate = resolveLegacyDocumentDate(docId, rawDate, filePath, fmt)
                docList.add(
                    DocumentItem(
                        id = docId,
                        title = d.optString("title", ""),
                        date = resolvedDate,
                        fileFormat = d.optString("fileFormat", "JPG"),
                        fileSize = d.optString("fileSize", ""),
                        isReceipt = d.optBoolean("isReceipt", true),
                        drawableResName = d.optString("drawableResName", "receipt_oil"),
                        filePath = filePath,
                        carId = d.optString("carId", "car-1").ifBlank { "car-1" }
                    )
                )
            }
        }
        allDocuments = docList

        val remList = mutableListOf<MaintenanceReminder>()
        val remArray = userObj.optJSONArray("reminders")
        if (remArray != null) {
            for (i in 0 until remArray.length()) {
                val m = remArray.getJSONObject(i)
                remList.add(
                    MaintenanceReminder(
                        id = m.optString("id", "rem-$i"),
                        title = m.optString("title", ""),
                        targetMileage = m.optInt("targetMileage", 0),
                        remainingKm = m.optInt("remainingKm", 0),
                        targetDate = m.optString("targetDate", ""),
                        isOverdue = m.optBoolean("isOverdue", false),
                        overdueDays = m.optInt("overdueDays", 0),
                        intervalKm = m.optInt("intervalKm", 10000),
                        intervalMonths = m.optInt("intervalMonths", 12),
                        pushEnabled = m.optBoolean("pushEnabled", true),
                        carId = m.optString("carId", "car-1").ifBlank { "car-1" },
                        previousTargetMileage = if (m.has("previousTargetMileage") && !m.isNull("previousTargetMileage")) m.optInt("previousTargetMileage") else null,
                        previousTargetDate = if (m.has("previousTargetDate") && !m.isNull("previousTargetDate")) m.optString("previousTargetDate") else null,
                        lastCompletedDate = if (m.has("lastCompletedDate") && !m.isNull("lastCompletedDate")) m.optString("lastCompletedDate") else null
                    )
                )
            }
        }
        allReminders = remList
        for (c in loadedCars) {
            if (c.mileage > 0) {
                recalcRemindersForCar(c.id, c.mileage)
            }
        }

        val noteList = mutableListOf<NoteItem>()
        val noteArray = userObj.optJSONArray("notes")
        if (noteArray != null) {
            for (i in 0 until noteArray.length()) {
                val n = noteArray.getJSONObject(i)
                val imgArr = n.optJSONArray("imagePaths")
                val imgs = mutableListOf<String>()
                if (imgArr != null) {
                    for (j in 0 until imgArr.length()) {
                        val p = imgArr.optString(j, "")
                        if (p.isNotBlank()) imgs.add(p)
                    }
                }
                noteList.add(
                    NoteItem(
                        id = n.optString("id", "note-$i"),
                        title = n.optString("title", ""),
                        body = n.optString("body", ""),
                        imagePaths = imgs,
                        date = n.optString("date", ""),
                        carId = n.optString("carId", "car-1").ifBlank { "car-1" }
                    )
                )
            }
        }
        allNotes = noteList
        val checkedSet = mutableSetOf<String>()
        val checkedArray = userObj.optJSONArray("checkedChecklistIds")
        val today = clock()
        val currentCycle = com.servicebook.ui.screens.seasonCycleId(today)
        val currentSeasonItemIds = com.servicebook.ui.screens.seasonalChecklistFor(
            com.servicebook.ui.screens.currentSeasonForMonth(today.monthValue)
        ).map { it.id }.toSet()
        var migratedLegacy = false
        if (checkedArray != null) {
            for (i in 0 until checkedArray.length()) {
                val entry = checkedArray.optString(i, "")
                if (entry.isBlank()) continue
                val parts = entry.split(":")
                when {
                    parts.size >= 3 -> checkedSet.add(entry)
                    parts.size == 2 -> {
                        migratedLegacy = true
                        val legacyCarId = parts[0]
                        val legacyItemId = parts[1]
                        if (legacyItemId in currentSeasonItemIds) {
                            checkedSet.add("$legacyCarId:$currentCycle:$legacyItemId")
                        }
                    }
                }
            }
        }
        allChecklistCheckedIds = checkedSet
        val providersSet = mutableSetOf<String>()
        val providersArr = userObj.optJSONArray("linkedAuthProviders")
        if (providersArr != null) {
            for (i in 0 until providersArr.length()) {
                val p = providersArr.optString(i, "").trim().lowercase()
                if (p.isNotBlank()) providersSet.add(p)
            }
        }
        getAuthProvider()?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { providersSet.add(it) }
        _linkedAuthProviders.value = providersSet
        _notificationsEnabled.value = userObj.optBoolean("notificationsEnabled", true)
        syncActiveCarFlows()
        if (migratedLegacy) {
            saveCurrentAccount()
        }
    }

    private fun saveCurrentAccount() {
        val prefs = sharedPrefs ?: return
        val currentPhone = _userProfile.value.phone
        val key = getPhoneKey(currentPhone)
        if (key.length != 10) return

        try {
            val userObj = JSONObject().apply {
                put("firstName", _userProfile.value.firstName)
                put("lastName", _userProfile.value.lastName)
                put("birthDate", _userProfile.value.birthDate)
                put("phone", _userProfile.value.phone)
                put("activeCarId", _activeCarId.value)
                put("notificationsEnabled", _notificationsEnabled.value)
                val checkedArray = JSONArray()
                for (entry in allChecklistCheckedIds) {
                    checkedArray.put(entry)
                }
                put("checkedChecklistIds", checkedArray)
                val providersArray = JSONArray()
                for (p in _linkedAuthProviders.value) {
                    providersArray.put(p)
                }
                put("linkedAuthProviders", providersArray)

                val carsArray = JSONArray()
                for (c in _cars.value) {
                    carsArray.put(
                        JSONObject().apply {
                            put("id", c.id)
                            put("brand", c.brand)
                            put("model", c.model)
                            put("year", c.year)
                            put("engine", c.engine)
                            put("mileage", c.mileage)
                        }
                    )
                }
                put("cars", carsArray)

                val carObj = JSONObject().apply {
                    put("id", _car.value.id)
                    put("brand", _car.value.brand)
                    put("model", _car.value.model)
                    put("year", _car.value.year)
                    put("engine", _car.value.engine)
                    put("mileage", _car.value.mileage)
                }
                put("car", carObj)

                val recArray = JSONArray()
                for (r in allRecords) {
                    val rObj = JSONObject().apply {
                        put("id", r.id)
                        put("title", r.title)
                        put("category", r.category)
                        put("date", r.date)
                        put("mileage", r.mileage)
                        put("price", r.price)
                        put("note", r.note)
                        put("receiptFileName", r.receiptFileName)
                        put("receiptFileSize", r.receiptFileSize)
                        put("receiptDrawableName", r.receiptDrawableName)
                        put("carId", r.carId)
                        if (r.receiptFilePath != null) put("receiptFilePath", r.receiptFilePath)
                        if (r.receiptDocId != null) put("receiptDocId", r.receiptDocId)
                        if (r.attachmentDocIds.isNotEmpty()) {
                            val attArr = JSONArray()
                            r.attachmentDocIds.forEach { attArr.put(it) }
                            put("attachmentDocIds", attArr)
                        }
                    }
                    recArray.put(rObj)
                }
                put("records", recArray)

                val docArray = JSONArray()
                for (d in allDocuments) {
                    val dObj = JSONObject().apply {
                        put("id", d.id)
                        put("title", d.title)
                        put("date", d.date)
                        put("fileFormat", d.fileFormat)
                        put("fileSize", d.fileSize)
                        put("isReceipt", d.isReceipt)
                        put("drawableResName", d.drawableResName)
                        put("carId", d.carId)
                        if (d.filePath != null) put("filePath", d.filePath)
                    }
                    docArray.put(dObj)
                }
                put("documents", docArray)

                val remArray = JSONArray()
                for (m in allReminders) {
                    remArray.put(
                        JSONObject().apply {
                            put("id", m.id)
                            put("title", m.title)
                            put("targetMileage", m.targetMileage)
                            put("remainingKm", m.remainingKm)
                            put("targetDate", m.targetDate)
                            put("isOverdue", m.isOverdue)
                            put("overdueDays", m.overdueDays)
                            put("intervalKm", m.intervalKm)
                            put("intervalMonths", m.intervalMonths)
                            put("pushEnabled", m.pushEnabled)
                            put("carId", m.carId)
                            if (m.previousTargetMileage != null) put("previousTargetMileage", m.previousTargetMileage)
                            if (m.previousTargetDate != null) put("previousTargetDate", m.previousTargetDate)
                            if (m.lastCompletedDate != null) put("lastCompletedDate", m.lastCompletedDate)
                        }
                    )
                }
                put("reminders", remArray)

                val notesArray = JSONArray()
                for (n in allNotes) {
                    notesArray.put(
                        JSONObject().apply {
                            put("id", n.id)
                            put("title", n.title)
                            put("body", n.body)
                            put("date", n.date)
                            put("carId", n.carId)
                            val imgs = JSONArray()
                            n.imagePaths.forEach { imgs.put(it) }
                            put("imagePaths", imgs)
                        }
                    )
                }
                put("notes", notesArray)
            }

            prefs.edit().apply {
                putString("account_$key", userObj.toString())
                putString(KEY_LAST_PHONE, currentPhone)
                putBoolean(KEY_IS_LOGGED_IN, _isLoggedIn.value)
                apply()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun prepareRegistration(firstName: String, lastName: String, birthDate: String, phone: String) {
        val trimmedPhone = phone.trim()
        val trimmedFirst = firstName.trim()
        val trimmedLast = lastName.trim()
        val trimmedBirth = birthDate.trim()
        _userProfile.value = UserProfile(
            firstName = trimmedFirst,
            lastName = trimmedLast,
            birthDate = trimmedBirth,
            phone = trimmedPhone
        )
        _cars.value = emptyList()
        _activeCarId.value = "car-1"
        allRecords = mutableListOf()
        allDocuments = mutableListOf()
        allReminders = mutableListOf()
        allNotes = mutableListOf()
        allChecklistCheckedIds = mutableSetOf()
        _car.value = Car("", "", 0, "", 0)
        _records.value = emptyList()
        _documents.value = emptyList()
        _reminders.value = emptyList()
        _notes.value = emptyList()
        _checkedChecklistIds.value = emptySet()
        _linkedAuthProviders.value = emptySet()
        _notificationsEnabled.value = true
        saveRegistrationDraft(trimmedFirst, trimmedLast, trimmedBirth, trimmedPhone)
        // NOT logged in until code is verified!
    }

    fun completeRegistrationAndLogin(phone: String? = null): Boolean {
        val targetPhone = phone ?: _userProfile.value.phone
        if (_userProfile.value.firstName.isBlank() && targetPhone.isNotBlank()) {
            val draft = getRegistrationDraft(targetPhone)
            if (draft != null && (draft.firstName.isNotBlank() || draft.lastName.isNotBlank())) {
                _userProfile.value = draft
            }
        }
        if (_userProfile.value.firstName.isBlank()) {
            _isLoggedIn.value = false
            return false
        }
        getAuthProvider()?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let {
            _linkedAuthProviders.value = _linkedAuthProviders.value + it
        }
        _isLoggedIn.value = true
        saveCurrentAccount()
        if (targetPhone.isNotBlank()) {
            clearRegistrationDraft(targetPhone)
        }
        return true
    }

    fun completeRegistrationAndLogin(first: String, last: String, birthDate: String, phone: String): Boolean {
        prepareRegistration(first, last, birthDate, phone)
        return completeRegistrationAndLogin(phone)
    }

    fun completeLogin(phone: String): LoginResult {
        val loaded = loadAccountByPhone(phone)
        if (loaded) {
            getAuthProvider()?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let {
                _linkedAuthProviders.value = _linkedAuthProviders.value + it
            }
            _isLoggedIn.value = true
            saveCurrentAccount()
            return LoginResult.SUCCESS
        }

        val current = _userProfile.value
        if (current.phone == phone && current.firstName.isNotBlank()) {
            getAuthProvider()?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let {
                _linkedAuthProviders.value = _linkedAuthProviders.value + it
            }
            _isLoggedIn.value = true
            saveCurrentAccount()
            clearRegistrationDraft(phone)
            return LoginResult.SUCCESS
        }

        val draft = getRegistrationDraft(phone)
        if (draft != null && (draft.firstName.isNotBlank() || draft.lastName.isNotBlank())) {
            _userProfile.value = draft
            _car.value = Car("", "", 0, "", 0)
            _records.value = emptyList()
            _documents.value = emptyList()
            _reminders.value = emptyList()
            _isLoggedIn.value = true
            saveCurrentAccount()
            clearRegistrationDraft(phone)
            return LoginResult.DRAFT_RESTORED
        }

        _userProfile.value = UserProfile(phone = phone)
        _cars.value = emptyList()
        _activeCarId.value = "car-1"
        allRecords = mutableListOf()
        allDocuments = mutableListOf()
        allReminders = mutableListOf()
        allNotes = mutableListOf()
        allChecklistCheckedIds = mutableSetOf()
        _car.value = Car("", "", 0, "", 0)
        _records.value = emptyList()
        _documents.value = emptyList()
        _reminders.value = emptyList()
        _notes.value = emptyList()
        _checkedChecklistIds.value = emptySet()
        _linkedAuthProviders.value = emptySet()
        _notificationsEnabled.value = true
        _isLoggedIn.value = false
        return LoginResult.NEED_PROFILE
    }

    fun loadCarAndRecordsOnly(phone: String) {
        val key = getPhoneKey(phone)
        val prefs = sharedPrefs ?: return
        val jsonStr = prefs.getString("account_$key", null) ?: return
        try {
            val userObj = JSONObject(jsonStr)
            parseAccountDetails(userObj)
        } catch (_: Exception) {}
    }

    suspend fun fetchYandexProfile(token: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val url = java.net.URL("https://login.yandex.ru/info?format=json")
            val conn = url.openConnection() as java.net.HttpURLConnection
            conn.setRequestProperty("Authorization", "OAuth $token")
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            if (conn.responseCode == 200) {
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                applyYandexProfileJson(JSONObject(responseText))
                true
            } else {
                false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    internal fun applyYandexProfileJson(json: JSONObject) {
        val realName = json.optString("real_name", "").trim()
        val firstName = json.optString("first_name", "").ifBlank {
            realName.split(" ").firstOrNull() ?: ""
        }
        val lastName = json.optString("last_name", "").ifBlank {
            realName.split(" ").drop(1).joinToString(" ")
        }
        val birthday = json.optString("birthday", "")
        val formattedBirth = if (birthday.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
            val p = birthday.split("-")
            "${p[2]}.${p[1]}.${p[0]}"
        } else {
            birthday
        }
        val phoneObj = json.optJSONObject("default_phone")
        val rawPhone = phoneObj?.optString("number", "") ?: ""
        val digits = rawPhone.filter { it.isDigit() }.takeLast(10)
        val cleanPhone = if (digits.length == 10) {
            "+7 (${digits.take(3)}) ${digits.drop(3).take(3)}-${digits.drop(6).take(2)}-${digits.drop(8)}"
        } else if (rawPhone.isNotBlank()) {
            rawPhone
        } else {
            ""
        }

        if (cleanPhone.isNotBlank() && isPhoneRegistered(cleanPhone) && loadAccountByPhone(cleanPhone)) {
            val existing = _userProfile.value
            _userProfile.value = existing.copy(
                firstName = existing.firstName.ifBlank { firstName },
                lastName = existing.lastName.ifBlank { lastName },
                birthDate = existing.birthDate.ifBlank { formattedBirth },
                phone = existing.phone.ifBlank { cleanPhone }
            )
            _linkedAuthProviders.value = _linkedAuthProviders.value + "yandex"
            _isLoggedIn.value = true
            saveCurrentAccount()
        } else {
            _userProfile.value = UserProfile(
                firstName = firstName,
                lastName = lastName,
                birthDate = formattedBirth,
                phone = cleanPhone
            )
            _cars.value = emptyList()
            _activeCarId.value = "car-1"
            allRecords = mutableListOf()
            allReminders = mutableListOf()
            allDocuments = mutableListOf()
            allNotes = mutableListOf()
            allChecklistCheckedIds = mutableSetOf()
            _car.value = Car("", "", 0, "", 0)
            _records.value = emptyList()
            _reminders.value = emptyList()
            _documents.value = emptyList()
            _notes.value = emptyList()
            _checkedChecklistIds.value = emptySet()
            _linkedAuthProviders.value = setOf("yandex")
            _isLoggedIn.value = false
        }
    }

    fun saveCar(brand: String, model: String, year: Int, engine: String, mileage: Int) {
        val trimmedBrand = brand.trim()
        val trimmedModel = model.trim()
        val trimmedEngine = engine.trim()
        val existingList = _cars.value
        val activeId = _activeCarId.value.ifBlank { "car-1" }
        if (existingList.isEmpty()) {
            val newCar = Car(trimmedBrand, trimmedModel, year, trimmedEngine, mileage, id = activeId)
            _cars.value = listOf(newCar)
            _activeCarId.value = newCar.id
        } else {
            _cars.value = existingList.map { c ->
                if (c.id == activeId) c.copy(brand = trimmedBrand, model = trimmedModel, year = year, engine = trimmedEngine, mileage = mileage)
                else c
            }
        }
        recalcRemindersForCar(activeId, mileage)
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    fun addNewCar(brand: String, model: String, year: Int, engine: String, mileage: Int): Car {
        val newId = if (_cars.value.isEmpty()) "car-1" else "car-${java.util.UUID.randomUUID().toString().take(8)}"
        val newCar = Car(
            brand = brand.trim(),
            model = model.trim(),
            year = year,
            engine = engine.trim(),
            mileage = mileage,
            id = newId
        )
        _cars.value = _cars.value + newCar
        _activeCarId.value = newId
        syncActiveCarFlows()
        saveCurrentAccount()
        return newCar
    }

    fun switchCar(carId: String) {
        if (_cars.value.any { it.id == carId }) {
            _activeCarId.value = carId
            syncActiveCarFlows()
            saveCurrentAccount()
        }
    }

    fun updateCar(brand: String, model: String, year: Int, engine: String, mileage: Int) {
        saveCar(brand, model, year, engine, mileage)
    }

    fun updateCar(car: Car) {
        val targetId = car.id.ifBlank { _activeCarId.value }
        val updatedCar = car.copy(id = targetId)
        if (_cars.value.any { it.id == targetId }) {
            _cars.value = _cars.value.map { if (it.id == targetId) updatedCar else it }
        } else {
            _cars.value = _cars.value + updatedCar
        }
        _activeCarId.value = targetId
        recalcRemindersForCar(targetId, updatedCar.mileage)
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    fun updateMileage(mileage: Int) {
        val activeId = _activeCarId.value
        val previousMileage = _cars.value.firstOrNull { it.id == activeId }?.mileage ?: _car.value.mileage
        if (_cars.value.isEmpty()) {
            _car.update { it.copy(mileage = mileage) }
        } else {
            _cars.value = _cars.value.map { c ->
                if (c.id == activeId) c.copy(mileage = mileage) else c
            }
            recalcRemindersForCar(activeId, mileage)
            syncActiveCarFlows()
        }
        notifyMileageThresholds(previousMileage, mileage, activeId)
        saveCurrentAccount()
    }

    private fun notifyMileageThresholds(previousMileage: Int, newMileage: Int, carId: String) {
        if (!_notificationsEnabled.value || newMileage <= previousMileage) return
        val context = appContext ?: return
        val prefs = sharedPrefs ?: return

        val dueReminders = allReminders
            .filter { it.carId == carId && it.pushEnabled }
            .filter { previousMileage < it.targetMileage && newMileage >= it.targetMileage }
            .filter { reminder ->
                prefs.getInt("notified_mileage_${reminder.id}", -1) != reminder.targetMileage
            }

        if (dueReminders.isNotEmpty()) {
            val car = _cars.value.firstOrNull { it.id == carId } ?: _car.value
            val shown = MileageNotificationHelper.show(
                context = context,
                reminders = dueReminders,
                carName = listOf(car.brand, car.model).filter { it.isNotBlank() }.joinToString(" ")
            )
            if (shown) {
                prefs.edit().apply {
                    dueReminders.forEach { reminder ->
                        putInt("notified_mileage_${reminder.id}", reminder.targetMileage)
                    }
                    apply()
                }
            }
        }
    }

    const val MAX_RECORD_ATTACHMENTS = 5

    fun addRecordWithAttachments(
        record: ServiceRecord,
        attachments: List<AttachmentDraft>,
        extraReminderIds: Set<String> = emptySet()
    ) {
        val activeId = _activeCarId.value
        val limited = attachments.take(MAX_RECORD_ATTACHMENTS)
        val createdDocs = mutableListOf<DocumentItem>()
        limited.forEachIndexed { idx, att ->
            val docId = "doc-${System.currentTimeMillis()}-${java.util.UUID.randomUUID().toString().take(4)}-$idx"
            val docItem = DocumentItem(
                id = docId,
                title = formatDocumentTitle(att.title.ifBlank { record.title }, isReceipt = att.isReceipt),
                date = record.date,
                fileFormat = att.fileFormat.ifBlank { "JPG" }.uppercase(),
                fileSize = att.fileSize.ifBlank { "1.2 МБ" },
                isReceipt = att.isReceipt,
                drawableResName = record.receiptDrawableName.ifBlank { "receipt_oil" },
                filePath = att.filePath,
                carId = activeId
            )
            allDocuments.add(0, docItem)
            createdDocs.add(docItem)
        }
        val firstDoc = createdDocs.firstOrNull()
        val firstDraft = limited.firstOrNull()
        val scopedRecord = record.copy(
            carId = activeId,
            receiptDocId = firstDoc?.id,
            receiptFilePath = firstDoc?.filePath,
            receiptFileName = firstDraft?.fileName?.ifBlank { firstDoc?.title.orEmpty() } ?: "",
            receiptFileSize = firstDoc?.fileSize ?: "",
            attachmentDocIds = createdDocs.map { it.id }
        )
        allRecords.add(0, scopedRecord)
        val updatedCarMileage = maxOf(_car.value.mileage, scopedRecord.mileage)
        if (scopedRecord.mileage > _car.value.mileage) {
            _cars.value = _cars.value.map { c ->
                if (c.id == activeId) c.copy(mileage = scopedRecord.mileage) else c
            }
            recalcRemindersForCar(activeId, scopedRecord.mileage)
        }
        advanceMatchingRemindersOnRecord(activeId, scopedRecord, updatedCarMileage, extraReminderIds)
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    fun updateRecordWithAttachments(
        updated: ServiceRecord,
        attachments: List<AttachmentDraft>
    ) {
        val activeId = _activeCarId.value
        val limited = attachments.take(MAX_RECORD_ATTACHMENTS)
        val resolvedIds = mutableListOf<String>()
        val resolvedDocs = mutableListOf<DocumentItem>()

        limited.forEachIndexed { idx, att ->
            val existing = att.existingDocId?.let { id -> allDocuments.firstOrNull { it.id == id } }
            if (existing != null) {
                val updatedDoc = existing.copy(
                    title = formatDocumentTitle(att.title.ifBlank { updated.title }, isReceipt = att.isReceipt),
                    date = updated.date,
                    isReceipt = att.isReceipt,
                    fileFormat = att.fileFormat.ifBlank { existing.fileFormat }.uppercase(),
                    fileSize = att.fileSize.ifBlank { existing.fileSize },
                    filePath = att.filePath ?: existing.filePath
                )
                allDocuments = allDocuments.map { d -> if (d.id == existing.id) updatedDoc else d }.toMutableList()
                resolvedIds.add(updatedDoc.id)
                resolvedDocs.add(updatedDoc)
            } else {
                val docId = "doc-${System.currentTimeMillis()}-${java.util.UUID.randomUUID().toString().take(4)}-$idx"
                val newDoc = DocumentItem(
                    id = docId,
                    title = formatDocumentTitle(att.title.ifBlank { updated.title }, isReceipt = att.isReceipt),
                    date = updated.date,
                    fileFormat = att.fileFormat.ifBlank { "JPG" }.uppercase(),
                    fileSize = att.fileSize.ifBlank { "1.2 МБ" },
                    isReceipt = att.isReceipt,
                    drawableResName = updated.receiptDrawableName.ifBlank { "receipt_oil" },
                    filePath = att.filePath,
                    carId = activeId
                )
                allDocuments.add(0, newDoc)
                resolvedIds.add(newDoc.id)
                resolvedDocs.add(newDoc)
            }
        }

        val firstDoc = resolvedDocs.firstOrNull()
        val firstDraft = limited.firstOrNull()
        val finalRecord = updated.copy(
            receiptDocId = firstDoc?.id,
            receiptFilePath = firstDoc?.filePath,
            receiptFileName = firstDraft?.fileName?.ifBlank { firstDoc?.title.orEmpty() } ?: "",
            receiptFileSize = firstDoc?.fileSize ?: "",
            attachmentDocIds = resolvedIds
        )
        allRecords = allRecords.map { rec ->
            if (rec.id == finalRecord.id) finalRecord.copy(carId = rec.carId) else rec
        }.toMutableList()
        if (finalRecord.mileage > _car.value.mileage) {
            _cars.value = _cars.value.map { c ->
                if (c.id == activeId) c.copy(mileage = finalRecord.mileage) else c
            }
            recalcRemindersForCar(activeId, finalRecord.mileage)
        }
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    fun addRecord(record: ServiceRecord, extraReminderIds: Set<String> = emptySet()) {
        val activeId = _activeCarId.value
        val hasReceipt = record.receiptFileName.isNotBlank() || !record.receiptFilePath.isNullOrBlank()
        var docId = record.receiptDocId
        if (hasReceipt && docId == null) {
            val format = if (record.receiptFileName.endsWith(".pdf", ignoreCase = true)) "PDF" else "JPG"
            val docItem = DocumentItem(
                id = "doc-${System.currentTimeMillis()}",
                title = formatDocumentTitle(record.title, isReceipt = true),
                date = record.date,
                fileFormat = format,
                fileSize = record.receiptFileSize.ifBlank { "1.2 МБ" },
                isReceipt = true,
                drawableResName = record.receiptDrawableName.ifBlank { "receipt_oil" },
                filePath = record.receiptFilePath,
                carId = activeId
            )
            allDocuments.add(0, docItem)
            docId = docItem.id
        }
        val scopedRecord = record.copy(carId = activeId, receiptDocId = docId)
        allRecords.add(0, scopedRecord)
        val updatedCarMileage = maxOf(_car.value.mileage, scopedRecord.mileage)
        if (scopedRecord.mileage > _car.value.mileage) {
            _cars.value = _cars.value.map { c ->
                if (c.id == activeId) c.copy(mileage = scopedRecord.mileage) else c
            }
            recalcRemindersForCar(activeId, scopedRecord.mileage)
        }
        advanceMatchingRemindersOnRecord(activeId, scopedRecord, updatedCarMileage, extraReminderIds)
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    internal fun reminderMatchesRecord(reminderTitle: String, recordTitle: String, recordCategory: String): Boolean {
        val rem = reminderTitle.trim().lowercase()
        val rec = recordTitle.trim().lowercase()
        val cat = recordCategory.trim().lowercase()
        if (rem.isBlank()) return false

        val keywordGroups = listOf(
            listOf("масл"),
            listOf("фильтр"),
            listOf("тормоз", "колод"),
            listOf("шин", "резин", "колес"),
            listOf("свеч"),
            listOf("охлажд", "антифриз", "жидкост"),
            listOf("грм", "ремен"),
            listOf("акб", "аккумулятор")
        )
        for (group in keywordGroups) {
            val remHas = group.any { rem.contains(it) }
            val recHas = group.any { rec.contains(it) || cat.contains(it) }
            if (remHas && recHas) return true
        }
        if (rec.length >= 4 && (rem.contains(rec) || rec.contains(rem))) return true
        return false
    }

    private fun advanceMatchingRemindersOnRecord(
        carId: String,
        record: ServiceRecord,
        currentCarMileage: Int,
        extraReminderIds: Set<String> = emptySet()
    ) {
        val dateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
        val resetIds = mutableListOf<String>()
        allReminders = allReminders.map { rem ->
            if (rem.carId == carId && (rem.id in extraReminderIds || reminderMatchesRecord(rem.title, record.title, record.category))) {
                val stepKm = rem.intervalKm.coerceAtLeast(1)
                val stepMonths = rem.intervalMonths.coerceAtLeast(1).toLong()
                val newTarget = record.mileage + stepKm
                // Always calculate the next cycle from the actual service record mileage (e.g. 92 000 + 10 000 = 102 000),
                // and only advance forward so adding an old historical record never pulls a future reminder backwards.
                if (newTarget > rem.targetMileage) {
                    val remaining = newTarget - currentCarMileage
                    val recordBaseDate = try {
                        if (com.servicebook.util.ValidationUtils.isValidDate(record.date)) {
                            LocalDate.parse(record.date.trim(), dateFmt)
                        } else {
                            LocalDate.now()
                        }
                    } catch (_: Exception) {
                        LocalDate.now()
                    }
                    val nextDateStr = recordBaseDate.plusMonths(stepMonths).format(dateFmt)
                    val daysUntil = com.servicebook.util.ValidationUtils.daysUntilDate(nextDateStr)
                    val overdueDays = if (daysUntil != null && daysUntil < 0L) (-daysUntil).toInt() else 0
                    resetIds.add(rem.id)
                    rem.copy(
                        targetMileage = newTarget,
                        remainingKm = remaining,
                        targetDate = nextDateStr,
                        isOverdue = remaining <= 0 || overdueDays > 0,
                        overdueDays = overdueDays,
                        previousTargetMileage = null,
                        previousTargetDate = null,
                        lastCompletedDate = null
                    )
                } else {
                    rem
                }
            } else {
                rem
            }
        }.toMutableList()
        if (resetIds.isNotEmpty()) {
            sharedPrefs?.edit()?.apply {
                resetIds.forEach { id -> remove("notified_mileage_$id") }
                apply()
            }
        }
    }

    fun completeReminder(reminderId: String, performedAtMileage: Int? = null) {
        val activeId = _activeCarId.value
        val targetRem = allReminders.firstOrNull { it.id == reminderId } ?: return
        val carId = targetRem.carId
        val currentCarMileage = _cars.value.firstOrNull { it.id == carId }?.mileage ?: _car.value.mileage
        val baseMileage = maxOf(performedAtMileage ?: currentCarMileage, currentCarMileage)
        if (performedAtMileage != null && performedAtMileage > currentCarMileage) {
            _cars.value = _cars.value.map { c ->
                if (c.id == carId) c.copy(mileage = performedAtMileage) else c
            }
            recalcRemindersForCar(carId, performedAtMileage)
        }
        val stepKm = targetRem.intervalKm.coerceAtLeast(1)
        val stepMonths = targetRem.intervalMonths.coerceAtLeast(1).toLong()
        val newTarget = baseMileage + stepKm
        val dateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
        val todayStr = LocalDate.now().format(dateFmt)
        allReminders = allReminders.map { rem ->
            if (rem.id == reminderId) {
                val remaining = newTarget - baseMileage
                rem.copy(
                    previousTargetMileage = rem.targetMileage,
                    previousTargetDate = rem.targetDate,
                    lastCompletedDate = todayStr,
                    targetMileage = newTarget,
                    remainingKm = remaining,
                    targetDate = LocalDate.now().plusMonths(stepMonths).format(dateFmt),
                    isOverdue = remaining <= 0,
                    overdueDays = 0
                )
            } else rem
        }.toMutableList()
        sharedPrefs?.edit()?.remove("notified_mileage_$reminderId")?.apply()
        if (carId == activeId) {
            syncActiveCarFlows()
        }
        saveCurrentAccount()
    }

    fun undoCompleteReminder(reminderId: String) {
        val activeId = _activeCarId.value
        val targetRem = allReminders.firstOrNull { it.id == reminderId } ?: return
        val prevMileage = targetRem.previousTargetMileage ?: return
        val prevDate = targetRem.previousTargetDate ?: targetRem.targetDate
        val carId = targetRem.carId
        val currentCarMileage = _cars.value.firstOrNull { it.id == carId }?.mileage ?: _car.value.mileage

        allReminders = allReminders.map { rem ->
            if (rem.id == reminderId) {
                val remaining = prevMileage - currentCarMileage
                val daysUntil = com.servicebook.util.ValidationUtils.daysUntilDate(prevDate)
                val overdueDays = if (daysUntil != null && daysUntil < 0L) (-daysUntil).toInt() else 0
                rem.copy(
                    targetMileage = prevMileage,
                    targetDate = prevDate,
                    remainingKm = remaining,
                    isOverdue = remaining <= 0 || overdueDays > 0,
                    overdueDays = overdueDays,
                    previousTargetMileage = null,
                    previousTargetDate = null,
                    lastCompletedDate = null
                )
            } else rem
        }.toMutableList()
        if (carId == activeId) {
            syncActiveCarFlows()
        }
        saveCurrentAccount()
    }

    fun addRecord(
        title: String,
        category: String,
        date: String,
        mileage: Int,
        price: Int,
        note: String,
        receiptFileName: String = "",
        receiptFileSize: String = "",
        receiptDrawableName: String = "receipt_oil",
        receiptFilePath: String? = null
    ) {
        val newRecord = ServiceRecord(
            id = "rec-${System.currentTimeMillis()}",
            title = title.trim(),
            category = category.trim(),
            date = date.trim(),
            mileage = mileage,
            price = price,
            note = note.trim(),
            receiptFileName = receiptFileName,
            receiptFileSize = receiptFileSize,
            receiptDrawableName = receiptDrawableName,
            receiptFilePath = receiptFilePath,
            carId = _activeCarId.value
        )
        addRecord(newRecord)
    }

    fun updateRecord(updated: ServiceRecord) {
        val activeId = _activeCarId.value
        val hasReceipt = updated.receiptFileName.isNotBlank() || !updated.receiptFilePath.isNullOrBlank()
        var resolvedDocId = updated.receiptDocId
        if (hasReceipt && resolvedDocId == null) {
            val format = if (updated.receiptFileName.endsWith(".pdf", ignoreCase = true)) "PDF" else "JPG"
            val newDoc = DocumentItem(
                id = "doc-${System.currentTimeMillis()}",
                title = formatDocumentTitle(updated.title, isReceipt = true),
                date = updated.date,
                fileFormat = format,
                fileSize = updated.receiptFileSize.ifBlank { "1.2 МБ" },
                isReceipt = true,
                drawableResName = updated.receiptDrawableName.ifBlank { "receipt_oil" },
                filePath = updated.receiptFilePath,
                carId = activeId
            )
            allDocuments.add(0, newDoc)
            resolvedDocId = newDoc.id
        } else if (resolvedDocId != null && hasReceipt) {
            val format = if (updated.receiptFileName.endsWith(".pdf", ignoreCase = true)) "PDF" else "JPG"
            allDocuments = allDocuments.map { doc ->
                if (doc.id == resolvedDocId) {
                    doc.copy(
                        title = formatDocumentTitle(updated.title, isReceipt = doc.isReceipt),
                        date = updated.date,
                        fileFormat = format,
                        fileSize = updated.receiptFileSize.ifBlank { doc.fileSize },
                        filePath = updated.receiptFilePath ?: doc.filePath
                    )
                } else doc
            }.toMutableList()
        } else if (!hasReceipt) {
            resolvedDocId = null
        }

        val finalRecord = updated.copy(receiptDocId = resolvedDocId)
        allRecords = allRecords.map { rec ->
            if (rec.id == finalRecord.id) finalRecord.copy(carId = rec.carId) else rec
        }.toMutableList()
        if (finalRecord.mileage > _car.value.mileage) {
            _cars.value = _cars.value.map { c ->
                if (c.id == activeId) c.copy(mileage = finalRecord.mileage) else c
            }
            recalcRemindersForCar(activeId, finalRecord.mileage)
        }
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    fun deleteRecord(recordId: String) {
        allRecords.removeAll { it.id == recordId }
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    fun addDocument(
        title: String,
        format: String,
        size: String,
        isReceipt: Boolean,
        filePath: String? = null
    ) {
        val today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        val newDoc = DocumentItem(
            id = "doc-${System.currentTimeMillis()}",
            title = title.trim(),
            date = today,
            fileFormat = format.uppercase(),
            fileSize = size,
            isReceipt = isReceipt,
            drawableResName = "receipt_oil",
            filePath = filePath,
            carId = _activeCarId.value
        )
        allDocuments.add(0, newDoc)
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    fun updateReminder(
        reminderId: String,
        targetMileage: Int,
        targetDate: String,
        intervalKm: Int = 10000,
        intervalMonths: Int = 12,
        push: Boolean = true,
        title: String? = null
    ) {
        val currentMileage = _car.value.mileage
        allReminders = allReminders.map { rem ->
            if (rem.id == reminderId) {
                val remaining = targetMileage - currentMileage
                val daysUntil = com.servicebook.util.ValidationUtils.daysUntilDate(targetDate)
                val overdueDays = if (daysUntil != null && daysUntil < 0L) (-daysUntil).toInt() else 0
                rem.copy(
                    title = title?.trim()?.takeIf { it.isNotEmpty() } ?: rem.title,
                    targetMileage = targetMileage,
                    targetDate = targetDate,
                    intervalKm = intervalKm,
                    intervalMonths = intervalMonths,
                    pushEnabled = push,
                    remainingKm = remaining,
                    isOverdue = remaining <= 0 || overdueDays > 0,
                    overdueDays = overdueDays
                )
            } else rem
        }.toMutableList()
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    fun addReminder(title: String, intervalKm: Int, intervalMonths: Int) {
        val activeId = _activeCarId.value
        val currentMileage = _car.value.mileage
        val target = currentMileage + intervalKm
        val newRem = MaintenanceReminder(
            id = "rem-${java.util.UUID.randomUUID().toString().take(8)}",
            title = title.trim(),
            targetMileage = target,
            remainingKm = intervalKm,
            targetDate = LocalDate.now().plusMonths(intervalMonths.toLong())
                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy")),
            isOverdue = false,
            intervalKm = intervalKm,
            intervalMonths = intervalMonths,
            pushEnabled = true,
            carId = activeId
        )
        allReminders.add(newRem)
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    fun deleteReminder(reminderId: String) {
        allReminders.removeAll { it.id == reminderId }
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        _notificationsEnabled.value = enabled
        saveCurrentAccount()
    }

    fun addDocument(
        title: String,
        fileFormat: String,
        fileSize: String,
        isReceipt: Boolean,
        drawableResName: String = "receipt_oil",
        filePath: String? = null
    ) {
        val today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        val newDoc = DocumentItem(
            id = "doc-${System.currentTimeMillis()}",
            title = title.trim(),
            date = today,
            fileFormat = fileFormat.uppercase(),
            fileSize = fileSize,
            isReceipt = isReceipt,
            drawableResName = drawableResName,
            filePath = filePath,
            carId = _activeCarId.value
        )
        allDocuments.add(0, newDoc)
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    internal fun resolveLegacyDocumentDate(
        docId: String,
        rawDate: String,
        filePath: String?,
        fmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    ): String {
        val trimmed = rawDate.trim()
        if (com.servicebook.util.ValidationUtils.isValidDate(trimmed)) return trimmed
        // Recover exact creation date from doc-<epochMillis> id for legacy "Сегодня" records
        val epochMs = docId.removePrefix("doc-").toLongOrNull()
        if (epochMs != null && epochMs > 1_500_000_000_000L) {
            return java.time.Instant.ofEpochMilli(epochMs)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDate()
                .format(fmt)
        }
        if (!filePath.isNullOrBlank()) {
            try {
                val f = java.io.File(filePath)
                if (f.exists() && f.lastModified() > 1_500_000_000_000L) {
                    return java.time.Instant.ofEpochMilli(f.lastModified())
                        .atZone(java.time.ZoneId.systemDefault())
                        .toLocalDate()
                        .format(fmt)
                }
            } catch (_: Exception) {}
        }
        return trimmed.ifBlank { LocalDate.now().format(fmt) }
    }

    fun formatDocumentTitle(subject: String, isReceipt: Boolean): String {
        val prefix = if (isReceipt) "Чек" else "Заказ-наряд"
        val cleaned = subject.trim()
            .removePrefix("Чек ·").removePrefix("Чек:")
            .removePrefix("Заказ-наряд ·").removePrefix("Заказ-наряд:")
            .trim()
        val compact = com.servicebook.ui.screens.parseComplexRecordTitle(cleaned).headline
        return if (compact.isNotBlank()) "$prefix · $compact" else "$prefix · Обслуживание"
    }

    fun updateDocument(docId: String, title: String, isReceipt: Boolean) {
        val trimmed = title.trim()
        if (trimmed.isBlank()) return
        allDocuments = allDocuments.map { doc ->
            if (doc.id == docId) doc.copy(title = trimmed, isReceipt = isReceipt) else doc
        }.toMutableList()
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    fun deleteCar(carId: String, context: Context? = null) {
        val remainingCars = _cars.value.filterNot { it.id == carId }
        val removedFiles = buildList {
            allRecords.filter { it.carId == carId }.mapNotNull { it.receiptFilePath }.forEach { add(it) }
            allDocuments.filter { it.carId == carId }.mapNotNull { it.filePath }.forEach { add(it) }
            allNotes.filter { it.carId == carId }.flatMap { it.imagePaths }.forEach { add(it) }
        }
        allRecords.removeAll { it.carId == carId }
        allReminders.removeAll { it.carId == carId }
        allDocuments.removeAll { it.carId == carId }
        allNotes.removeAll { it.carId == carId }
        val prefix = "$carId:"
        allChecklistCheckedIds.removeAll { it.startsWith(prefix) }
        _cars.value = remainingCars
        _activeCarId.value = remainingCars.firstOrNull()?.id ?: "car-1"
        if (context != null && removedFiles.isNotEmpty()) {
            deleteUnreferencedFiles(context, removedFiles)
        }
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    fun deleteDocument(docId: String, context: Context? = null) {
        val targetDoc = allDocuments.firstOrNull { it.id == docId }
        allDocuments.removeAll { it.id == docId }
        allRecords = allRecords.map { rec ->
            val updatedAttIds = rec.attachmentDocIds.filterNot { it == docId }
            val wasPrimary = rec.receiptDocId == docId || (targetDoc?.filePath != null && rec.receiptFilePath == targetDoc.filePath)
            if (wasPrimary || updatedAttIds.size != rec.attachmentDocIds.size) {
                val nextDoc = updatedAttIds.firstOrNull()?.let { nextId -> allDocuments.firstOrNull { it.id == nextId } }
                rec.copy(
                    receiptDocId = nextDoc?.id,
                    receiptFileName = nextDoc?.title ?: "",
                    receiptFileSize = nextDoc?.fileSize ?: "",
                    receiptFilePath = nextDoc?.filePath,
                    attachmentDocIds = updatedAttIds
                )
            } else rec
        }.toMutableList()
        if (context != null && !targetDoc?.filePath.isNullOrBlank()) {
            deleteUnreferencedFiles(context, listOf(targetDoc!!.filePath!!))
        }
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    const val MAX_NOTE_IMAGES = 5

    fun addNote(title: String, body: String, imagePaths: List<String> = emptyList()): NoteItem {
        val today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        val note = NoteItem(
            id = "note-${System.currentTimeMillis()}-${java.util.UUID.randomUUID().toString().take(4)}",
            title = title.trim(),
            body = body.trim(),
            imagePaths = imagePaths.filter { it.isNotBlank() }.distinct().take(MAX_NOTE_IMAGES),
            date = today,
            carId = _activeCarId.value
        )
        allNotes.add(0, note)
        syncActiveCarFlows()
        saveCurrentAccount()
        return note
    }

    fun updateNote(
        noteId: String,
        title: String,
        body: String,
        imagePaths: List<String>,
        context: Context? = null
    ) {
        val oldNote = allNotes.firstOrNull { it.id == noteId } ?: return
        val cleanedPaths = imagePaths.filter { it.isNotBlank() }.distinct().take(MAX_NOTE_IMAGES)
        val removedPaths = oldNote.imagePaths.filter { it !in cleanedPaths }
        allNotes = allNotes.map { n ->
            if (n.id == noteId) n.copy(title = title.trim(), body = body.trim(), imagePaths = cleanedPaths)
            else n
        }.toMutableList()
        if (context != null && removedPaths.isNotEmpty()) {
            deleteUnreferencedFiles(context, removedPaths)
        }
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    fun deleteNote(noteId: String, context: Context? = null) {
        val target = allNotes.firstOrNull { it.id == noteId } ?: return
        allNotes.removeAll { it.id == noteId }
        if (context != null && target.imagePaths.isNotEmpty()) {
            deleteUnreferencedFiles(context, target.imagePaths)
        }
        syncActiveCarFlows()
        saveCurrentAccount()
    }

    private fun deleteUnreferencedFiles(context: Context, candidatePaths: List<String>) {
        try {
            val filesDirCanonical = context.filesDir.canonicalFile
            val stillReferenced = buildSet {
                allRecords.mapNotNull { it.receiptFilePath }.forEach { add(it) }
                allDocuments.mapNotNull { it.filePath }.forEach { add(it) }
                allNotes.flatMap { it.imagePaths }.forEach { add(it) }
            }
            for (path in candidatePaths) {
                if (path in stillReferenced) continue
                try {
                    val f = java.io.File(path).canonicalFile
                    if (f.parentFile == filesDirCanonical && f.exists()) {
                        f.delete()
                    }
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}
    }

    fun updateUserProfile(first: String, last: String, birthDate: String) {
        _userProfile.update { it.copy(firstName = first, lastName = last, birthDate = birthDate) }
        saveCurrentAccount()
    }

    fun logout() {
        _isLoggedIn.value = false
        _userProfile.value = UserProfile("", "", "", "")
        _cars.value = emptyList()
        _activeCarId.value = "car-1"
        allRecords = mutableListOf()
        allReminders = mutableListOf()
        allDocuments = mutableListOf()
        allNotes = mutableListOf()
        allChecklistCheckedIds = mutableSetOf()
        _car.value = Car("", "", 0, "", 0)
        _records.value = emptyList()
        _reminders.value = emptyList()
        _documents.value = emptyList()
        _notes.value = emptyList()
        _checkedChecklistIds.value = emptySet()
        _linkedAuthProviders.value = emptySet()
        _notificationsEnabled.value = true
        clearPendingAuth()
        clearAuthAttemptToken()
        sharedPrefs?.edit()?.apply {
            putBoolean(KEY_IS_LOGGED_IN, false)
            remove(KEY_AUTH_SESSION_TOKEN)
            remove(KEY_YANDEX_ACCESS_TOKEN)
            remove(KEY_AUTH_PROVIDER)
            apply()
        }
    }

    fun deleteAccountAndAllData(context: Context? = null) {
        val currentPhone = _userProfile.value.phone.ifBlank {
            sharedPrefs?.getString(KEY_LAST_PHONE, "") ?: ""
        }
        val key = getPhoneKey(currentPhone)

        if (context != null) {
            val filesDirCanonical = context.filesDir.canonicalFile
            val otherAccountPaths = collectOtherAccountFilePaths(key, filesDirCanonical)
            val hasOtherAccounts = sharedPrefs?.all?.keys?.any {
                it.startsWith("account_") && it != "account_$key"
            } == true

            val referencedPaths = buildSet {
                allRecords.mapNotNull { it.receiptFilePath }.forEach { add(it) }
                allDocuments.mapNotNull { it.filePath }.forEach { add(it) }
                allNotes.flatMap { it.imagePaths }.forEach { add(it) }
            }
            for (path in referencedPaths) {
                try {
                    val f = java.io.File(path).canonicalFile
                    if (f.parentFile == filesDirCanonical && f !in otherAccountPaths && f.exists()) {
                        f.delete()
                    }
                } catch (_: Exception) {}
            }
            if (!hasOtherAccounts) {
                try {
                    context.cacheDir.listFiles()?.forEach { f ->
                        f.deleteRecursively()
                    }
                } catch (_: Exception) {}
            }
        }

        sharedPrefs?.edit()?.apply {
            if (key.isNotBlank()) {
                remove("account_$key")
                remove("draft_registration_$key")
            }
            remove(KEY_IS_LOGGED_IN)
            remove(KEY_LAST_PHONE)
            remove(KEY_AUTH_SESSION_TOKEN)
            remove(KEY_YANDEX_ACCESS_TOKEN)
            remove(KEY_AUTH_PROVIDER)
            remove("pending_auth_request_id")
            remove("pending_auth_bot_url")
            remove("pending_auth_phone")
            remove("pending_auth_mode")
            remove("pending_auth_expires_in")
            remove("pending_auth_deadline_ms")
            remove("pending_auth_client_token")
            remove("attempt_auth_token")
            remove("attempt_auth_phone_key")
            remove("attempt_auth_mode")
            remove("attempt_auth_created_at")
            apply()
        }

        _isLoggedIn.value = false
        _userProfile.value = UserProfile("", "", "", "")
        _cars.value = emptyList()
        _activeCarId.value = "car-1"
        allRecords = mutableListOf()
        allReminders = mutableListOf()
        allDocuments = mutableListOf()
        allNotes = mutableListOf()
        allChecklistCheckedIds = mutableSetOf()
        _car.value = Car("", "", 0, "", 0)
        _records.value = emptyList()
        _reminders.value = emptyList()
        _documents.value = emptyList()
        _notes.value = emptyList()
        _checkedChecklistIds.value = emptySet()
        _linkedAuthProviders.value = emptySet()
        _notificationsEnabled.value = true
    }

    private fun collectOtherAccountFilePaths(currentKey: String, filesDirCanonical: java.io.File): Set<java.io.File> {
        val prefs = sharedPrefs ?: return emptySet()
        val paths = mutableSetOf<java.io.File>()
        for ((prefKey, value) in prefs.all) {
            if (!prefKey.startsWith("account_") || prefKey == "account_$currentKey") continue
            val jsonStr = value as? String ?: continue
            try {
                val obj = JSONObject(jsonStr)
                val recArr = obj.optJSONArray("records")
                if (recArr != null) {
                    for (i in 0 until recArr.length()) {
                        val p = recArr.optJSONObject(i)?.optString("receiptFilePath", "") ?: ""
                        if (p.isNotBlank()) {
                            val f = java.io.File(p).canonicalFile
                            if (f.parentFile == filesDirCanonical) paths.add(f)
                        }
                    }
                }
                val docArr = obj.optJSONArray("documents")
                if (docArr != null) {
                    for (i in 0 until docArr.length()) {
                        val p = docArr.optJSONObject(i)?.optString("filePath", "") ?: ""
                        if (p.isNotBlank()) {
                            val f = java.io.File(p).canonicalFile
                            if (f.parentFile == filesDirCanonical) paths.add(f)
                        }
                    }
                }
                val noteArr = obj.optJSONArray("notes")
                if (noteArr != null) {
                    for (i in 0 until noteArr.length()) {
                        val imgs = noteArr.optJSONObject(i)?.optJSONArray("imagePaths") ?: continue
                        for (j in 0 until imgs.length()) {
                            val p = imgs.optString(j, "")
                            if (p.isNotBlank()) {
                                val f = java.io.File(p).canonicalFile
                                if (f.parentFile == filesDirCanonical) paths.add(f)
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }
        return paths
    }

    private fun recalcRemindersForCar(carId: String, currentMileage: Int) {
        val existingForCar = allReminders.filter { it.carId == carId }
        if (existingForCar.isEmpty()) return
        allReminders = allReminders.map { rem ->
            if (rem.carId == carId) {
                val remaining = rem.targetMileage - currentMileage
                val daysUntil = com.servicebook.util.ValidationUtils.daysUntilDate(rem.targetDate)
                val overdueDays = if (daysUntil != null && daysUntil < 0L) (-daysUntil).toInt() else 0
                rem.copy(
                    remainingKm = remaining,
                    isOverdue = remaining <= 0 || overdueDays > 0,
                    overdueDays = overdueDays
                )
            } else rem
        }.toMutableList()
    }

    data class ReminderTemplate(
        val key: String,
        val title: String,
        val defaultIntervalKm: Int,
        val defaultIntervalMonths: Int
    )

    data class LastServiceEntry(
        val templateKey: String,
        val title: String,
        val lastMileage: Int,
        val lastDate: String = "",
        val intervalKm: Int,
        val intervalMonths: Int
    )

    val standardReminderTemplates: List<ReminderTemplate> = listOf(
        ReminderTemplate(
            key = "oil",
            title = "Замена масла и фильтров",
            defaultIntervalKm = 10000,
            defaultIntervalMonths = 12
        ),
        ReminderTemplate(
            key = "brakes",
            title = "Проверка тормозной системы",
            defaultIntervalKm = 30000,
            defaultIntervalMonths = 12
        ),
        ReminderTemplate(
            key = "plugs",
            title = "Замена свечей зажигания",
            defaultIntervalKm = 30000,
            defaultIntervalMonths = 12
        ),
        ReminderTemplate(
            key = "coolant",
            title = "Замена охлаждающей жидкости",
            defaultIntervalKm = 60000,
            defaultIntervalMonths = 24
        )
    )

    fun applyLastServiceTemplates(entries: List<LastServiceEntry>) {
        if (entries.isEmpty()) return
        val carId = _activeCarId.value
        val currentMileage = _car.value.mileage
        val formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

        for (entry in entries) {
            val safeIntervalKm = entry.intervalKm.coerceAtLeast(1000)
            val safeIntervalMonths = entry.intervalMonths.coerceAtLeast(1)
            val safeLastMileage = entry.lastMileage.coerceAtLeast(0)
            val targetMileage = safeLastMileage + safeIntervalKm
            val remainingKm = targetMileage - currentMileage

            val baseDate = try {
                if (entry.lastDate.isNotBlank()) LocalDate.parse(entry.lastDate.trim(), formatter)
                else LocalDate.now()
            } catch (_: Exception) {
                LocalDate.now()
            }
            val targetDate = baseDate.plusMonths(safeIntervalMonths.toLong()).format(formatter)
            val daysUntil = com.servicebook.util.ValidationUtils.daysUntilDate(targetDate)
            val overdueDays = if (daysUntil != null && daysUntil < 0L) (-daysUntil).toInt() else 0

            val remId = "$carId-rem-${entry.templateKey}"
            val reminder = MaintenanceReminder(
                id = remId,
                title = entry.title.trim(),
                targetMileage = targetMileage,
                remainingKm = remainingKm,
                targetDate = targetDate,
                isOverdue = remainingKm <= 0 || overdueDays > 0,
                overdueDays = overdueDays,
                intervalKm = safeIntervalKm,
                intervalMonths = safeIntervalMonths,
                pushEnabled = true,
                carId = carId
            )
            allReminders.removeAll {
                it.carId == carId && (it.id == remId || it.title.equals(reminder.title, ignoreCase = true))
            }
            allReminders.add(reminder)
        }
        syncActiveCarFlows()
        saveCurrentAccount()
    }
}

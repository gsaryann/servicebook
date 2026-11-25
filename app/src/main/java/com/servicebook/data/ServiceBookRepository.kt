package com.servicebook.data

import android.content.Context
import android.content.SharedPreferences
import com.servicebook.model.Car
import com.servicebook.model.DocumentItem
import com.servicebook.model.MaintenanceReminder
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

object ServiceBookRepository {

    private const val PREFS_NAME = "servicebook_prefs"
    private const val KEY_IS_LOGGED_IN = "is_logged_in"
    private const val KEY_LAST_PHONE = "last_active_phone"

    private var sharedPrefs: SharedPreferences? = null

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _car = MutableStateFlow(Car("", "", 0, "", 0))
    val car: StateFlow<Car> = _car.asStateFlow()

    private val _userProfile = MutableStateFlow(UserProfile("", "", "", ""))
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    private val _records = MutableStateFlow<List<ServiceRecord>>(emptyList())
    val records: StateFlow<List<ServiceRecord>> = _records.asStateFlow()

    private val _reminders = MutableStateFlow<List<MaintenanceReminder>>(emptyList())
    val reminders: StateFlow<List<MaintenanceReminder>> = _reminders.asStateFlow()

    private val _documents = MutableStateFlow<List<DocumentItem>>(emptyList())
    val documents: StateFlow<List<DocumentItem>> = _documents.asStateFlow()

    var activeAuthCode: String = ""
        private set

    fun generateNewAuthCode(): String {
        val code = (1000..9999).random().toString()
        activeAuthCode = code
        return code
    }

    fun verifyAuthCode(enteredCode: String): Boolean {
        return activeAuthCode.isNotBlank() && enteredCode.trim() == activeAuthCode.trim()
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

    fun init(context: Context) {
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

            val carObj = userObj.optJSONObject("car")
            if (carObj != null) {
                val brand = carObj.optString("brand", "")
                val model = carObj.optString("model", "")
                val year = carObj.optInt("year", 2020)
                val engine = carObj.optString("engine", "")
                val mileage = carObj.optInt("mileage", 0)
                _car.value = Car(brand, model, year, engine, mileage)
                if (brand.isNotBlank() && mileage > 0) {
                    generateRemindersForMileage(mileage)
                } else {
                    _reminders.value = emptyList()
                }
            } else {
                _car.value = Car("", "", 0, "", 0)
                _reminders.value = emptyList()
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
                            receiptFilePath = if (r.has("receiptFilePath") && !r.isNull("receiptFilePath")) r.getString("receiptFilePath") else null
                        )
                    )
                }
            }
            _records.value = recList

            val docList = mutableListOf<DocumentItem>()
            val docArray = userObj.optJSONArray("documents")
            if (docArray != null) {
                for (i in 0 until docArray.length()) {
                    val d = docArray.getJSONObject(i)
                    docList.add(
                        DocumentItem(
                            id = d.getString("id"),
                            title = d.getString("title"),
                            date = d.getString("date"),
                            fileFormat = d.optString("fileFormat", "JPG"),
                            fileSize = d.optString("fileSize", ""),
                            isReceipt = d.optBoolean("isReceipt", true),
                            drawableResName = d.optString("drawableResName", "receipt_oil"),
                            filePath = if (d.has("filePath") && !d.isNull("filePath")) d.getString("filePath") else null
                        )
                    )
                }
            }
            _documents.value = docList
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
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

                val carObj = JSONObject().apply {
                    put("brand", _car.value.brand)
                    put("model", _car.value.model)
                    put("year", _car.value.year)
                    put("engine", _car.value.engine)
                    put("mileage", _car.value.mileage)
                }
                put("car", carObj)

                val recArray = JSONArray()
                for (r in _records.value) {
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
                        if (r.receiptFilePath != null) put("receiptFilePath", r.receiptFilePath)
                    }
                    recArray.put(rObj)
                }
                put("records", recArray)

                val docArray = JSONArray()
                for (d in _documents.value) {
                    val dObj = JSONObject().apply {
                        put("id", d.id)
                        put("title", d.title)
                        put("date", d.date)
                        put("fileFormat", d.fileFormat)
                        put("fileSize", d.fileSize)
                        put("isReceipt", d.isReceipt)
                        put("drawableResName", d.drawableResName)
                        if (d.filePath != null) put("filePath", d.filePath)
                    }
                    docArray.put(dObj)
                }
                put("documents", docArray)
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
        _userProfile.value = UserProfile(
            firstName = firstName.trim(),
            lastName = lastName.trim(),
            birthDate = birthDate.trim(),
            phone = phone.trim()
        )
        _car.value = Car("", "", 0, "", 0)
        _records.value = emptyList()
        _documents.value = emptyList()
        _reminders.value = emptyList()
        // NOT logged in until code is verified!
    }

    fun completeRegistrationAndLogin() {
        _isLoggedIn.value = true
        saveCurrentAccount()
    }

    fun completeRegistrationAndLogin(first: String, last: String, birthDate: String, phone: String) {
        prepareRegistration(first, last, birthDate, phone)
        completeRegistrationAndLogin()
    }

    fun completeLogin(phone: String) {
        val loaded = loadAccountByPhone(phone)
        if (!loaded) {
            val current = _userProfile.value
            _userProfile.value = if (current.phone == phone && current.firstName.isNotBlank()) {
                current
            } else {
                UserProfile(phone = phone)
            }
            _car.value = Car("", "", 0, "", 0)
            _records.value = emptyList()
            _documents.value = emptyList()
            _reminders.value = emptyList()
        }
        _isLoggedIn.value = true
        saveCurrentAccount()
    }

    fun loadCarAndRecordsOnly(phone: String) {
        val key = getPhoneKey(phone)
        val prefs = sharedPrefs ?: return
        val jsonStr = prefs.getString("account_$key", null) ?: return
        try {
            val userObj = JSONObject(jsonStr)
            val carObj = userObj.optJSONObject("car")
            if (carObj != null) {
                val brand = carObj.optString("brand", "")
                val model = carObj.optString("model", "")
                val year = carObj.optInt("year", 2020)
                val engine = carObj.optString("engine", "")
                val mileage = carObj.optInt("mileage", 0)
                _car.value = Car(brand, model, year, engine, mileage)
                if (brand.isNotBlank() && mileage > 0) {
                    generateRemindersForMileage(mileage)
                } else {
                    _reminders.value = emptyList()
                }
            }

            val recList = mutableListOf<ServiceRecord>()
            val recArr = userObj.optJSONArray("records")
            if (recArr != null) {
                for (i in 0 until recArr.length()) {
                    val obj = recArr.getJSONObject(i)
                    recList.add(
                        ServiceRecord(
                            id = obj.optString("id", "rec-$i"),
                            title = obj.optString("title", ""),
                            category = obj.optString("category", ""),
                            date = obj.optString("date", ""),
                            mileage = obj.optInt("mileage", 0),
                            price = obj.optInt("price", 0),
                            note = obj.optString("note", ""),
                            receiptFileName = obj.optString("receiptFileName", ""),
                            receiptFileSize = obj.optString("receiptFileSize", ""),
                            receiptDrawableName = obj.optString("receiptDrawableName", "receipt_oil"),
                            receiptFilePath = obj.optString("receiptFilePath", null)
                        )
                    )
                }
            }
            _records.value = recList

            val docList = mutableListOf<DocumentItem>()
            val docArr = userObj.optJSONArray("documents")
            if (docArr != null) {
                for (i in 0 until docArr.length()) {
                    val obj = docArr.getJSONObject(i)
                    docList.add(
                        DocumentItem(
                            id = obj.optString("id", "doc-$i"),
                            title = obj.optString("title", ""),
                            date = obj.optString("date", ""),
                            fileFormat = obj.optString("fileFormat", "PDF"),
                            fileSize = obj.optString("fileSize", "0 КБ"),
                            isReceipt = obj.optBoolean("isReceipt", false),
                            drawableResName = obj.optString("drawableResName", "receipt_oil"),
                            filePath = obj.optString("filePath", null)
                        )
                    )
                }
            }
            _documents.value = docList
        } catch (_: Exception) {}
    }

    suspend fun fetchYandexProfile(token: String) = withContext(Dispatchers.IO) {
        try {
            val url = java.net.URL("https://login.yandex.ru/info?format=json")
            val conn = url.openConnection() as java.net.HttpURLConnection
            conn.setRequestProperty("Authorization", "OAuth $token")
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            if (conn.responseCode == 200) {
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseText)
                val realName = json.optString("real_name", "").trim()
                val firstName = json.optString("first_name", "").ifBlank {
                    realName.split(" ").firstOrNull() ?: ""
                }
                val lastName = json.optString("last_name", "").ifBlank {
                    realName.split(" ").drop(1).joinToString(" ")
                }
                val birthday = json.optString("birthday", "")
                var formattedBirth = if (birthday.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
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

                if (formattedBirth.isBlank()) {
                    val existingKey = getPhoneKey(cleanPhone)
                    val existingJson = sharedPrefs?.getString("account_$existingKey", null)
                    if (existingJson != null) {
                        val existingBirth = JSONObject(existingJson).optString("birthDate", "")
                        if (existingBirth.isNotBlank()) {
                            formattedBirth = existingBirth
                        }
                    }
                }
                
                _userProfile.value = UserProfile(
                    firstName = firstName,
                    lastName = lastName,
                    birthDate = formattedBirth,
                    phone = cleanPhone
                )
                loadCarAndRecordsOnly(cleanPhone)
                _isLoggedIn.value = true
                saveCurrentAccount()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun saveCar(brand: String, model: String, year: Int, engine: String, mileage: Int) {
        _car.value = Car(
            brand = brand.trim(),
            model = model.trim(),
            year = year,
            engine = engine.trim(),
            mileage = mileage
        )
        if (brand.isNotBlank() && mileage > 0) {
            generateRemindersForMileage(mileage)
        } else {
            _reminders.value = emptyList()
        }
        saveCurrentAccount()
    }

    fun updateCar(brand: String, model: String, year: Int, engine: String, mileage: Int) {
        saveCar(brand, model, year, engine, mileage)
    }

    fun updateCar(car: Car) {
        _car.value = car
        if (car.brand.isNotBlank() && car.mileage > 0) {
            generateRemindersForMileage(car.mileage)
        }
        saveCurrentAccount()
    }

    fun updateMileage(mileage: Int) {
        _car.update { it.copy(mileage = mileage) }
        generateRemindersForMileage(mileage)
        saveCurrentAccount()
    }

    fun addRecord(record: ServiceRecord) {
        _records.update { listOf(record) + it }
        if (record.mileage > _car.value.mileage) {
            _car.update { it.copy(mileage = record.mileage) }
            generateRemindersForMileage(record.mileage)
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
            receiptFilePath = receiptFilePath
        )
        addRecord(newRecord)
    }

    fun deleteRecord(recordId: String) {
        _records.update { list -> list.filterNot { it.id == recordId } }
        saveCurrentAccount()
    }

    fun addDocument(
        title: String,
        format: String,
        size: String,
        isReceipt: Boolean,
        filePath: String? = null
    ) {
        val newDoc = DocumentItem(
            id = "doc-${System.currentTimeMillis()}",
            title = title.trim(),
            date = "Сегодня",
            fileFormat = format.uppercase(),
            fileSize = size,
            isReceipt = isReceipt,
            drawableResName = "receipt_oil",
            filePath = filePath
        )
        _documents.update { listOf(newDoc) + it }
        saveCurrentAccount()
    }

    fun updateReminder(
        reminderId: String,
        targetMileage: Int,
        targetDate: String,
        intervalKm: Int = 10000,
        intervalMonths: Int = 12,
        push: Boolean = true
    ) {
        _reminders.update { list ->
            list.map { rem ->
                if (rem.id == reminderId) {
                    val remaining = targetMileage - _car.value.mileage
                    rem.copy(
                        targetMileage = targetMileage,
                        targetDate = targetDate,
                        intervalKm = intervalKm,
                        intervalMonths = intervalMonths,
                        pushEnabled = push,
                        remainingKm = remaining,
                        isOverdue = remaining <= 0
                    )
                } else rem
            }
        }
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
        val newDoc = DocumentItem(
            id = "doc-${System.currentTimeMillis()}",
            title = title.trim(),
            date = "Сегодня",
            fileFormat = fileFormat.uppercase(),
            fileSize = fileSize,
            isReceipt = isReceipt,
            drawableResName = drawableResName,
            filePath = filePath
        )
        _documents.update { listOf(newDoc) + it }
        saveCurrentAccount()
    }

    fun deleteDocument(docId: String) {
        _documents.update { list -> list.filterNot { it.id == docId } }
        saveCurrentAccount()
    }

    fun updateUserProfile(first: String, last: String, birthDate: String) {
        _userProfile.update { it.copy(firstName = first, lastName = last, birthDate = birthDate) }
        saveCurrentAccount()
    }

    fun logout() {
        _isLoggedIn.value = false
        sharedPrefs?.edit()?.apply {
            putBoolean(KEY_IS_LOGGED_IN, false)
            apply()
        }
    }

    private fun generateRemindersForMileage(currentMileage: Int) {
        val list = mutableListOf<MaintenanceReminder>()

        val oilInterval = 10000
        val nextOil = ((currentMileage / oilInterval) + 1) * oilInterval
        val oilDiff = nextOil - currentMileage
        list.add(
            MaintenanceReminder(
                id = "rem-oil",
                title = "Замена масла и фильтров",
                targetMileage = nextOil,
                remainingKm = oilDiff,
                targetDate = "Через 6 месяцев",
                isOverdue = oilDiff <= 0,
                intervalKm = 10000
            )
        )

        val brakeInterval = 30000
        val nextBrake = ((currentMileage / brakeInterval) + 1) * brakeInterval
        val brakeDiff = nextBrake - currentMileage
        list.add(
            MaintenanceReminder(
                id = "rem-brakes",
                title = "Проверка тормозной системы",
                targetMileage = nextBrake,
                remainingKm = brakeDiff,
                targetDate = "Через 1 год",
                isOverdue = brakeDiff <= 0,
                intervalKm = 30000
            )
        )

        val plugsInterval = 30000
        val nextPlugs = ((currentMileage / plugsInterval) + 1) * plugsInterval
        val plugsDiff = nextPlugs - currentMileage
        list.add(
            MaintenanceReminder(
                id = "rem-plugs",
                title = "Замена свечей зажигания",
                targetMileage = nextPlugs,
                remainingKm = plugsDiff,
                targetDate = "Через 1 год",
                isOverdue = plugsDiff <= 0,
                intervalKm = 30000
            )
        )

        val coolantInterval = 60000
        val nextCoolant = ((currentMileage / coolantInterval) + 1) * coolantInterval
        val coolantDiff = nextCoolant - currentMileage
        list.add(
            MaintenanceReminder(
                id = "rem-coolant",
                title = "Замена охлаждающей жидкости",
                targetMileage = nextCoolant,
                remainingKm = coolantDiff,
                targetDate = "Через 2 года",
                isOverdue = coolantDiff <= 0,
                intervalKm = 60000
            )
        )

        _reminders.value = list
    }
}

package com.servicebook.data

import com.servicebook.model.ServiceRecord
import com.servicebook.util.ValidationUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AdversarialQaTest {

    private lateinit var fakePrefs: FakeSharedPreferences

    @Before
    fun setUp() {
        fakePrefs = FakeSharedPreferences()
        ServiceBookRepository.initForTesting(fakePrefs)
    }

    @Test
    fun validationRejectsGarbageNamesAndInvalidDates() {
        assertFalse(ValidationUtils.isValidName("--"))
        assertFalse(ValidationUtils.isValidName(" - - "))
        assertFalse(ValidationUtils.isValidName("А"))
        assertTrue(ValidationUtils.isValidName("Иван"))
        assertTrue(ValidationUtils.isValidName("Анна-Мария"))

        assertFalse(ValidationUtils.isValidDate("29.02.2026"))
        assertFalse(ValidationUtils.isValidDate("31.04.2026"))
        assertFalse(ValidationUtils.isValidDate("99.99.9999"))
        assertFalse(ValidationUtils.isValidDate("abc"))
        assertTrue(ValidationUtils.isValidDate("29.02.2024"))

        assertFalse(ValidationUtils.isValidBirthDateDigits("29022026"))
        assertFalse(ValidationUtils.isValidBirthDateDigits("31122035"))
        assertTrue(ValidationUtils.isValidBirthDateDigits("15051995"))
    }

    @Test
    fun logoutClearsInMemoryStateAndTokensWhileKeepingAccountInPrefs() {
        ServiceBookRepository.completeRegistrationAndLogin(
            first = "Иван",
            last = "Петров",
            birthDate = "15.05.1995",
            phone = "+7 (999) 111-22-33"
        )
        ServiceBookRepository.saveCar("Lada", "Granta", 2018, "1.6", 85000)
        ServiceBookRepository.saveAuthSessionToken("session-123")
        ServiceBookRepository.saveYandexAccessToken("yandex-456")

        ServiceBookRepository.logout()

        assertFalse(ServiceBookRepository.isLoggedIn.value)
        assertEquals("", ServiceBookRepository.userProfile.value.phone)
        assertEquals("", ServiceBookRepository.userProfile.value.firstName)
        assertTrue(ServiceBookRepository.cars.value.isEmpty())
        assertTrue(ServiceBookRepository.records.value.isEmpty())
        assertTrue(ServiceBookRepository.reminders.value.isEmpty())
        assertNull(ServiceBookRepository.getAuthSessionToken())
        assertNull(ServiceBookRepository.getYandexAccessToken())

        // Re-login restores saved account and car
        assertEquals(LoginResult.SUCCESS, ServiceBookRepository.completeLogin("+7 (999) 111-22-33"))
        assertEquals("Lada", ServiceBookRepository.car.value.brand)
        assertEquals(85000, ServiceBookRepository.car.value.mileage)
    }

    @Test
    fun multiCarIsolationAndSwitchingPreservesPerCarData() {
        ServiceBookRepository.completeRegistrationAndLogin(
            first = "Иван",
            last = "Петров",
            birthDate = "15.05.1995",
            phone = "+7 (999) 222-33-44"
        )
        ServiceBookRepository.saveCar("Lada", "Granta", 2018, "1.6", 85000)
        ServiceBookRepository.addRecord(
            title = "Замена масла",
            category = "Масло",
            date = "10.11.2026",
            mileage = 86000,
            price = 4500,
            note = "Mobil",
            receiptFileName = "receipt.jpg",
            receiptFileSize = "1 МБ"
        )

        val secondCar = ServiceBookRepository.addNewCar("Kia", "Rio", 2021, "1.6", 42000)
        assertEquals("Kia", ServiceBookRepository.car.value.brand)
        assertTrue(ServiceBookRepository.records.value.isEmpty())
        assertTrue(ServiceBookRepository.documents.value.isEmpty())

        ServiceBookRepository.addRecord(
            title = "Шиномонтаж",
            category = "Шины",
            date = "12.11.2026",
            mileage = 42500,
            price = 2500,
            note = ""
        )
        assertEquals(1, ServiceBookRepository.records.value.size)

        ServiceBookRepository.switchCar("car-1")
        assertEquals("Lada", ServiceBookRepository.car.value.brand)
        assertEquals(1, ServiceBookRepository.records.value.size)
        assertEquals("Замена масла", ServiceBookRepository.records.value.first().title)
        assertEquals(1, ServiceBookRepository.documents.value.size)

        ServiceBookRepository.switchCar(secondCar.id)
        assertEquals("Kia", ServiceBookRepository.car.value.brand)
        assertEquals(1, ServiceBookRepository.records.value.size)
        assertEquals("Шиномонтаж", ServiceBookRepository.records.value.first().title)
    }

    @Test
    fun deleteDocumentClearsReceiptDocIdAndUpdateRecordAndRemindersPersist() {
        ServiceBookRepository.completeRegistrationAndLogin(
            first = "Анна",
            last = "Смирнова",
            birthDate = "01.02.1998",
            phone = "+7 (999) 333-44-55"
        )
        ServiceBookRepository.saveCar("Hyundai", "Solaris", 2020, "1.6", 60000)
        ServiceBookRepository.addRecord(
            title = "Замена свечей",
            category = "Другое",
            date = "15.11.2026",
            mileage = 61000,
            price = 3200,
            note = "NGK",
            receiptFileName = "plugs.jpg",
            receiptFileSize = "800 КБ"
        )

        val rec = ServiceBookRepository.records.value.first()
        val docId = rec.receiptDocId
        assertNotNull(docId)

        ServiceBookRepository.deleteDocument(docId!!)
        assertTrue(ServiceBookRepository.documents.value.isEmpty())
        assertNull(ServiceBookRepository.records.value.first().receiptDocId)

        ServiceBookRepository.updateRecord(rec.copy(title = "Замена свечей и катушек", price = 7800, receiptDocId = null))
        assertEquals("Замена свечей и катушек", ServiceBookRepository.records.value.first().title)
        assertEquals(7800, ServiceBookRepository.records.value.first().price)

        ServiceBookRepository.addReminder("Замена масла АКПП", 40000, 24)
        ServiceBookRepository.setNotificationsEnabled(false)

        ServiceBookRepository.logout()
        assertEquals(LoginResult.SUCCESS, ServiceBookRepository.completeLogin("+7 (999) 333-44-55"))
        assertFalse(ServiceBookRepository.notificationsEnabled.value)
        assertTrue(ServiceBookRepository.reminders.value.any { it.title == "Замена масла АКПП" })
    }

    @Test
    fun updateMileageWorksEvenWhenCarsListIsEmpty() {
        ServiceBookRepository.updateMileage(12345)
        assertEquals(12345, ServiceBookRepository.car.value.mileage)
    }

    @Test
    fun yandexAndTelegramLinkSameAccountByPhoneInBothDirections() {
        // 1. Register via Telegram first
        ServiceBookRepository.completeRegistrationAndLogin(
            first = "Гагик",
            last = "Сарьян",
            birthDate = "10.04.2002",
            phone = "+7 (999) 555-66-77"
        )
        ServiceBookRepository.saveCar("Lada", "Vesta", 2021, "1.6", 54000)
        ServiceBookRepository.addRecord("ТО-1", "Масло", "01.11.2026", 54500, 5000, "")
        ServiceBookRepository.logout()

        // 2. Log in via Yandex ID with the same phone (different name/missing birthday on Yandex)
        val yandexJson = org.json.JSONObject().apply {
            put("first_name", "Gagik")
            put("last_name", "Other")
            put("birthday", "")
            put("default_phone", org.json.JSONObject().put("number", "89995556677"))
        }
        ServiceBookRepository.applyYandexProfileJson(yandexJson)

        assertTrue(ServiceBookRepository.isLoggedIn.value)
        // Existing profile, car and records are preserved (linked, not overwritten!)
        assertEquals("Гагик", ServiceBookRepository.userProfile.value.firstName)
        assertEquals("10.04.2002", ServiceBookRepository.userProfile.value.birthDate)
        assertEquals("Vesta", ServiceBookRepository.car.value.model)
        assertEquals(1, ServiceBookRepository.records.value.size)

        // 3. Logout and log back in via Telegram -> still the same linked account
        ServiceBookRepository.logout()
        assertEquals(LoginResult.SUCCESS, ServiceBookRepository.completeLogin("+7 (999) 555-66-77"))
        assertEquals("Vesta", ServiceBookRepository.car.value.model)
        assertEquals(1, ServiceBookRepository.records.value.size)
    }
}

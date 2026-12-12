package com.servicebook.data

import com.servicebook.util.ValidationUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ReminderLifecycleTest {

    private lateinit var fakePrefs: FakeSharedPreferences

    @Before
    fun setUp() {
        fakePrefs = FakeSharedPreferences()
        ServiceBookRepository.initForTesting(fakePrefs)
        ServiceBookRepository.completeRegistrationAndLogin("Гагик", "Тест", "01.01.2000", "+7 (999) 222-33-44")
        ServiceBookRepository.saveCar("Lada", "Vesta", 2015, "1.6 л", 255)
    }

    @Test
    fun addingServiceRecordResetsOverdueMatchingReminder() {
        val oilRem = ServiceBookRepository.reminders.value.first { it.title.contains("масла", ignoreCase = true) }
        ServiceBookRepository.updateReminder(
            reminderId = oilRem.id,
            targetMileage = 500,
            targetDate = "12.06.2027",
            intervalKm = 10000,
            intervalMonths = 6
        )

        // Drive past target -> reminder becomes overdue
        ServiceBookRepository.updateMileage(550)
        val overdueOil = ServiceBookRepository.reminders.value.first { it.id == oilRem.id }
        assertTrue(overdueOil.isOverdue)
        assertEquals(-50, overdueOil.remainingKm)

        // Add matching oil change record -> reminder automatically shifts forward
        ServiceBookRepository.addRecord(
            title = "Замена масла",
            category = "Масло",
            date = "12.12.2026",
            mileage = 550,
            price = 4500,
            note = "5W-40"
        )

        val updatedOil = ServiceBookRepository.reminders.value.first { it.id == oilRem.id }
        assertFalse(updatedOil.isOverdue)
        assertEquals(10550, updatedOil.targetMileage)
        assertEquals(10000, updatedOil.remainingKm)
        assertTrue(ValidationUtils.isValidDate(updatedOil.targetDate))
    }

    @Test
    fun addingOldHistoricalRecordDoesNotMoveFutureReminderBackwards() {
        ServiceBookRepository.updateMileage(50000)
        val oilRem = ServiceBookRepository.reminders.value.first { it.title.contains("масла", ignoreCase = true) }
        ServiceBookRepository.updateReminder(
            reminderId = oilRem.id,
            targetMileage = 58000,
            targetDate = "12.06.2027",
            intervalKm = 10000,
            intervalMonths = 6
        )

        // Add an old record from 30000 km -> should NOT pull targetMileage back from 58000 to 40000
        ServiceBookRepository.addRecord(
            title = "Замена масла (старая)",
            category = "Масло",
            date = "10.01.2024",
            mileage = 30000,
            price = 3200,
            note = ""
        )

        val unchangedOil = ServiceBookRepository.reminders.value.first { it.id == oilRem.id }
        assertEquals(58000, unchangedOil.targetMileage)
        assertEquals(8000, unchangedOil.remainingKm)
        assertFalse(unchangedOil.isOverdue)
    }

    @Test
    fun completeReminderShiftsOverdueReminderForward() {
        val oilRem = ServiceBookRepository.reminders.value.first { it.title.contains("масла", ignoreCase = true) }
        ServiceBookRepository.updateReminder(
            reminderId = oilRem.id,
            targetMileage = 500,
            targetDate = "12.06.2027",
            intervalKm = 7500,
            intervalMonths = 6
        )
        ServiceBookRepository.updateMileage(600)
        assertTrue(ServiceBookRepository.reminders.value.first { it.id == oilRem.id }.isOverdue)

        ServiceBookRepository.completeReminder(oilRem.id)

        val completed = ServiceBookRepository.reminders.value.first { it.id == oilRem.id }
        assertFalse(completed.isOverdue)
        assertEquals(8100, completed.targetMileage)
        assertEquals(7500, completed.remainingKm)
    }

    @Test
    fun defaultRemindersAndNewDocumentsUseValidCalendarDates() {
        val reminders = ServiceBookRepository.reminders.value
        assertEquals(4, reminders.size)
        for (r in reminders) {
            assertTrue("Expected valid dd.MM.yyyy date for ${r.title}, got ${r.targetDate}", ValidationUtils.isValidDate(r.targetDate))
        }
        assertEquals(6, reminders.first { it.title.contains("масла", ignoreCase = true) }.intervalMonths)
        assertEquals(24, reminders.first { it.title.contains("охлаждающей", ignoreCase = true) }.intervalMonths)

        ServiceBookRepository.addDocument("Чек · Замена масла", "JPG", "1.1 МБ", true)
        val doc = ServiceBookRepository.documents.value.first()
        assertTrue("Expected valid dd.MM.yyyy date, got ${doc.date}", ValidationUtils.isValidDate(doc.date))
    }
}

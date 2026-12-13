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

    private fun seedOilReminder(lastMileage: Int = 0) {
        ServiceBookRepository.applyLastServiceTemplates(
            listOf(
                ServiceBookRepository.LastServiceEntry(
                    templateKey = "oil",
                    title = "Замена масла и фильтров",
                    lastMileage = lastMileage,
                    intervalKm = 10000,
                    intervalMonths = 12
                )
            )
        )
    }

    @Test
    fun addingServiceRecordResetsOverdueMatchingReminder() {
        seedOilReminder(lastMileage = 0)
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
        seedOilReminder(lastMileage = 48000)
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
        seedOilReminder(lastMileage = 0)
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
        assertEquals(500, completed.previousTargetMileage)

        // Undo completion -> returns back to overdue state at 500 km
        ServiceBookRepository.undoCompleteReminder(oilRem.id)
        val restored = ServiceBookRepository.reminders.value.first { it.id == oilRem.id }
        assertTrue(restored.isOverdue)
        assertEquals(500, restored.targetMileage)
        assertEquals(-100, restored.remainingKm)
        assertEquals(null, restored.previousTargetMileage)

        // Rename reminder via updateReminder
        ServiceBookRepository.updateReminder(
            reminderId = oilRem.id,
            targetMileage = 500,
            targetDate = "12.06.2027",
            intervalKm = 7500,
            intervalMonths = 6,
            title = "Масло двигателя 5W-40"
        )
        assertEquals("Масло двигателя 5W-40", ServiceBookRepository.reminders.value.first { it.id == oilRem.id }.title)
    }

    @Test
    fun newCarStartsWithNoFakeRemindersAndOptionalTemplatesCalculateHonestly() {
        // Fresh car should have 0 reminders until the user opts in
        assertTrue(ServiceBookRepository.reminders.value.isEmpty())

        // User has 95 000 km and chooses ONLY oil (last changed at 83 000 km -> already overdue by 2 000 km)
        // and brakes (last checked at 80 000 km -> 15 000 km remaining)
        ServiceBookRepository.updateMileage(95000)
        ServiceBookRepository.applyLastServiceTemplates(
            listOf(
                ServiceBookRepository.LastServiceEntry(
                    templateKey = "oil",
                    title = "Замена масла и фильтров",
                    lastMileage = 83000,
                    intervalKm = 10000,
                    intervalMonths = 12
                ),
                ServiceBookRepository.LastServiceEntry(
                    templateKey = "brakes",
                    title = "Проверка тормозной системы",
                    lastMileage = 80000,
                    intervalKm = 30000,
                    intervalMonths = 12
                )
            )
        )

        val reminders = ServiceBookRepository.reminders.value
        assertEquals(2, reminders.size)
        val oil = reminders.first { it.title.contains("масла", ignoreCase = true) }
        val brakes = reminders.first { it.title.contains("тормоз", ignoreCase = true) }
        assertTrue(oil.isOverdue)
        assertEquals(93000, oil.targetMileage)
        assertEquals(-2000, oil.remainingKm)
        assertFalse(brakes.isOverdue)
        assertEquals(110000, brakes.targetMileage)
        assertEquals(15000, brakes.remainingKm)
        for (r in reminders) {
            assertTrue("Expected valid dd.MM.yyyy date for ${r.title}, got ${r.targetDate}", ValidationUtils.isValidDate(r.targetDate))
        }

        ServiceBookRepository.addDocument("Чек · Замена масла", "JPG", "1.1 МБ", true)
        val doc = ServiceBookRepository.documents.value.first()
        assertTrue("Expected valid dd.MM.yyyy date, got ${doc.date}", ValidationUtils.isValidDate(doc.date))
    }

    @Test
    fun reminderBecomesOverdueWhenTargetDatePassesEvenIfMileageRemaining() {
        seedOilReminder(lastMileage = 0)
        val oilRem = ServiceBookRepository.reminders.value.first { it.title.contains("масла", ignoreCase = true) }
        val pastDate = java.time.LocalDate.now().minusDays(4)
            .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))

        ServiceBookRepository.updateReminder(
            reminderId = oilRem.id,
            targetMileage = 10000,
            targetDate = pastDate,
            intervalKm = 10000,
            intervalMonths = 6
        )

        val updated = ServiceBookRepository.reminders.value.first { it.id == oilRem.id }
        assertTrue(updated.isOverdue)
        assertEquals(4, updated.overdueDays)
        assertTrue(updated.remainingKm > 0)

        // Relative future date hints
        val today = java.time.LocalDate.of(2026, 12, 13)
        assertEquals("сегодня", ValidationUtils.formatReminderDateHint("13.12.2026", today))
        assertEquals("завтра", ValidationUtils.formatReminderDateHint("14.12.2026", today))
        assertEquals("через 3 дня", ValidationUtils.formatReminderDateHint("16.12.2026", today))
        assertEquals("до 12.06.2027", ValidationUtils.formatReminderDateHint("12.06.2027", today))
    }

    @Test
    fun nextCycleCalculatesStrictlyFromServiceRecordMileage() {
        // Oil due at 90 000, car is now at 95 000, user records oil change done at 92 000
        ServiceBookRepository.updateMileage(95000)
        seedOilReminder(lastMileage = 80000) // target = 90 000 (overdue)
        val oilRem = ServiceBookRepository.reminders.value.first()
        assertEquals(90000, oilRem.targetMileage)
        assertTrue(oilRem.isOverdue)

        ServiceBookRepository.addRecord(
            title = "Замена масла",
            category = "Масло",
            date = "13.12.2026",
            mileage = 92000,
            price = 5000,
            note = ""
        )

        val updated = ServiceBookRepository.reminders.value.first { it.id == oilRem.id }
        assertEquals(102000, updated.targetMileage)
        assertEquals(7000, updated.remainingKm)
        assertFalse(updated.isOverdue)
    }
}

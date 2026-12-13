package com.servicebook.data

import com.servicebook.ui.screens.AppSeason
import com.servicebook.ui.screens.currentSeasonForMonth
import com.servicebook.ui.screens.seasonalChecklistFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NotesAndDocumentsTest {

    private lateinit var fakePrefs: FakeSharedPreferences

    @Before
    fun setUp() {
        fakePrefs = FakeSharedPreferences()
        ServiceBookRepository.initForTesting(fakePrefs)
        ServiceBookRepository.completeRegistrationAndLogin("Гагик", "Тест", "01.01.2000", "+7 (999) 333-44-55")
        ServiceBookRepository.saveCar("Lada", "Vesta", 2015, "1.6 л", 255)
    }

    @Test
    fun formatDocumentTitleUsesUnifiedFormatWithoutDates() {
        assertEquals("Чек · Замена масла", ServiceBookRepository.formatDocumentTitle("Замена масла", isReceipt = true))
        assertEquals("Заказ-наряд · Тормозные колодки", ServiceBookRepository.formatDocumentTitle("Тормозные колодки", isReceipt = false))
        assertEquals("Чек · Обслуживание", ServiceBookRepository.formatDocumentTitle("", isReceipt = true))
        assertEquals("Заказ-наряд · ТО", ServiceBookRepository.formatDocumentTitle("Заказ-наряд · ТО", isReceipt = false))
    }

    @Test
    fun updateDocumentRenamesAndMovesFolderAndPersists() {
        ServiceBookRepository.addDocument("Чек · Запчасти", "JPG", "1.0 МБ", true)
        val doc = ServiceBookRepository.documents.value.first()

        ServiceBookRepository.updateDocument(doc.id, "Заказ-наряд · Подвеска", isReceipt = false)

        val updated = ServiceBookRepository.documents.value.first { it.id == doc.id }
        assertEquals("Заказ-наряд · Подвеска", updated.title)
        assertFalse(updated.isReceipt)

        // Reload from JSON persistence
        ServiceBookRepository.logout()
        ServiceBookRepository.completeLogin("+7 (999) 333-44-55")
        val reloaded = ServiceBookRepository.documents.value.first { it.id == doc.id }
        assertEquals("Заказ-наряд · Подвеска", reloaded.title)
        assertFalse(reloaded.isReceipt)
    }

    @Test
    fun notesCrudIsolationByCarAndJsonPersistence() {
        val car1Id = ServiceBookRepository.activeCarId.value
        val n1 = ServiceBookRepository.addNote("Скрип колодок", "Проверить направляющие", listOf("/tmp/img1.jpg"))
        assertEquals(1, ServiceBookRepository.notes.value.size)
        assertEquals("Скрип колодок", ServiceBookRepository.notes.value.first().title)

        // Update note
        ServiceBookRepository.updateNote(n1.id, "Скрип спереди", "Смазать суппорт", listOf("/tmp/img1.jpg", "/tmp/img2.jpg"))
        assertEquals("Скрип спереди", ServiceBookRepository.notes.value.first().title)
        assertEquals(2, ServiceBookRepository.notes.value.first().imagePaths.size)

        // Add second car -> notes must be isolated per car
        val car2 = ServiceBookRepository.addNewCar("Toyota", "Camry", 2019, "2.5 л", 84000)
        assertTrue(ServiceBookRepository.notes.value.isEmpty())
        ServiceBookRepository.addNote("Давление шин", "2.3 атм")
        assertEquals(1, ServiceBookRepository.notes.value.size)

        // Switch back to car1
        ServiceBookRepository.switchCar(car1Id)
        assertEquals(1, ServiceBookRepository.notes.value.size)
        assertEquals("Скрип спереди", ServiceBookRepository.notes.value.first().title)

        // Persistence round-trip
        ServiceBookRepository.logout()
        ServiceBookRepository.completeLogin("+7 (999) 333-44-55")
        assertEquals(1, ServiceBookRepository.notes.value.size)
        assertEquals(2, ServiceBookRepository.notes.value.first().imagePaths.size)

        // Delete note
        ServiceBookRepository.deleteNote(n1.id)
        assertTrue(ServiceBookRepository.notes.value.isEmpty())

        // Car2 note still intact
        ServiceBookRepository.switchCar(car2.id)
        assertEquals(1, ServiceBookRepository.notes.value.size)
    }

    @Test
    fun notesEnforceMaxFiveImagesPerNote() {
        val sevenPhotos = (1..7).map { "/tmp/photo_$it.jpg" }
        val note = ServiceBookRepository.addNote("Много фото", "Проверка лимита", sevenPhotos)
        assertEquals(ServiceBookRepository.MAX_NOTE_IMAGES, note.imagePaths.size)
        assertEquals(5, ServiceBookRepository.notes.value.first().imagePaths.size)

        val eightPhotos = (1..8).map { "/tmp/updated_$it.jpg" }
        ServiceBookRepository.updateNote(note.id, "Обновлено", "Лимит", eightPhotos)
        assertEquals(5, ServiceBookRepository.notes.value.first().imagePaths.size)
    }

    @Test
    fun relativeDateFormatterAndLegacyDocumentDateMigration() {
        val today = java.time.LocalDate.of(2026, 12, 13)
        assertEquals("Сегодня", com.servicebook.util.ValidationUtils.formatRelativeDate("13.12.2026", today))
        assertEquals("Вчера", com.servicebook.util.ValidationUtils.formatRelativeDate("12.12.2026", today))
        assertEquals("2 дня назад", com.servicebook.util.ValidationUtils.formatRelativeDate("11.12.2026", today))
        assertEquals("4 дня назад", com.servicebook.util.ValidationUtils.formatRelativeDate("09.12.2026", today))
        assertEquals("5 дней назад", com.servicebook.util.ValidationUtils.formatRelativeDate("08.12.2026", today))
        assertEquals("06.12.2026", com.servicebook.util.ValidationUtils.formatRelativeDate("06.12.2026", today))

        // Legacy "Сегодня" document recovers real calendar date from doc-<timestamp>
        val dec09Millis = java.time.LocalDate.of(2026, 12, 9)
            .atStartOfDay(java.time.ZoneId.systemDefault())
            .toInstant().toEpochMilli() + 3600_000L
        val migrated = ServiceBookRepository.resolveLegacyDocumentDate("doc-$dec09Millis", "Сегодня", null)
        assertEquals("09.12.2026", migrated)
        assertEquals("4 дня назад", com.servicebook.util.ValidationUtils.formatRelativeDate(migrated, today))
    }

    @Test
    fun seasonalMappingAndChecklistsCoverAllFourSeasons() {
        assertEquals(AppSeason.WINTER, currentSeasonForMonth(12))
        assertEquals(AppSeason.WINTER, currentSeasonForMonth(1))
        assertEquals(AppSeason.SPRING, currentSeasonForMonth(4))
        assertEquals(AppSeason.SUMMER, currentSeasonForMonth(7))
        assertEquals(AppSeason.AUTUMN, currentSeasonForMonth(10))

        for (s in AppSeason.values()) {
            assertTrue("Checklist for $s should have at least 4 items", seasonalChecklistFor(s).size >= 4)
        }
    }

    @Test
    fun seasonalChecklistPersistsAcrossReloadAndDocumentLinksToHistoryRecord() {
        ServiceBookRepository.toggleChecklistItem("winter_battery")
        ServiceBookRepository.toggleChecklistItem("winter_washer")
        assertTrue("winter_battery" in ServiceBookRepository.checkedChecklistIds.value)
        assertTrue("winter_washer" in ServiceBookRepository.checkedChecklistIds.value)

        // Add record with receipt -> document should resolve back to that record
        ServiceBookRepository.addRecord(
            com.servicebook.model.ServiceRecord(
                id = "rec-link-1",
                title = "Замена масла",
                category = "Масло",
                date = "13.12.2026",
                mileage = 15200,
                price = 5200,
                note = "5W-40",
                receiptFileName = "receipt.jpg",
                receiptFilePath = "/tmp/receipt.jpg"
            )
        )
        val doc = ServiceBookRepository.documents.value.first()
        val linked = ServiceBookRepository.findRecordForDocument(doc.id)
        assertEquals("rec-link-1", linked?.id)

        // Simulate app restart
        ServiceBookRepository.initForTesting(fakePrefs)
        ServiceBookRepository.completeLogin("+7 (999) 333-44-55")
        assertTrue("winter_battery" in ServiceBookRepository.checkedChecklistIds.value)
        assertTrue("winter_washer" in ServiceBookRepository.checkedChecklistIds.value)
        ServiceBookRepository.toggleChecklistItem("winter_battery")
        assertFalse("winter_battery" in ServiceBookRepository.checkedChecklistIds.value)
    }

    @Test
    fun domainValidationRulesRejectUnrealisticInputs() {
        val today = java.time.LocalDate.of(2026, 12, 14)

        // Mileage bounds (1..2_000_000)
        assertFalse(com.servicebook.util.ValidationUtils.isValidMileage(0))
        assertTrue(com.servicebook.util.ValidationUtils.isValidMileage(68400))
        assertFalse(com.servicebook.util.ValidationUtils.isValidMileage(2_500_000))

        // Price bounds (0..10_000_000)
        assertTrue(com.servicebook.util.ValidationUtils.isValidPrice(0))
        assertTrue(com.servicebook.util.ValidationUtils.isValidPrice(6850))
        assertFalse(com.servicebook.util.ValidationUtils.isValidPrice(15_000_000))

        // Intervals (500..250_000 km, 1..120 months)
        assertFalse(com.servicebook.util.ValidationUtils.isValidIntervalKm(100))
        assertTrue(com.servicebook.util.ValidationUtils.isValidIntervalKm(10000))
        assertFalse(com.servicebook.util.ValidationUtils.isValidIntervalKm(500000))
        assertFalse(com.servicebook.util.ValidationUtils.isValidIntervalMonths(0))
        assertTrue(com.servicebook.util.ValidationUtils.isValidIntervalMonths(12))
        assertFalse(com.servicebook.util.ValidationUtils.isValidIntervalMonths(200))

        // Past or today service dates (reject future & before car year)
        assertTrue(com.servicebook.util.ValidationUtils.isValidPastOrTodayDate("14.12.2026", today, minYear = 2019))
        assertFalse(com.servicebook.util.ValidationUtils.isValidPastOrTodayDate("15.12.2026", today, minYear = 2019))
        assertFalse(com.servicebook.util.ValidationUtils.isValidPastOrTodayDate("10.05.2015", today, minYear = 2019))

        // Birth date (age 14..105)
        assertTrue(com.servicebook.util.ValidationUtils.isValidBirthDateDigits("15052000", today))
        assertFalse(com.servicebook.util.ValidationUtils.isValidBirthDateDigits("01012025", today))
        assertFalse(com.servicebook.util.ValidationUtils.isValidBirthDateDigits("01011900", today))

        // Meaningful text (reject punctuation-only / blank)
        assertTrue(com.servicebook.util.ValidationUtils.isMeaningfulText("Замена масла"))
        assertFalse(com.servicebook.util.ValidationUtils.isMeaningfulText("..."))
        assertFalse(com.servicebook.util.ValidationUtils.isMeaningfulText("   "))
    }

    @Test
    fun logoutClearsChecklistAndProvidersAndDeleteDocumentUnlinksRecordAndDeleteCarWorks() {
        ServiceBookRepository.saveAuthProvider("telegram")
        ServiceBookRepository.toggleChecklistItem("winter_battery")
        assertTrue("winter_battery" in ServiceBookRepository.checkedChecklistIds.value)
        assertTrue("telegram" in ServiceBookRepository.linkedAuthProviders.value)

        // Add record with receipt, then delete document -> record receipt link must be cleared
        ServiceBookRepository.addRecord(
            com.servicebook.model.ServiceRecord(
                id = "rec-del-doc",
                title = "Замена масла",
                category = "Масло",
                date = "14.12.2026",
                mileage = 16000,
                price = 5000,
                note = "",
                receiptFileName = "check.jpg",
                receiptFilePath = "/tmp/check.jpg"
            )
        )
        val doc = ServiceBookRepository.documents.value.first()
        ServiceBookRepository.deleteDocument(doc.id)
        val recAfter = ServiceBookRepository.records.value.first { it.id == "rec-del-doc" }
        assertEquals(null, recAfter.receiptDocId)
        assertEquals("", recAfter.receiptFileName)
        assertEquals(null, recAfter.receiptFilePath)

        // Add second car and delete it -> switches back cleanly to first car
        val car2 = ServiceBookRepository.addNewCar("Kia", "Rio", 2020, "1.6", 42000)
        assertEquals(2, ServiceBookRepository.cars.value.size)
        ServiceBookRepository.deleteCar(car2.id)
        assertEquals(1, ServiceBookRepository.cars.value.size)
        assertEquals("Lada", ServiceBookRepository.car.value.brand)

        // Logout clears checklist & linked providers in memory
        ServiceBookRepository.logout()
        assertTrue(ServiceBookRepository.checkedChecklistIds.value.isEmpty())
        assertTrue(ServiceBookRepository.linkedAuthProviders.value.isEmpty())
    }
}

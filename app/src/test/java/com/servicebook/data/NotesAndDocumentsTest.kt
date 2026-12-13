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
}

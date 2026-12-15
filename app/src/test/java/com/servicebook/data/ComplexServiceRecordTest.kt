package com.servicebook.data

import com.servicebook.ui.screens.composeRecordSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ComplexServiceRecordTest {

    private lateinit var fakePrefs: FakeSharedPreferences

    @Before
    fun setUp() {
        fakePrefs = FakeSharedPreferences()
        ServiceBookRepository.initForTesting(fakePrefs)
        ServiceBookRepository.completeRegistrationAndLogin("Гагик", "Тест", "01.01.2000", "+7 (999) 555-66-77")
        ServiceBookRepository.saveCar("Lada", "Vesta", 2020, "1.6", 90000)
    }

    @Test
    fun singleSelectionKeepsOriginalCategoryAndTitle() {
        val (cat, title) = composeRecordSelection(setOf(0), "")
        assertEquals("Масло", cat)
        assertEquals("Замена масла", title)
    }

    @Test
    fun multiSelectionBuildsComplexToTitleAndShiftsAllMatchingReminders() {
        ServiceBookRepository.addReminder("Замена масла", intervalKm = 10000, intervalMonths = 12)
        ServiceBookRepository.addReminder("Фильтры салона и воздуха", intervalKm = 15000, intervalMonths = 12)
        ServiceBookRepository.addReminder("Замена антифриза", intervalKm = 30000, intervalMonths = 24)
        ServiceBookRepository.addReminder("Тормозные колодки", intervalKm = 30000, intervalMonths = 24)

        // Advance mileage past oil & filters
        ServiceBookRepository.updateMileage(102000)
        val (cat, title) = composeRecordSelection(setOf(0, 1, 3), "")
        assertEquals("ТО", cat)
        assertTrue(title.startsWith("Комплексное ТО:"))

        ServiceBookRepository.addRecord(
            title = title,
            category = cat,
            date = "15.12.2026",
            mileage = 102000,
            price = 11500,
            note = "Комплексное обслуживание"
        )

        val reminders = ServiceBookRepository.reminders.value
        val oil = reminders.first { it.title.contains("масл", ignoreCase = true) }
        val filters = reminders.first { it.title.contains("фильтр", ignoreCase = true) }
        val antifreeze = reminders.first { it.title.contains("антифриз", ignoreCase = true) }
        val brakes = reminders.first { it.title.contains("колод", ignoreCase = true) }

        assertEquals(112000, oil.targetMileage)
        assertEquals(117000, filters.targetMileage)
        assertEquals(132000, antifreeze.targetMileage)
        // Brakes was NOT selected -> must stay untouched at 90000 + 30000 = 120000
        assertEquals(120000, brakes.targetMileage)
        assertFalse(oil.isOverdue)
    }

    @Test
    fun extraReminderIdsShiftCustomUnmatchedReminders() {
        ServiceBookRepository.addReminder("Замена масла", intervalKm = 10000, intervalMonths = 12)
        ServiceBookRepository.addReminder("Проверка развала-схождения", intervalKm = 15000, intervalMonths = 12)
        ServiceBookRepository.updateMileage(106000)

        val customRem = ServiceBookRepository.reminders.value.first { it.title.contains("развал", ignoreCase = true) }
        ServiceBookRepository.addRecord(
            record = com.servicebook.model.ServiceRecord(
                title = "Комплексное ТО: Замена масла, Проверка развала-схождения",
                category = "ТО",
                date = "15.12.2026",
                mileage = 106000,
                price = 7500,
                note = ""
            ),
            extraReminderIds = setOf(customRem.id)
        )

        val updatedCustom = ServiceBookRepository.reminders.value.first { it.id == customRem.id }
        assertEquals(121000, updatedCustom.targetMileage)
        assertFalse(updatedCustom.isOverdue)
    }

    @Test
    fun updateRecordAttachesNewReceiptDocumentWhenAddedLater() {
        ServiceBookRepository.addRecord(
            title = "Замена масла",
            category = "Масло",
            date = "15.12.2026",
            mileage = 91000,
            price = 4500,
            note = "Без чека изначально"
        )
        val initialRecord = ServiceBookRepository.records.value.first()
        assertEquals(0, ServiceBookRepository.documents.value.size)

        ServiceBookRepository.updateRecord(
            initialRecord.copy(
                receiptFileName = "Чек_1234.jpg",
                receiptFileSize = "840 КБ",
                receiptFilePath = "/tmp/receipt_1234.jpg"
            )
        )

        val updatedRecord = ServiceBookRepository.records.value.first()
        assertEquals(1, ServiceBookRepository.documents.value.size)
        assertEquals(ServiceBookRepository.documents.value.first().id, updatedRecord.receiptDocId)
    }

    @Test
    fun multipleCustomWorksCombineIntoComplexTo() {
        val (cat, title) = composeRecordSelection(
            selectedIndices = setOf(5),
            customTitle = "Лампа фары",
            customWorks = listOf("Свечи зажигания", "Диагностика")
        )
        assertEquals("ТО", cat)
        assertEquals("Комплексное ТО: Свечи зажигания, Диагностика, Лампа фары", title)
    }

    @Test
    fun recordSupportsMultipleAttachmentsWithPdfAndShortDocumentTitle() {
        val record = com.servicebook.model.ServiceRecord(
            title = "Комплексное ТО: Замена масла, Фильтры, Тормозные колодки",
            category = "ТО",
            date = "15.12.2026",
            mileage = 92000,
            price = 14000
        )
        val drafts = listOf(
            com.servicebook.model.AttachmentDraft(
                filePath = "/tmp/c1.jpg",
                fileName = "c1.jpg",
                fileFormat = "JPG",
                fileSize = "900 КБ",
                isReceipt = true
            ),
            com.servicebook.model.AttachmentDraft(
                filePath = "/tmp/order.pdf",
                fileName = "order.pdf",
                fileFormat = "PDF",
                fileSize = "420 КБ",
                isReceipt = false
            )
        )
        ServiceBookRepository.addRecordWithAttachments(record, drafts)

        val saved = ServiceBookRepository.records.value.first()
        val docs = ServiceBookRepository.getDocumentsForRecord(saved)
        assertEquals(2, docs.size)
        assertEquals("Чек · Комплексное ТО (3 работы)", docs[0].title)
        assertEquals("Заказ-наряд · Комплексное ТО (3 работы)", docs[1].title)
        assertEquals("PDF", docs[1].fileFormat)
    }
}

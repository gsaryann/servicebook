package com.servicebook.data

import com.servicebook.ui.screens.seasonCycleId
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ChecklistCycleTest {

    private lateinit var fakePrefs: FakeSharedPreferences
    private var currentDate: LocalDate = LocalDate.of(2026, 12, 10)

    @Before
    fun setUp() {
        fakePrefs = FakeSharedPreferences()
        currentDate = LocalDate.of(2026, 12, 10)
        ServiceBookRepository.clock = { currentDate }
        ServiceBookRepository.initForTesting(fakePrefs)
        ServiceBookRepository.completeRegistrationAndLogin("Гагик", "Тест", "01.01.2000", "+7 (999) 444-55-66")
        ServiceBookRepository.saveCar("Lada", "Vesta", 2019, "1.6", 68400)
    }

    @After
    fun tearDown() {
        ServiceBookRepository.clock = { LocalDate.now() }
    }

    @Test
    fun cycleIdDecemberAndJanuaryShareWinter() {
        assertEquals("winter-2026", seasonCycleId(LocalDate.of(2026, 12, 15)))
        assertEquals("winter-2026", seasonCycleId(LocalDate.of(2027, 1, 15)))
        assertEquals("winter-2026", seasonCycleId(LocalDate.of(2027, 2, 28)))
    }

    @Test
    fun cycleIdBoundaries() {
        assertEquals("autumn-2026", seasonCycleId(LocalDate.of(2026, 11, 30)))
        assertEquals("winter-2026", seasonCycleId(LocalDate.of(2026, 12, 1)))
        assertEquals("winter-2026", seasonCycleId(LocalDate.of(2027, 2, 28)))
        assertEquals("spring-2027", seasonCycleId(LocalDate.of(2027, 3, 1)))
        assertEquals("summer-2027", seasonCycleId(LocalDate.of(2027, 6, 1)))
        assertEquals("autumn-2027", seasonCycleId(LocalDate.of(2027, 9, 1)))
    }

    @Test
    fun marksDoNotCarryToNextCycle() {
        ServiceBookRepository.toggleChecklistItem("w1")
        assertTrue("w1" in ServiceBookRepository.checkedChecklistIds.value)

        // Move clock to March 1 (spring-2027) and reload / re-sync
        currentDate = LocalDate.of(2027, 3, 1)
        ServiceBookRepository.initForTesting(fakePrefs)
        ServiceBookRepository.clock = { currentDate }
        ServiceBookRepository.completeLogin("+7 (999) 444-55-66")
        assertTrue(ServiceBookRepository.checkedChecklistIds.value.isEmpty())
    }

    @Test
    fun marksSurviveWithinCycleAndReload() {
        ServiceBookRepository.toggleChecklistItem("w1")
        ServiceBookRepository.toggleChecklistItem("w4")

        // January 2027 is still winter-2026
        currentDate = LocalDate.of(2027, 1, 15)
        ServiceBookRepository.initForTesting(fakePrefs)
        ServiceBookRepository.clock = { currentDate }
        ServiceBookRepository.completeLogin("+7 (999) 444-55-66")
        assertTrue("w1" in ServiceBookRepository.checkedChecklistIds.value)
        assertTrue("w4" in ServiceBookRepository.checkedChecklistIds.value)
    }

    @Test
    fun otherCarMarksStayIsolated() {
        val car1Id = ServiceBookRepository.car.value.id
        ServiceBookRepository.toggleChecklistItem("w1")
        val car2 = ServiceBookRepository.addNewCar("Kia", "Rio", 2020, "1.6", 35000)
        assertTrue(ServiceBookRepository.checkedChecklistIds.value.isEmpty())
        ServiceBookRepository.toggleChecklistItem("w2")
        assertTrue("w2" in ServiceBookRepository.checkedChecklistIds.value)
        assertFalse("w1" in ServiceBookRepository.checkedChecklistIds.value)

        ServiceBookRepository.switchCar(car1Id)
        assertTrue("w1" in ServiceBookRepository.checkedChecklistIds.value)
        assertFalse("w2" in ServiceBookRepository.checkedChecklistIds.value)
        ServiceBookRepository.switchCar(car2.id)
        assertTrue("w2" in ServiceBookRepository.checkedChecklistIds.value)
    }

    @Test
    fun legacyMarkInCurrentSeasonListMigratesToCurrentCycle() {
        val carId = ServiceBookRepository.car.value.id
        // Inject legacy JSON key without cycle ("car-1:w1" for winter and "car-1:su1" for summer)
        val key = ServiceBookRepository.getPhoneKey("+7 (999) 444-55-66")
        val json = org.json.JSONObject(fakePrefs.getString("account_$key", "{}")!!)
        json.put("checkedChecklistIds", org.json.JSONArray(listOf("$carId:w1", "$carId:su1")))
        fakePrefs.edit().putString("account_$key", json.toString()).apply()

        currentDate = LocalDate.of(2026, 12, 15)
        ServiceBookRepository.initForTesting(fakePrefs)
        ServiceBookRepository.clock = { currentDate }
        ServiceBookRepository.completeLogin("+7 (999) 444-55-66")

        assertTrue("w1" in ServiceBookRepository.checkedChecklistIds.value)
        assertFalse("su1" in ServiceBookRepository.checkedChecklistIds.value)
    }

    @Test
    fun legacyMarkOfOtherSeasonDropped() {
        val carId = ServiceBookRepository.car.value.id
        val key = ServiceBookRepository.getPhoneKey("+7 (999) 444-55-66")
        val json = org.json.JSONObject(fakePrefs.getString("account_$key", "{}")!!)
        json.put("checkedChecklistIds", org.json.JSONArray(listOf("$carId:sp1")))
        fakePrefs.edit().putString("account_$key", json.toString()).apply()

        currentDate = LocalDate.of(2026, 12, 15) // winter
        ServiceBookRepository.initForTesting(fakePrefs)
        ServiceBookRepository.clock = { currentDate }
        ServiceBookRepository.completeLogin("+7 (999) 444-55-66")

        assertTrue(ServiceBookRepository.checkedChecklistIds.value.isEmpty())
    }

    @Test
    fun toggleDoesNotValidateIds() {
        ServiceBookRepository.toggleChecklistItem("winter_battery")
        assertTrue("winter_battery" in ServiceBookRepository.checkedChecklistIds.value)
        ServiceBookRepository.toggleChecklistItem("winter_battery")
        assertFalse("winter_battery" in ServiceBookRepository.checkedChecklistIds.value)
    }
}

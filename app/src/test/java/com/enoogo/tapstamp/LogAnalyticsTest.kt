package com.enoogo.tapstamp

import com.enoogo.tapstamp.data.ActiveCategoryStore
import com.enoogo.tapstamp.data.CategoryEntity
import com.enoogo.tapstamp.data.DisplayOptions
import com.enoogo.tapstamp.data.EntryLocation
import com.enoogo.tapstamp.data.LogEntryEntity
import com.enoogo.tapstamp.data.LogEntryRepository
import com.enoogo.tapstamp.data.Option
import com.enoogo.tapstamp.domain.BucketAggregation
import com.enoogo.tapstamp.domain.ExportSerializer
import com.enoogo.tapstamp.domain.ImportRow
import com.enoogo.tapstamp.domain.LogAnalyticsEngine
import com.enoogo.tapstamp.domain.NumberInputParser
import com.enoogo.tapstamp.domain.RateStatus
import com.enoogo.tapstamp.domain.Timeframe
import com.enoogo.tapstamp.ui.TapstampViewModel
import com.enoogo.tapstamp.ui.components.contiguousRuns
import com.enoogo.tapstamp.ui.components.noteBounds
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeLogEntryRepository : LogEntryRepository {
    private val items = MutableStateFlow<List<LogEntryEntity>>(emptyList())
    private val cats = MutableStateFlow(listOf(CategoryEntity(id = 1L, name = "General")))
    private var nextEntryId = 1L
    private var nextCategoryId = 2L

    override val entries: Flow<List<LogEntryEntity>> = items
    override val categories: Flow<List<CategoryEntity>> = cats

    override suspend fun insert(entry: LogEntryEntity): Long {
        val saved = if (entry.id == 0L) entry.copy(id = nextEntryId++) else entry
        items.value = (items.value + saved).sortedWith(compareBy({ it.startTimestampMillis }, { it.id }))
        return saved.id
    }

    override suspend fun edit(id: Long, value: Double?, text: String?, timestamp: Long, editedAt: Long) =
        error("Test against Room")
    override suspend fun attachLocation(id: Long, created: Long, point: EntryLocation) =
        error("Test against Room")
    override suspend fun merge(rows: List<ImportRow>): Int = error("Test against Room")

    override suspend fun deleteById(id: Long) {
        items.value = items.value.filterNot { it.id == id }
    }

    override suspend fun deleteByCategoryId(categoryId: Long) {
        items.value = items.value.filterNot { it.categoryId == categoryId }
    }

    override suspend fun deleteAll() {
        items.value = emptyList()
    }

    override suspend fun createCategory(name: String): Long {
        val id = nextCategoryId++
        cats.value = cats.value + CategoryEntity(id = id, name = name.trim())
        return id
    }

    override suspend fun renameCategory(id: Long, name: String) {
        cats.value = cats.value.map { if (it.id == id) it.copy(name = name) else it }
    }
    override suspend fun reorderCategories(ids: List<Long>) {
        cats.value = cats.value.sortedBy { ids.indexOf(it.id) }
    }

    override suspend fun deleteCategory(id: Long) {
        cats.value = cats.value.filterNot { it.id == id }
        items.value = items.value.filterNot { it.categoryId == id }
    }

    override suspend fun ensureDefaultCategory(): Long {
        if (cats.value.isEmpty()) {
            cats.value = listOf(CategoryEntity(id = 1L, name = "General"))
        }
        return cats.value.first().id
    }
}

private class FakeActiveCategoryStore(initialId: Long? = null) : ActiveCategoryStore {
    override val options = MutableStateFlow(DisplayOptions())
    override suspend fun setOption(option: Option, value: Boolean) = error("Unused")
    override val showKeyboard = MutableStateFlow(true)
    override val recordLocation = MutableStateFlow(false)
    override suspend fun setShowKeyboard(enabled: Boolean) { showKeyboard.value = enabled }
    override suspend fun setRecordLocation(enabled: Boolean) { recordLocation.value = enabled }

    override val allowText = MutableStateFlow(false)
    override suspend fun setAllowText(enabled: Boolean) {
        allowText.value = enabled
    }

    override val selectedIds = MutableStateFlow(listOfNotNull(initialId))
    override suspend fun updateSelection(transform: (List<Long>) -> List<Long>) {
        selectedIds.value = transform(selectedIds.value)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class LogAnalyticsTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `first digit locks start timestamp rather than submission time`() = runTest(testDispatcher) {
        var now = 1_700_000_000_000L
        val repo = FakeLogEntryRepository()
        val store = FakeActiveCategoryStore()
        val vm = TapstampViewModel(
            repository = repo,
            activeCategoryStore = store,
            clockMillis = { now },
            timeZone = TimeZone.getTimeZone("UTC"),
        )
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onInputChanged("-")
        advanceUntilIdle()
        assertNull(vm.uiState.value.pendingStartTimestampMillis)

        vm.onInputChanged("-4")
        advanceUntilIdle()
        assertEquals(1_700_000_000_000L, vm.uiState.value.pendingStartTimestampMillis)

        now += 25_000L
        vm.onInputChanged("-42.5")
        advanceUntilIdle()
        assertEquals(1_700_000_000_000L, vm.uiState.value.pendingStartTimestampMillis)

        now += 10_000L
        val submitted = vm.submitEntry()
        advanceUntilIdle()
        assertTrue(submitted)
        assertEquals("", vm.uiState.value.inputText)
        assertNull(vm.uiState.value.pendingStartTimestampMillis)

        val saved = repo.entries.first()
        assertEquals(1, saved.size)
        assertEquals(-42.5, saved.first().value!!, 0.0001)
        assertEquals(1_700_000_000_000L, saved.first().startTimestampMillis)
        assertEquals(1L, saved.first().categoryId)
        collectJob.cancel()
    }

    @Test
    fun `submitting empty input repeats previous value in active category using current time`() = runTest(testDispatcher) {
        var now = 1_700_000_000_000L
        val repo = FakeLogEntryRepository()
        val store = FakeActiveCategoryStore()
        val vm = TapstampViewModel(
            repository = repo,
            activeCategoryStore = store,
            clockMillis = { now },
            timeZone = TimeZone.getTimeZone("UTC"),
        )
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        // Empty submit with no previous entry fails cleanly
        assertFalse(vm.submitEntry())
        advanceUntilIdle()
        assertTrue(vm.uiState.value.inputError)

        // Log first entry 99.5 at t0
        vm.onInputChanged("99.5")
        advanceUntilIdle()
        assertTrue(vm.submitEntry())
        advanceUntilIdle()

        // Advance clock by 60 seconds and submit empty input
        now += 60_000L
        assertTrue(vm.submitEntry())
        advanceUntilIdle()

        val saved = repo.entries.first()
        assertEquals(2, saved.size)
        assertEquals(99.5, saved[1].value!!, 0.0001)
        assertEquals(1_700_000_060_000L, saved[1].startTimestampMillis)
        collectJob.cancel()
    }

    @Test
    fun `categories filter analytics, persist active category, and clear category data isolates entries`() = runTest(testDispatcher) {
        var now = 1_700_000_000_000L
        val repo = FakeLogEntryRepository()
        val store = FakeActiveCategoryStore()
        val vm1 = TapstampViewModel(
            repository = repo,
            activeCategoryStore = store,
            clockMillis = { now },
            timeZone = TimeZone.getTimeZone("UTC"),
        )
        val job1 = launch { vm1.uiState.collect {} }
        advanceUntilIdle()

        // Log in General
        vm1.onInputChanged("10")
        advanceUntilIdle()
        vm1.submitEntry()
        advanceUntilIdle()

        // Create "Heart Rate" category (auto-selects and persists)
        assertTrue(vm1.createCategory("Heart Rate"))
        advanceUntilIdle()
        assertEquals("Heart Rate", vm1.uiState.value.activeCategory?.name)
        assertEquals(0, vm1.uiState.value.analytics.enrichedEntries.size)

        now += 60_000L
        vm1.onInputChanged("72")
        advanceUntilIdle()
        vm1.submitEntry()
        advanceUntilIdle()
        assertEquals(1, vm1.uiState.value.analytics.enrichedEntries.size)
        job1.cancel()

        // Simulate relaunch with new ViewModel reading persisted ActiveCategoryStore
        val vm2 = TapstampViewModel(
            repository = repo,
            activeCategoryStore = store,
            clockMillis = { now },
            timeZone = TimeZone.getTimeZone("UTC"),
        )
        val job2 = launch { vm2.uiState.collect {} }
        advanceUntilIdle()
        assertEquals("Heart Rate", vm2.uiState.value.activeCategory?.name)
        assertEquals(1, vm2.uiState.value.analytics.enrichedEntries.size)
        assertEquals(2, vm2.uiState.value.allEntries.size)

        // Clear Category Data for Heart Rate keeps the category but wipes only its entries
        val hrId = vm2.uiState.value.activeCategory!!.id
        vm2.clearCategoryData(hrId)
        advanceUntilIdle()
        assertEquals(0, vm2.uiState.value.analytics.enrichedEntries.size)
        assertEquals(1, vm2.uiState.value.allEntries.size)
        assertTrue(vm2.uiState.value.categories.any { it.id == hrId })

        // Deleting Heart Rate switches back to General
        assertTrue(vm2.deleteCategory(hrId))
        advanceUntilIdle()
        assertEquals("General", vm2.uiState.value.activeCategory?.name)
        assertEquals(1, vm2.uiState.value.analytics.enrichedEntries.size)
        job2.cancel()
    }

    @Test
    fun `rate of change handles baseline, valid intervals, and zero or negative intervals`() {
        val t0 = 1_700_000_000_000L
        val entries = listOf(
            LogEntryEntity(id = 1, value = 10.0, startTimestampMillis = t0),
            LogEntryEntity(id = 2, value = 25.0, startTimestampMillis = t0 + 120_000L),
            LogEntryEntity(id = 3, value = 30.0, startTimestampMillis = t0 + 120_000L),
            LogEntryEntity(id = 4, value = 18.0, startTimestampMillis = t0 + 180_000L),
        )

        val enriched = LogAnalyticsEngine.enrichEntries(entries)
        assertTrue(enriched[0].rateStatus is RateStatus.Baseline)

        val valid1 = enriched[1].rateStatus as RateStatus.Valid
        assertEquals(7.5, valid1.ratePerMinute, 0.0001)

        val invalid = enriched[2].rateStatus as RateStatus.InvalidInterval
        assertEquals(0L, invalid.elapsedMillis)

        val valid2 = enriched[3].rateStatus as RateStatus.Valid
        assertEquals(-12.0, valid2.ratePerMinute, 0.0001)
    }

    @Test
    fun `timeframe aggregation groups week and year buckets accurately`() {
        val utc = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 14, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val mon = cal.timeInMillis
        val tue = mon + 86_400_000L
        val entries = listOf(
            LogEntryEntity(id = 1, value = 10.0, startTimestampMillis = mon),
            LogEntryEntity(id = 2, value = 20.0, startTimestampMillis = mon + 3_600_000L),
            LogEntryEntity(id = 3, value = 30.0, startTimestampMillis = tue),
        )

        val weekAvg = LogAnalyticsEngine.compute(
            allEntries = entries,
            timeframe = Timeframe.WEEK,
            anchorMillis = mon,
            aggregation = BucketAggregation.AVG,
            timeZone = utc,
        )
        assertEquals(2, weekAvg.valueSeries.size)
        assertEquals(15.0, weekAvg.valueSeries[0].value!!, 0.0001)
        assertEquals(30.0, weekAvg.valueSeries[1].value!!, 0.0001)

        val yearSum = LogAnalyticsEngine.compute(
            allEntries = entries,
            timeframe = Timeframe.YEAR,
            anchorMillis = mon,
            aggregation = BucketAggregation.SUM,
            timeZone = utc,
        )
        assertEquals(1, yearSum.valueSeries.size)
        assertEquals(60.0, yearSum.valueSeries[0].value!!, 0.0001)
    }

    @Test
    fun `csv and json export serialize entries, categories, and rate statuses`() {
        val utc = TimeZone.getTimeZone("UTC")
        val t0 = 1_700_000_000_000L
        val entries = listOf(
            LogEntryEntity(id = 1, value = 100.0, startTimestampMillis = t0, categoryId = 2L),
            LogEntryEntity(id = 2, value = 130.0, startTimestampMillis = t0 + 60_000L, categoryId = 2L),
        )
        val cats = mapOf(2L to "Steps")
        val csv = ExportSerializer.toCsv(entries, cats, utc)
        assertTrue(csv.contains("id,category_id,category_name,value,start_timestamp_iso"))
        assertTrue(csv.contains("2,Steps,100.0"))
        assertTrue(csv.contains("baseline"))
        assertTrue(csv.contains("30.0,valid"))

        val json = ExportSerializer.toJson(entries, scopeLabel = "all", categoryNamesById = cats, timeZone = utc)
        assertTrue(json.contains("\"app\": \"Tapstamp\""))
        assertTrue(json.contains("\"categoryName\": \"Steps\""))
        assertTrue(json.contains("\"ratePerMinute\": 30"))
        assertTrue(json.contains("\"rateStatus\": \"baseline\""))
    }

    @Test
    fun `numeric input parser sanitizes characters safely`() {
        assertEquals("-12.34", NumberInputParser.sanitizeNumericInput("-1a2.3.4-"))
        assertEquals(-12.34, NumberInputParser.parseOrNull("-12.34")!!, 0.0001)
        assertNull(NumberInputParser.parseOrNull("-."))
    }

    @Test
    fun textModeKeepsMixedInputAndPersistsAcrossLaunches() = runTest(testDispatcher) {
        val repo = FakeLogEntryRepository()
        val store = FakeActiveCategoryStore()
        var now = 1_700_000_000_000L
        fun launchVm() = TapstampViewModel(repo, store, clockMillis = { now })
        val vm = launchVm()
        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()
        assertFalse(vm.uiState.value.allowText)
        vm.onInputChanged("abc12")
        advanceUntilIdle()
        assertEquals("12", vm.uiState.value.inputText)
        assertTrue(vm.submitEntry())
        vm.setAllowText(true)
        advanceUntilIdle()
        now += 60_000
        val start = now
        vm.onInputChanged("休")
        now += 10_000
        vm.onInputChanged("休息 5 分钟")
        assertTrue(vm.submitEntry())
        advanceUntilIdle()
        val note = repo.entries.first().last()
        assertEquals("休息 5 分钟", note.text)
        assertEquals(start, note.startTimestampMillis)
        assertNull(note.value)
        vm.deleteEntry(note)
        advanceUntilIdle()
        vm.undoLastDelete()
        advanceUntilIdle()
        assertEquals(note, repo.entries.first().last())
        job.cancel()

        val second = launchVm()
        val secondJob = launch { second.uiState.collect {} }
        advanceUntilIdle()
        assertTrue(second.uiState.value.allowText)
        second.onInputChanged("  ")
        assertFalse(second.submitEntry())
        second.clearInput()
        assertTrue(second.submitEntry())
        advanceUntilIdle()
        assertEquals(12.0, repo.entries.first().last().value!!, 0.0)
        second.onInputChanged("-2.75")
        assertTrue(second.submitEntry())
        second.setAllowText(false)
        advanceUntilIdle()
        assertEquals(-2.75, repo.entries.first().last().value!!, 0.0)
        assertEquals(note, repo.entries.first()[1])
        secondJob.cancel()
    }

    private val start = 1_700_000_000_000L
    private fun entry(minute: Int, value: Double? = null, text: String? = null) =
        LogEntryEntity(value = value, startTimestampMillis = start + minute * 60_000L, text = text)

    private fun period(
        entries: List<LogEntryEntity>,
        timeframe: Timeframe = Timeframe.DAY,
        aggregation: BucketAggregation = BucketAggregation.RAW,
    ) = LogAnalyticsEngine.compute(entries, timeframe, start, aggregation, timeZone = TimeZone.getTimeZone("UTC"))

    @Test
    fun textSplitsValuesAndRatesWithoutChangingTheTimeScaleOrMean() {
        val entries = listOf(
            entry(0, 10.0), entry(1, 20.0), entry(2, text = "休息"), entry(3, text = "继续"),
            entry(4, 40.0), entry(5, 60.0),
        )
        val data = period(entries)
        assertEquals(listOf(listOf(10.0, 20.0), listOf(40.0, 60.0)),
            contiguousRuns(data.valueSeries.map { it.value }))
        assertEquals(0.4f, data.valueSeries[2].xFraction, 0.00001f)
        assertEquals("休息", data.valueSeries[2].detailTitle)
        assertNull(data.rateSeries[2].value)
        assertEquals(RateStatus.Text, data.rateSeries[3].rateStatus)
        assertEquals(RateStatus.Baseline, data.rateSeries[4].rateStatus)
        assertEquals(listOf(listOf(10.0), listOf(20.0)),
            contiguousRuns(data.rateSeries.map { (it.rateStatus as? RateStatus.Valid)?.ratePerMinute }))
        assertEquals(6, data.summary.count)
        assertEquals(32.5, data.summary.meanValue!!, 0.0)
        assertEquals(10.0, data.summary.minValue!!, 0.0)
        assertNull(data.summary.netRatePerMinute)
    }

    @Test
    fun textPreservesGapsInsideAnAggregateBucket() {
        val entries = listOf(entry(0, 4.0), entry(1, 6.0), entry(2, text = "开始"), entry(3, 20.0))
        for (timeframe in listOf(Timeframe.WEEK, Timeframe.MONTH, Timeframe.YEAR)) {
            for ((mode, expected) in listOf(BucketAggregation.AVG to 5.0,
                BucketAggregation.SUM to 10.0, BucketAggregation.LAST to 6.0)) {
                val series = period(entries, timeframe, mode).valueSeries
                assertEquals(listOf(expected, null, 20.0), series.map { it.value })
                assertEquals("开始", series[1].detailTitle)
                assertTrue(series.zipWithNext().all { (a, b) -> a.xFraction < b.xFraction })
            }
        }
    }

    @Test
    fun noteLabelsNeverExceedTheMidpointsEvenForTies() {
        val xs = listOf(4f, 24f, 24f, 24f, 100f, 160f)
        val slots = xs.indices.map { noteBounds(xs, it, 180f) }
        assertEquals(0f to 14f, slots.first())
        assertEquals(24f to 24f, slots[2])
        assertEquals(130f to 180f, slots.last())
        assertTrue(slots.zipWithNext().all { (a, b) -> a.second <= b.first })
    }

    @Test
    fun textOnlyPeriodAndExportsPreserveContentWithoutZeroes() {
        val note = "停, \"休息\" 5分钟"
        val entries = listOf(entry(0, text = note))
        val data = period(entries)
        assertNull(data.summary.latestValue)
        assertNull(data.summary.meanValue)
        assertNull(data.valueSeries.single().value)
        assertTrue(contiguousRuns(data.valueSeries.map { it.value }).isEmpty())
        val csv = ExportSerializer.toCsv(entries)
        assertTrue(csv.contains(",General,,"))
        assertTrue(csv.contains(",text,\"停, \"\"休息\"\" 5分钟\""))
        val json = ExportSerializer.toJson(entries, "all")
        assertTrue(json.contains("\"value\": null"))
        assertTrue(json.contains("\"text\": \"停, \\\"休息\\\" 5分钟\""))
        assertTrue(json.contains("\"ratePerMinute\": null"))
    }

    @Test
    fun multiSelectPreservesWriteTargetAndFiltersOnDelete() = runTest(testDispatcher) {
        val repo = FakeLogEntryRepository()
        val store = FakeActiveCategoryStore()
        val vm = TapstampViewModel(repo, store)
        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()
        val a = repo.createCategory("A")
        val b = repo.createCategory("B")
        advanceUntilIdle()
        vm.toggleCategory(a)
        vm.toggleCategory(b)
        advanceUntilIdle()
        assertEquals(listOf(1L, a, b), store.selectedIds.value)
        vm.onInputChanged("124")
        assertTrue(vm.submitEntry())
        advanceUntilIdle()
        assertEquals(b, repo.entries.first().single().categoryId)
        vm.toggleCategory(b)
        advanceUntilIdle()
        assertEquals(a, vm.uiState.value.activeCategory?.id)
        assertNull(vm.uiState.value.lastCategoryValue)
        assertEquals(0, vm.uiState.value.analytics.summary.count)
        vm.toggleCategory(b)
        advanceUntilIdle()
        vm.deleteCategory(a)
        advanceUntilIdle()
        assertEquals(listOf(1L, b), store.selectedIds.value)
        assertEquals(124.0, vm.uiState.value.lastCategoryValue!!, 0.0)
        vm.toggleCategory(1)
        vm.toggleCategory(b)
        advanceUntilIdle()
        assertEquals(listOf(b), store.selectedIds.value)
        job.cancel()
    }
}

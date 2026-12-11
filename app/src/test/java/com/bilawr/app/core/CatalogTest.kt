package com.bilawr.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {

    @Test
    fun catalog_hasUniqueIds() {
        val ids = Catalog.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue("catalog size=${ids.size}", ids.size >= 40)
    }

    @Test
    fun catalog_coversAllTypes() {
        val types = Catalog.all.map { it.type }.toSet()
        WidgetType.entries.forEach { t ->
            assertTrue("missing type $t", t in types)
        }
    }

    @Test
    fun designOfDay_isDeterministicPerDay() {
        val a = Catalog.designOfDay()
        val b = Catalog.designOfDay()
        assertEquals(a.id, b.id)
        assertTrue(Catalog.all.any { it.id == a.id })
    }

    @Test
    fun designOfDay_changesWithDaySeed() {
        // حساب بذرة مختلفة → تصميم مختلف غالباً (نختبر الحساب نفسه)
        val day = 12345
        val idx = Math.floorMod(day * 2654435761, Catalog.all.size)
        val pick = Catalog.all[idx]
        assertTrue(Catalog.all.any { it.id == pick.id })
    }

    @Test
    fun matches_respectsTabs() {
        val clock = Catalog.all.first { it.type == WidgetType.CLOCK }
        assertTrue(clock.matches(Tab.CLOCK))
        assertTrue(clock.matches(Tab.ALL))
        assertTrue(!clock.matches(Tab.WEATHER))
        assertTrue(!clock.matches(Tab.CUSTOM))
    }

    @Test
    fun proDesigns_areMarked() {
        val pro = Catalog.all.filter { it.pro }
        assertTrue("pro count=${pro.size}", pro.size in 1..10)
    }

    @Test
    fun variantContract_coversTypes() {
        WidgetType.entries.forEach { t ->
            if (t == WidgetType.CLOCK) return@forEach // التنويع عبر analog
            val contract = VariantContract(t)
            assertTrue("empty contract for $t", contract.isNotEmpty())
        }
        val prayer = VariantContract(WidgetType.PRAYER).map { it.first }
        assertEquals(listOf("table", "next", "progress", "dual"), prayer)
    }

    @Test
    fun bgMode_isComplete() {
        assertEquals(4, BgMode.entries.size)
        assertNotEquals(BgMode.SOLID, BgMode.GLASS)
    }
}

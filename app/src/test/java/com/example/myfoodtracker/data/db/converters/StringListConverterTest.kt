package com.example.myfoodtracker.data.db.converters

import org.junit.Assert.assertEquals
import org.junit.Test

class StringListConverterTest {

    private val converter = StringListConverter()

    @Test
    fun fromStringList_nullReturnsEmptyJsonArray() {
        assertEquals("[]", converter.fromStringList(null))
    }

    @Test
    fun fromStringList_emptyListReturnsEmptyJsonArray() {
        assertEquals("[]", converter.fromStringList(emptyList()))
    }

    @Test
    fun fromStringList_serializesAsJsonArray() {
        val symptoms = listOf("cramps", "headache", "bloating")
        assertEquals("""["cramps","headache","bloating"]""", converter.fromStringList(symptoms))
    }

    @Test
    fun toStringList_nullOrBlankReturnsEmptyList() {
        assertEquals(emptyList<String>(), converter.toStringList(null))
        assertEquals(emptyList<String>(), converter.toStringList(""))
        assertEquals(emptyList<String>(), converter.toStringList("   "))
    }

    @Test
    fun toStringList_invalidJsonReturnsEmptyList() {
        assertEquals(emptyList<String>(), converter.toStringList("not-json"))
    }

    @Test
    fun toStringList_skipsNullElementsInJsonArray() {
        val jsonWithNull = """["cramps",null,"headache"]"""
        val result = converter.toStringList(jsonWithNull)
        assertEquals(listOf("cramps", "headache"), result)
    }

    @Test
    fun roundTrip_preservesSpecialCharactersAndOrder() {
        val original = listOf("cramps", "back pain", "mood, \"swing\"")
        val json = converter.fromStringList(original)
        val decoded = converter.toStringList(json)
        assertEquals(original, decoded)
    }
}

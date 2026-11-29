package com.example.myfoodtracker.data.db.converters

import androidx.room3.ColumnTypeConverter
import org.json.JSONArray

/**
 * Room [ColumnTypeConverter] serializing `List<String>` (e.g., [DailyEntryEntity.symptoms])
 * as a JSON array string via [org.json.JSONArray].
 */
class StringListConverter {

    @ColumnTypeConverter
    fun fromStringList(list: List<String>?): String {
        if (list == null) return "[]"
        val array = JSONArray()
        list.forEach { array.put(it) }
        return array.toString()
    }

    @ColumnTypeConverter
    fun toStringList(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            val result = ArrayList<String>(array.length())
            for (i in 0 until array.length()) {
                if (!array.isNull(i)) {
                    result.add(array.getString(i))
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}

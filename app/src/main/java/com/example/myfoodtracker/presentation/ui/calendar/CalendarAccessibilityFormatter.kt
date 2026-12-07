package com.example.myfoodtracker.presentation.ui.calendar

import android.content.Context
import com.example.myfoodtracker.R
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.presentation.ui.calendar.model.CalendarDay
import java.util.Locale

/**
 * Builds localized TalkBack content descriptions for calendar day cells using string resources.
 */
object CalendarAccessibilityFormatter {

    internal data class Labels(
        val todayTemplate: (String) -> String,
        val periodActive: String,
        val periodProjected: String,
        val periodActiveFlowTemplate: (String) -> String,
        val notesLoggedTemplate: (String) -> String,
        val categoryWellness: String,
        val categoryMood: String,
        val categorySymptom: String,
        val categoryNotesTemplate: (String) -> String,
        val journalNote: String,
        val listTwoTemplate: (String, String) -> String,
        val listThreeTemplate: (String, String, String) -> String,
        val flowLabels: Map<FlowIntensity, String>
    )

    fun formatDayDescription(context: Context, day: CalendarDay): String {
        val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()
        val labels = Labels(
            todayTemplate = { date -> context.getString(R.string.cd_calendar_today, date) },
            periodActive = context.getString(R.string.cd_period_active),
            periodProjected = context.getString(R.string.cd_period_projected),
            periodActiveFlowTemplate = { flow -> context.getString(R.string.cd_period_active_flow, flow) },
            notesLoggedTemplate = { items -> context.getString(R.string.cd_notes_logged, items) },
            categoryWellness = context.getString(R.string.cd_category_wellness),
            categoryMood = context.getString(R.string.cd_category_mood),
            categorySymptom = context.getString(R.string.cd_category_symptom),
            categoryNotesTemplate = { joined -> context.getString(R.string.cd_category_notes, joined) },
            journalNote = context.getString(R.string.cd_journal_note),
            listTwoTemplate = { a, b -> context.getString(R.string.cd_list_two, a, b) },
            listThreeTemplate = { a, b, c -> context.getString(R.string.cd_list_three, a, b, c) },
            flowLabels = mapOf(
                FlowIntensity.SPOTTING to context.getString(R.string.flow_spotting),
                FlowIntensity.LIGHT to context.getString(R.string.flow_light),
                FlowIntensity.MEDIUM to context.getString(R.string.flow_medium),
                FlowIntensity.HEAVY to context.getString(R.string.flow_heavy)
            )
        )
        return formatDayDescription(day, labels, locale)
    }

    internal fun formatDayDescription(
        day: CalendarDay,
        labels: Labels,
        locale: Locale = Locale.getDefault()
    ): String {
        val datePart = if (day.isToday) {
            labels.todayTemplate(day.contentDescription)
        } else {
            day.contentDescription
        }

        val extras = mutableListOf<String>()
        if (day.periodPill != null) {
            if (!day.periodPill.isConfirmed) {
                extras.add(labels.periodProjected)
            } else {
                val flow = day.periodFlow
                if (flow != null) {
                    val flowText = labels.flowLabels[flow] ?: flow.name
                    extras.add(labels.periodActiveFlowTemplate(flowText))
                } else {
                    extras.add(labels.periodActive)
                }
            }
        }

        formatLoggedCategories(day, labels, locale)?.let { extras.add(it) }

        if (extras.isEmpty()) {
            return datePart
        }

        val allParts = buildList {
            add(datePart.trimEnd('.'))
            addAll(extras.map { it.trimEnd('.') })
        }
        return allParts.joinToString(separator = ". ", postfix = ".")
    }

    private fun formatLoggedCategories(
        day: CalendarDay,
        labels: Labels,
        locale: Locale
    ): String? {
        val categories = mutableListOf<String>()
        if (day.hasWellness) categories.add(labels.categoryWellness)
        if (day.hasMood) categories.add(labels.categoryMood)
        if (day.hasSymptoms) categories.add(labels.categorySymptom)

        val subject = if (categories.isEmpty()) {
            if (day.hasFreeformNote) labels.journalNote else return null
        } else {
            val joined = when (categories.size) {
                1 -> categories[0]
                2 -> labels.listTwoTemplate(categories[0], categories[1])
                else -> labels.listThreeTemplate(categories[0], categories[1], categories[2])
            }
            val capitalized = joined.replaceFirstChar { char ->
                if (char.isLowerCase()) char.titlecase(locale) else char.toString()
            }
            labels.categoryNotesTemplate(capitalized)
        }

        return labels.notesLoggedTemplate(subject)
    }
}

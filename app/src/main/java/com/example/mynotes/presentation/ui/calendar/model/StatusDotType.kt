package com.example.mynotes.presentation.ui.calendar.model

import androidx.annotation.ColorRes
import com.example.mynotes.R

enum class StatusDotType(@param:ColorRes val colorRes: Int) {
    SYMPTOM(R.color.dot_symptom),
    MOOD(R.color.dot_mood),
    WELLNESS(R.color.dot_wellness),
    NOTE(R.color.dot_note)
}

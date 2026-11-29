package com.example.myfoodtracker.presentation.ui.calendar.model

import androidx.annotation.ColorRes
import com.example.myfoodtracker.R

enum class StatusDotType(@param:ColorRes val colorRes: Int) {
    SYMPTOM(R.color.dot_symptom),
    MOOD(R.color.dot_mood),
    WELLNESS(R.color.dot_wellness),
    NOTE(R.color.dot_note)
}

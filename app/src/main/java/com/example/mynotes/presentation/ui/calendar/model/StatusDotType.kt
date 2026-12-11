package com.example.mynotes.presentation.ui.calendar.model

import androidx.annotation.ColorRes
import com.example.mynotes.R

enum class StatusDotType(@param:ColorRes val colorRes: Int) {
    GREEN(R.color.dot_status_green),
    YELLOW(R.color.dot_status_yellow),
    ORANGE(R.color.dot_status_orange),
    RED(R.color.dot_status_red)
}

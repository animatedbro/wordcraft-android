package com.artcraft.wordcraft.util

import java.util.Locale

enum class MeasurementUnit(val label: String, val suffix: String) {
    INCHES("Inches", "in"),
    CENTIMETERS("Centimeters", "cm")
}

object UnitConverter {
    fun ptToUnit(pt: Float, unit: MeasurementUnit): Float = when (unit) {
        MeasurementUnit.INCHES -> pt / 72f
        MeasurementUnit.CENTIMETERS -> pt * 2.54f / 72f
    }

    fun unitToPt(value: Float, unit: MeasurementUnit): Float = when (unit) {
        MeasurementUnit.INCHES -> value * 72f
        MeasurementUnit.CENTIMETERS -> value * 72f / 2.54f
    }

    fun formatPt(pt: Float, unit: MeasurementUnit): String {
        val v = ptToUnit(pt, unit)
        return String.format(Locale.US, "%.2f %s", v, unit.suffix)
    }

    fun formatFileSize(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}

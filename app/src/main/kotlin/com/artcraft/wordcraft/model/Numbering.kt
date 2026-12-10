package com.artcraft.wordcraft.model

import androidx.compose.runtime.Immutable

enum class NumFormat(val ooxml: String) {
    BULLET("bullet"),
    DECIMAL("decimal"),
    LOWER_LETTER("lowerLetter"),
    UPPER_LETTER("upperLetter"),
    LOWER_ROMAN("lowerRoman"),
    UPPER_ROMAN("upperRoman"),
    NONE("none");

    fun format(value: Int): String = when (this) {
        BULLET -> "•"
        NONE -> ""
        DECIMAL -> value.toString()
        LOWER_LETTER -> toLetters(value, upper = false)
        UPPER_LETTER -> toLetters(value, upper = true)
        LOWER_ROMAN -> toRoman(value).lowercase()
        UPPER_ROMAN -> toRoman(value)
    }

    companion object {
        fun fromOoxml(value: String?): NumFormat =
            entries.firstOrNull { it.ooxml.equals(value, ignoreCase = true) } ?: DECIMAL

        private fun toLetters(n: Int, upper: Boolean): String {
            if (n <= 0) return n.toString()
            val base = if (upper) 'A' else 'a'
            val sb = StringBuilder()
            var v = n
            while (v > 0) {
                v--
                sb.append((base.code + (v % 26)).toChar())
                v /= 26
            }
            return sb.reverse().toString()
        }

        private fun toRoman(n: Int): String {
            if (n <= 0 || n >= 4000) return n.toString()
            val numerals = listOf(
                1000 to "M", 900 to "CM", 500 to "D", 400 to "CD",
                100 to "C", 90 to "XC", 50 to "L", 40 to "XL",
                10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I"
            )
            var rem = n
            val sb = StringBuilder()
            for ((value, sym) in numerals) {
                while (rem >= value) {
                    sb.append(sym)
                    rem -= value
                }
            }
            return sb.toString()
        }
    }
}

@Immutable
data class Level(
    val ilvl: Int,
    val start: Int = 1,
    val format: NumFormat = NumFormat.DECIMAL,
    val text: String = "%1.",
    val indentLeftPt: Float = 36f * (ilvl + 1),
    val hangingPt: Float = 18f
)

@Immutable
data class AbstractNum(
    val id: Int,
    val levels: Map<Int, Level>
) {
    fun level(ilvl: Int): Level = levels[ilvl] ?: levels[0] ?: Level(ilvl)
}

@Immutable
data class NumInstance(
    val numId: Int,
    val abstractNumId: Int
)

@Immutable
data class Numbering(
    val abstractNums: Map<Int, AbstractNum> = emptyMap(),
    val nums: Map<Int, NumInstance> = emptyMap()
) {
    fun isBullet(numId: Int, level: Int = 0): Boolean {
        val absId = nums[numId]?.abstractNumId ?: return numId == BULLET_NUM_ID
        val lvl = abstractNums[absId]?.level(level) ?: return numId == BULLET_NUM_ID
        return lvl.format == NumFormat.BULLET
    }

    fun formatLabel(numId: Int, level: Int, counters: IntArray): String {
        val absId = nums[numId]?.abstractNumId
        val lvl = absId?.let { abstractNums[it]?.level(level) }
            ?: if (numId == BULLET_NUM_ID) Level(level, format = NumFormat.BULLET, text = "•")
            else Level(level, format = NumFormat.DECIMAL, text = "%${level + 1}.")

        if (lvl.format == NumFormat.BULLET) {
            return when (level % 3) {
                0 -> "•"
                1 -> "◦"
                else -> "▪"
            }
        }
        var result = lvl.text
        for (i in 0..8) {
            val token = "%${i + 1}"
            if (result.contains(token)) {
                val count = counters.getOrElse(i) { 1 }
                val fmt = absId?.let { abstractNums[it]?.level(i)?.format } ?: lvl.format
                result = result.replace(token, fmt.format(count))
            }
        }
        return result
    }

    companion object {
        const val BULLET_NUM_ID = 1
        const val DECIMAL_NUM_ID = 2

        fun defaultNumbering(): Numbering {
            val bulletLevels = (0..8).associateWith { lvl ->
                val symbol = when (lvl % 3) {
                    0 -> "•"
                    1 -> "◦"
                    else -> "▪"
                }
                Level(ilvl = lvl, start = 1, format = NumFormat.BULLET, text = symbol, indentLeftPt = 36f * (lvl + 1))
            }
            val decimalLevels = (0..8).associateWith { lvl ->
                val fmt = when (lvl % 3) {
                    0 -> NumFormat.DECIMAL
                    1 -> NumFormat.LOWER_LETTER
                    else -> NumFormat.LOWER_ROMAN
                }
                Level(ilvl = lvl, start = 1, format = fmt, text = "%${lvl + 1}.", indentLeftPt = 36f * (lvl + 1))
            }
            return Numbering(
                abstractNums = mapOf(
                    1 to AbstractNum(1, bulletLevels),
                    2 to AbstractNum(2, decimalLevels)
                ),
                nums = mapOf(
                    BULLET_NUM_ID to NumInstance(BULLET_NUM_ID, 1),
                    DECIMAL_NUM_ID to NumInstance(DECIMAL_NUM_ID, 2)
                )
            )
        }
    }
}

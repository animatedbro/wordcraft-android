package com.artcraft.wordcraft.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberingTest {

    @Test
    fun formatsDecimalLetterAndRomanLevels() {
        val num = Numbering.defaultNumbering()
        assertTrue(num.isBullet(Numbering.BULLET_NUM_ID, 0))
        assertEquals("•", num.formatLabel(Numbering.BULLET_NUM_ID, 0, intArrayOf(1)))
        assertEquals("1.", num.formatLabel(Numbering.DECIMAL_NUM_ID, 0, intArrayOf(1)))
        assertEquals("b.", num.formatLabel(Numbering.DECIMAL_NUM_ID, 1, intArrayOf(1, 2)))
        assertEquals("iv.", num.formatLabel(Numbering.DECIMAL_NUM_ID, 2, intArrayOf(1, 2, 4)))
    }
}

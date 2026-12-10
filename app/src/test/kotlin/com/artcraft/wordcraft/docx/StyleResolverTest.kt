package com.artcraft.wordcraft.docx

import com.artcraft.wordcraft.model.CharProps
import com.artcraft.wordcraft.model.ParaProps
import com.artcraft.wordcraft.model.Style
import com.artcraft.wordcraft.model.StyleKind
import com.artcraft.wordcraft.model.StyleSheet
import org.junit.Assert.assertEquals
import org.junit.Test

class StyleResolverTest {

    @Test
    fun resolvesBasedOnChainAndDirectOverrides() {
        val base = StyleSheet.builtin()
        val custom = Style(
            id = "CustomHeading",
            name = "Custom Heading",
            kind = StyleKind.PARAGRAPH,
            basedOn = "Heading1",
            charProps = CharProps(italic = true)
        )
        val sheet = base.copy(styles = base.styles + (custom.id to custom))

        val resolved = StyleResolver.resolveCharProps(
            directRun = CharProps(sizePt = 20f),
            paraStyleId = "CustomHeading",
            styleSheet = sheet
        )
        assertEquals(true, resolved.bold) // inherited from Heading1
        assertEquals(true, resolved.italic) // from CustomHeading
        assertEquals(20f, resolved.sizePt) // direct override
    }

    @Test
    fun handlesCyclicBasedOnSafely() {
        val s1 = Style(id = "A", name = "A", basedOn = "B", paraProps = ParaProps(spaceAfterPt = 10f))
        val s2 = Style(id = "B", name = "B", basedOn = "A")
        val sheet = StyleSheet(styles = mapOf("A" to s1, "B" to s2))

        val resolved = StyleResolver.resolveParagraphProps(ParaProps(styleId = "A"), sheet)
        assertEquals(10f, resolved.spaceAfterPt)
    }
}

package com.artcraft.wordcraft.docx

import com.artcraft.wordcraft.model.CharProps
import com.artcraft.wordcraft.model.ParaProps
import com.artcraft.wordcraft.model.StyleSheet

object StyleResolver {
    fun resolveParagraphProps(
        direct: ParaProps,
        styleSheet: StyleSheet
    ): ParaProps {
        val chain = styleChain(direct.styleId ?: "Normal", styleSheet)
        var resolved = styleSheet.docDefaultPara
        for (style in chain) {
            resolved = style.paraProps.mergeOver(resolved)
        }
        return direct.mergeOver(resolved)
    }

    fun resolveCharProps(
        directRun: CharProps,
        paraStyleId: String?,
        styleSheet: StyleSheet
    ): CharProps {
        var resolved = styleSheet.docDefaultChar
        val paraChain = styleChain(paraStyleId ?: "Normal", styleSheet)
        for (style in paraChain) {
            resolved = style.charProps.mergeOver(resolved)
        }
        val charStyleId = directRun.styleId
        if (!charStyleId.isNullOrBlank()) {
            val charChain = styleChain(charStyleId, styleSheet)
            for (style in charChain) {
                resolved = style.charProps.mergeOver(resolved)
            }
        }
        return directRun.mergeOver(resolved)
    }

    private fun styleChain(startId: String, styleSheet: StyleSheet): List<com.artcraft.wordcraft.model.Style> {
        val chain = mutableListOf<com.artcraft.wordcraft.model.Style>()
        val visited = HashSet<String>()
        var currentId: String? = startId
        while (currentId != null && visited.add(currentId) && chain.size < 32) {
            val style = styleSheet.get(currentId) ?: break
            chain.add(style)
            currentId = style.basedOn
        }
        return chain.asReversed()
    }
}

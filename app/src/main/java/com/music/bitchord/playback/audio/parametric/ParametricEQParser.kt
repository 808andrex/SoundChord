package com.music.bitchord.playback.audio.parametric

/** Parses AutoEQ `ParametricEQ.txt` filter files into [ParametricEQ]. */
object ParametricEQParser {

    fun parseText(content: String): ParametricEQ {
        var preamp = 0.0
        val bands = mutableListOf<ParametricEQBand>()

        for (line in content.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            when {
                trimmed.startsWith("Preamp:", ignoreCase = true) -> {
                    preamp = parsePreamp(trimmed)
                }
                trimmed.startsWith("Filter", ignoreCase = true) -> {
                    parseFilterLine(trimmed)?.let(bands::add)
                }
            }
        }
        return ParametricEQ(preamp = preamp, bands = bands)
    }

    private fun parsePreamp(line: String): Double {
        val match = Regex("""Preamp:\s*([-+]?\d+\.?\d*)\s*dB""", RegexOption.IGNORE_CASE).find(line)
        return match?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
    }

    private fun parseFilterLine(line: String): ParametricEQBand? {
        if (!line.contains("ON", ignoreCase = true)) return null
        val filterType = when {
            line.contains("LSC", ignoreCase = true) -> ParametricFilterType.LSC
            line.contains("HSC", ignoreCase = true) -> ParametricFilterType.HSC
            line.contains("PK", ignoreCase = true) -> ParametricFilterType.PK
            line.contains("LPQ", ignoreCase = true) -> ParametricFilterType.LPQ
            line.contains("HPQ", ignoreCase = true) -> ParametricFilterType.HPQ
            else -> return null
        }
        val frequency = parseValue(line, "Fc", "Hz") ?: return null
        val gain = parseValue(line, "Gain", "dB") ?: return null
        val q = parseValue(line, "Q", null) ?: return null
        return ParametricEQBand(
            frequency = frequency,
            gain = gain,
            q = q,
            filterType = filterType,
        )
    }

    private fun parseValue(line: String, keyword: String, unit: String?): Double? {
        val unitPattern = if (unit != null) "\\s*$unit" else ""
        val regex = Regex("""$keyword\s+([-+]?\d+\.?\d*)$unitPattern""", RegexOption.IGNORE_CASE)
        return regex.find(line)?.groupValues?.get(1)?.toDoubleOrNull()
    }
}

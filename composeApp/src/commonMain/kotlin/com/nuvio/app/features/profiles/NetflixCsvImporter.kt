package com.nuvio.app.features.profiles

import kotlinx.serialization.Serializable

/**
 * Pure Kotlin parser for per-profile Netflix Viewing History CSV exports.
 * Mirrors tools/parse_netflix_csv.py so CSVs can be imported locally at profile creation.
 */
@Serializable
data class NetflixImportedEpisode(
    val season: Int? = null,
    val seasonLabel: String? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String,
    val date: String,
    val rawTitle: String,
)

@Serializable
data class NetflixImportedSeries(
    val title: String,
    val watchCount: Int,
    val lastWatched: String,
    val firstWatched: String,
    val seasonsSeen: List<Int>,
    val episodes: List<NetflixImportedEpisode>,
)

@Serializable
data class NetflixImportedMovie(
    val title: String,
    val watchCount: Int,
    val lastWatched: String,
    val firstWatched: String,
    val dates: List<String>,
)

@Serializable
data class NetflixImportSummary(
    val totalRows: Int,
    val uniqueSeries: Int,
    val uniqueMovies: Int,
    val dateMin: String? = null,
    val dateMax: String? = null,
)

@Serializable
data class NetflixWatchHistorySeed(
    val schemaVersion: Int = 1,
    val source: String = "netflix_csv",
    val profileId: String,
    val summary: NetflixImportSummary,
    val series: List<NetflixImportedSeries>,
    val movies: List<NetflixImportedMovie>,
)

object NetflixCsvImporter {
    private val seasonRegex = Regex(
        """^(?:Season|Series|Part|Volume|Vol\.?|Book|Chapter|Collection|S)\s*(\d+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val limitedRegex = Regex("""^(?:Limited Series|Miniseries)$""", RegexOption.IGNORE_CASE)
    private val yearRegex = Regex("""^(?:19|20)\d{2}$""")
    private val episodeNumRegex = Regex("""^(?:Episode|Ep\.?)\s*(\d+)\b""", RegexOption.IGNORE_CASE)
    private val datePartsRegex = Regex("""^(\d{1,2})/(\d{1,2})/(\d{2,4})$""")

    private sealed class ClassifiedRow {
        abstract val rawTitle: String
        abstract val dateIso: String

        data class Series(
            val show: String,
            val season: Int?,
            val seasonLabel: String?,
            val episodeNumber: Int?,
            val episodeTitle: String,
            override val rawTitle: String,
            override val dateIso: String,
        ) : ClassifiedRow()

        data class Movie(
            val title: String,
            override val rawTitle: String,
            override val dateIso: String,
        ) : ClassifiedRow()

        data class Ambiguous(
            val prefix: String,
            val suffix: String,
            override val rawTitle: String,
            override val dateIso: String,
        ) : ClassifiedRow()
    }

    fun parse(csvContent: String, profileId: String): NetflixWatchHistorySeed {
        val rows = parseCsvRecords(csvContent)
            .drop(1) // Skip header: Title,Date
            .mapNotNull { cols ->
                val rawTitle = cols.getOrNull(0)?.trim().orEmpty()
                if (rawTitle.isEmpty()) return@mapNotNull null
                val dateIso = normalizeDate(cols.getOrNull(1).orEmpty())
                classify(rawTitle, dateIso)
            }

        val knownShows = mutableSetOf<String>()
        val ambiguousCounts = mutableMapOf<String, Int>()

        rows.forEach { row ->
            when (row) {
                is ClassifiedRow.Series -> knownShows.add(row.show.lowercase())
                is ClassifiedRow.Ambiguous -> {
                    val key = row.prefix.lowercase()
                    ambiguousCounts[key] = (ambiguousCounts[key] ?: 0) + 1
                }
                is ClassifiedRow.Movie -> Unit
            }
        }

        class MutableSeries(val title: String) {
            var watchCount = 0
            var lastWatched = ""
            var firstWatched = ""
            val seasonsSeen = mutableSetOf<Int>()
            val episodes = mutableListOf<NetflixImportedEpisode>()
        }

        class MutableMovie(val title: String) {
            var watchCount = 0
            var lastWatched = ""
            var firstWatched = ""
            val dates = mutableListOf<String>()
        }

        val seriesMap = linkedMapOf<String, MutableSeries>()
        val moviesMap = linkedMapOf<String, MutableMovie>()
        val allDates = mutableListOf<String>()

        for (row in rows) {
            if (row.dateIso.isNotEmpty()) allDates.add(row.dateIso)

            val resolved: ClassifiedRow = when (row) {
                is ClassifiedRow.Ambiguous -> {
                    val key = row.prefix.lowercase()
                    if ((ambiguousCounts[key] ?: 0) >= 2 || key in knownShows) {
                        ClassifiedRow.Series(
                            show = row.prefix,
                            season = null,
                            seasonLabel = null,
                            episodeNumber = null,
                            episodeTitle = row.suffix,
                            rawTitle = row.rawTitle,
                            dateIso = row.dateIso,
                        )
                    } else {
                        ClassifiedRow.Movie(
                            title = row.rawTitle,
                            rawTitle = row.rawTitle,
                            dateIso = row.dateIso,
                        )
                    }
                }
                else -> row
            }

            when (resolved) {
                is ClassifiedRow.Series -> {
                    val entry = seriesMap.getOrPut(resolved.show) { MutableSeries(resolved.show) }
                    entry.watchCount++
                    if (resolved.dateIso.isNotEmpty()) {
                        if (entry.lastWatched.isEmpty() || resolved.dateIso > entry.lastWatched) {
                            entry.lastWatched = resolved.dateIso
                        }
                        if (entry.firstWatched.isEmpty() || resolved.dateIso < entry.firstWatched) {
                            entry.firstWatched = resolved.dateIso
                        }
                    }
                    resolved.season?.let { entry.seasonsSeen.add(it) }
                    entry.episodes.add(
                        NetflixImportedEpisode(
                            season = resolved.season,
                            seasonLabel = resolved.seasonLabel,
                            episodeNumber = resolved.episodeNumber,
                            episodeTitle = resolved.episodeTitle,
                            date = resolved.dateIso,
                            rawTitle = resolved.rawTitle,
                        ),
                    )
                }
                is ClassifiedRow.Movie -> {
                    val entry = moviesMap.getOrPut(resolved.title) { MutableMovie(resolved.title) }
                    entry.watchCount++
                    if (resolved.dateIso.isNotEmpty()) {
                        entry.dates.add(resolved.dateIso)
                        if (entry.lastWatched.isEmpty() || resolved.dateIso > entry.lastWatched) {
                            entry.lastWatched = resolved.dateIso
                        }
                        if (entry.firstWatched.isEmpty() || resolved.dateIso < entry.firstWatched) {
                            entry.firstWatched = resolved.dateIso
                        }
                    }
                }
                is ClassifiedRow.Ambiguous -> Unit
            }
        }

        val seriesList = seriesMap.values
            .map { s ->
                NetflixImportedSeries(
                    title = s.title,
                    watchCount = s.watchCount,
                    lastWatched = s.lastWatched,
                    firstWatched = s.firstWatched,
                    seasonsSeen = s.seasonsSeen.sorted(),
                    episodes = s.episodes.sortedByDescending { it.date },
                )
            }
            .sortedWith(compareByDescending<NetflixImportedSeries> { it.lastWatched }.thenByDescending { it.watchCount })

        val moviesList = moviesMap.values
            .map { m ->
                NetflixImportedMovie(
                    title = m.title,
                    watchCount = m.watchCount,
                    lastWatched = m.lastWatched,
                    firstWatched = m.firstWatched,
                    dates = m.dates,
                )
            }
            .sortedWith(compareByDescending<NetflixImportedMovie> { it.lastWatched }.thenByDescending { it.watchCount })

        allDates.sort()
        return NetflixWatchHistorySeed(
            profileId = profileId,
            summary = NetflixImportSummary(
                totalRows = rows.size,
                uniqueSeries = seriesList.size,
                uniqueMovies = moviesList.size,
                dateMin = allDates.firstOrNull(),
                dateMax = allDates.lastOrNull(),
            ),
            series = seriesList,
            movies = moviesList,
        )
    }

    private fun classify(rawTitle: String, dateIso: String): ClassifiedRow {
        val parts = rawTitle.split(": ").map { it.trim() }
        if (parts.size >= 3) {
            for (idx in 1 until parts.size - 1) {
                val seg = parts[idx]
                val seasonMatch = seasonRegex.matchEntire(seg)
                if (seasonMatch != null) {
                    val show = parts.subList(0, idx).joinToString(": ")
                    val epTitle = parts.subList(idx + 1, parts.size).joinToString(": ")
                    val epNum = episodeNumRegex.find(epTitle)?.groupValues?.get(1)?.toIntOrNull()
                    return ClassifiedRow.Series(show, seasonMatch.groupValues[1].toIntOrNull(), seg, epNum, epTitle, rawTitle, dateIso)
                }
                if (limitedRegex.matches(seg)) {
                    val show = parts.subList(0, idx).joinToString(": ")
                    val epTitle = parts.subList(idx + 1, parts.size).joinToString(": ")
                    val epNum = episodeNumRegex.find(epTitle)?.groupValues?.get(1)?.toIntOrNull()
                    return ClassifiedRow.Series(show, 1, seg, epNum, epTitle, rawTitle, dateIso)
                }
                if (yearRegex.matches(seg)) {
                    val show = parts.subList(0, idx).joinToString(": ")
                    val epTitle = parts.subList(idx + 1, parts.size).joinToString(": ")
                    return ClassifiedRow.Series(show, seg.toIntOrNull(), seg, null, epTitle, rawTitle, dateIso)
                }
            }
            return ClassifiedRow.Series(
                show = parts.dropLast(1).joinToString(": "),
                season = null,
                seasonLabel = null,
                episodeNumber = null,
                episodeTitle = parts.last(),
                rawTitle = rawTitle,
                dateIso = dateIso,
            )
        }
        if (parts.size == 2) {
            return ClassifiedRow.Ambiguous(parts[0], parts[1], rawTitle, dateIso)
        }
        return ClassifiedRow.Movie(rawTitle, rawTitle, dateIso)
    }

    internal fun normalizeDate(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val match = datePartsRegex.matchEntire(trimmed) ?: return trimmed
        val first = match.groupValues[1].padStart(2, '0')
        val second = match.groupValues[2].padStart(2, '0')
        val yearRaw = match.groupValues[3]
        val year = if (yearRaw.length == 2) "20$yearRaw" else yearRaw
        return "$year-$first-$second"
    }

    /** Minimal RFC-4180 CSV parser supporting quoted fields and escaped quotes. */
    private fun parseCsvRecords(content: String): List<List<String>> {
        val cleaned = content.removePrefix("\uFEFF")
        val records = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < cleaned.length) {
            val ch = cleaned[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < cleaned.length && cleaned[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(field.toString())
                        field.clear()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.clear()
                        if (currentRow.any { it.isNotEmpty() }) records.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\r' -> Unit
                    else -> field.append(ch)
                }
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            if (currentRow.any { it.isNotEmpty() }) records.add(currentRow.toList())
        }
        return records
    }
}

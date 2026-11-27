package com.tuanbao.news.data

import com.tuanbao.news.util.parseDateTime
import com.tuanbao.news.util.parseLength
import java.time.LocalDate

object EpisodeMapper {

    private const val MAX_DAYS = 30
    private const val TIMESHIFT_WINDOW_MS = 7L * 24 * 60 * 60 * 1000

    /**
     * Builds the 30-day archive from the CCTV column list, preferring the
     * 19:00 broadcast and falling back to the 21:00 re-airing for days where
     * the column API does not expose a 19:00 entry.
     */
    fun fromArchive(
        items: List<ColumnItem>,
        today: LocalDate,
        todayEpg: EpgProgram?,
    ): List<Episode> {
        val byDate = sortedMapOf<LocalDate, ColumnItem>()

        for (item in items) {
            val dateTime = parseDateTime(item.time) ?: continue
            val date = dateTime.toLocalDate()
            if (date.isAfter(today)) continue

            val current = byDate[date]
            if (current == null) {
                byDate[date] = item
                continue
            }

            val currentHour = parseDateTime(current.time)?.hour ?: -1
            val newHour = dateTime.hour
            val currentRank = rank(currentHour)
            val newRank = rank(newHour)
            if (newRank < currentRank || (newRank == currentRank && newHour > currentHour)) {
                byDate[date] = item
            }
        }

        val episodes = byDate.map { (date, item) ->
            Episode(
                date = date,
                title = "新闻联播",
                guid = item.guid.takeIf { it.isNotBlank() },
                durationSec = parseLength(item.length),
                imageUrl = item.image.takeIf { it.isNotBlank() },
                brief = item.brief.takeIf { it.isNotBlank() },
            )
        }.toMutableList()

        if (todayEpg != null && todayEpg.st > 0L) {
            val startMs = todayEpg.st * 1000L
            val endMs = if (todayEpg.et > todayEpg.st) todayEpg.et * 1000L else startMs + 30 * 60 * 1000L
            val existing = episodes.firstOrNull { it.date == today }
            val duration = ((endMs - startMs) / 1000L).toInt().coerceAtLeast(existing?.durationSec ?: 0)
            if (existing != null) {
                val index = episodes.indexOf(existing)
                episodes[index] = existing.copy(
                    epgStartMs = startMs,
                    epgEndMs = endMs,
                    durationSec = duration,
                )
            } else {
                episodes.add(
                    Episode(
                        date = today,
                        title = "新闻联播",
                        guid = null,
                        durationSec = duration,
                        epgStartMs = startMs,
                        epgEndMs = endMs,
                    ),
                )
            }
        }

        return episodes
            .sortedByDescending { it.date }
            .take(MAX_DAYS)
    }

    /**
     * Lower rank wins: 19:00 broadcast, then 21:00 re-airing, then any other
     * entry on that date.
     */
    private fun rank(hour: Int): Int = when (hour) {
        19 -> 0
        21 -> 1
        else -> 2
    }

    fun stateOf(episode: Episode, nowMs: Long, today: LocalDate): EpisodeState {
        val start = episode.epgStartMs
        val end = episode.epgEndMs
        return when {
            episode.date == today && start != null && end != null && nowMs in start until end ->
                EpisodeState.LIVE

            episode.date == today && start != null && nowMs < start ->
                EpisodeState.UPCOMING

            else -> EpisodeState.REPLAY
        }
    }

    fun isWithinTimeshift(episode: Episode, nowMs: Long, today: LocalDate): Boolean {
        val start = episode.epgStartMs
        return if (start != null) {
            nowMs - start <= TIMESHIFT_WINDOW_MS && nowMs >= start
        } else {
            !episode.date.isBefore(today.minusDays(7))
        }
    }
}

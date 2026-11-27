package com.tuanbao.news.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tuanbao.news.data.CctvRepository
import com.tuanbao.news.data.ChinaNewsRepository
import com.tuanbao.news.data.Episode
import com.tuanbao.news.data.EpisodeMapper
import com.tuanbao.news.data.EpisodeState
import com.tuanbao.news.data.NewsItem
import com.tuanbao.news.data.RadioRepository
import com.tuanbao.news.util.nowMillis
import com.tuanbao.news.util.today
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HomeUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val episodes: List<Episode> = emptyList(),
    val selectedDate: LocalDate? = null,
    val today: LocalDate = today(),
    val error: String? = null,
    val news: List<NewsItem> = emptyList(),
    val newsLoading: Boolean = true,
    val newsRefreshing: Boolean = false,
    val newsError: String? = null,
    val newsUpdatedAt: Long = 0L,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    val repository = CctvRepository(application)
    val newsRepository = ChinaNewsRepository(application)
    val radioRepository = RadioRepository()

    private val _state = MutableStateFlow(HomeUiState())
    val state = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        refreshNews()
        if (_state.value.refreshing) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    loading = it.episodes.isEmpty(),
                    refreshing = true,
                    error = null,
                )
            }
            try {
                val data = repository.loadHome()
                val selected = chooseDefault(
                    episodes = data.episodes,
                    today = data.today,
                    nowMs = nowMillis(),
                    previous = _state.value.selectedDate,
                )
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        episodes = data.episodes,
                        selectedDate = selected,
                        today = data.today,
                        error = null,
                    )
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = "网络连接失败，请检查网络后重试",
                    )
                }
            }
        }
    }

    fun refreshNews() {
        if (_state.value.newsRefreshing) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    newsLoading = it.news.isEmpty(),
                    newsRefreshing = true,
                    newsError = null,
                )
            }
            try {
                val feed = newsRepository.load()
                _state.update {
                    it.copy(
                        news = feed.items,
                        newsLoading = false,
                        newsRefreshing = false,
                        newsError = null,
                        newsUpdatedAt = feed.updatedAtMs,
                    )
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(
                        newsLoading = false,
                        newsRefreshing = false,
                        newsError = "今日要闻加载失败",
                    )
                }
            }
        }
    }

    fun selectDate(date: LocalDate) {
        _state.update { it.copy(selectedDate = date) }
    }

    private fun chooseDefault(
        episodes: List<Episode>,
        today: LocalDate,
        nowMs: Long,
        previous: LocalDate?,
    ): LocalDate? {
        if (previous != null && episodes.any { it.date == previous }) return previous

        val todayEpisode = episodes.firstOrNull { it.date == today }
        if (todayEpisode != null) {
            val state = EpisodeMapper.stateOf(todayEpisode, nowMs, today)
            if (state != EpisodeState.UPCOMING) return today
        }

        return episodes.firstOrNull { it.date.isBefore(today) }?.date
            ?: episodes.firstOrNull()?.date
    }
}

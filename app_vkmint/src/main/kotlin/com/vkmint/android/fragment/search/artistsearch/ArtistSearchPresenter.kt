package com.vkmint.android.fragment.search.artistsearch

import android.os.Bundle
import com.vkmint.android.R
import com.vkmint.android.api.model.VKApiArtist
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.interfaces.IAudioInteractor
import com.vkmint.android.fragment.search.abssearch.AbsSearchPresenter
import com.vkmint.android.fragment.search.criteria.ArtistSearchCriteria
import com.vkmint.android.fragment.search.nextfrom.IntNextFrom
import com.vkmint.common.getParcelableCompat
import com.vkmint.android.model.AudioPlaylist
import com.vkmint.common.trimmedNonNullNoEmpty
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ArtistSearchPresenter(
    accountId: Long,
    criteria: ArtistSearchCriteria?,
    savedInstanceState: Bundle?
) : AbsSearchPresenter<IArtistSearchView, ArtistSearchCriteria, VKApiArtist, IntNextFrom>(
    accountId,
    criteria,
    savedInstanceState
) {
    private val audioInteractor: IAudioInteractor = InteractorFactory.audio
    override val initialNextFrom: IntNextFrom
        get() = IntNextFrom(0)

    override fun isAtLast(startFrom: IntNextFrom): Boolean {
        return startFrom.offset == 0
    }

    override fun onSearchError(throwable: Throwable) {
        super.onSearchError(throwable)
        showError(throwable)
    }

    override fun doSearch(
        accountId: Long,
        criteria: ArtistSearchCriteria,
        startFrom: IntNextFrom
    ): Flow<Pair<List<VKApiArtist>, IntNextFrom>> {
        val nextFrom = IntNextFrom(startFrom.offset + 50)
        return audioInteractor.searchArtists(accountId, criteria, startFrom.offset, 50)
            .map { audio -> Pair(audio, nextFrom) }
    }

    fun onAdd(album: AudioPlaylist) {
        appendJob(
            audioInteractor.followPlaylist(
                accountId,
                album.id,
                album.owner_id,
                album.access_key
            )
                .fromIOToMain({
                    view?.customToast?.showToast(R.string.success)
                }) { throwable ->
                    showError(
                        throwable
                    )
                })
    }

    override fun canSearch(criteria: ArtistSearchCriteria?): Boolean {
        return criteria?.query.trimmedNonNullNoEmpty()
    }

    override fun instantiateEmptyCriteria(): ArtistSearchCriteria {
        return ArtistSearchCriteria("")
    }

    override fun readParcelSaved(savedInstanceState: Bundle, key: String): ArtistSearchCriteria? {
        return savedInstanceState.getParcelableCompat(key)
    }
}

package com.vkmint.android.activity

import com.vkmint.common.activity.NoMainActivity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.Fragment
import com.vkmint.android.Extra
import com.vkmint.android.R
import com.vkmint.android.db.model.AttachmentsTypes
import com.vkmint.android.fragment.docs.DocsFragment
import com.vkmint.android.fragment.docs.DocsListPresenter
import com.vkmint.android.fragment.search.SearchFragmentFactory
import com.vkmint.android.fragment.videos.IVideosListView
import com.vkmint.android.fragment.videos.VideosFragment
import com.vkmint.android.fragment.videos.VideosTabsFragment
import com.vkmint.android.place.Place
import com.vkmint.android.place.PlaceProvider
import com.vkmint.android.util.Utils

class AttachmentsActivity : NoMainActivity(), PlaceProvider {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            val type = (intent.extras ?: return).getInt(Extra.TYPE)
            val accountId = (intent.extras ?: return).getLong(Extra.ACCOUNT_ID)
            val fragment: Fragment? = when (type) {
                AttachmentsTypes.DOC -> DocsFragment.newInstance(
                    accountId,
                    accountId,
                    DocsListPresenter.ACTION_SELECT
                )

                AttachmentsTypes.VIDEO -> VideosTabsFragment.newInstance(
                    accountId,
                    accountId,
                    IVideosListView.ACTION_SELECT
                )

                else -> null
            }
            supportFragmentManager
                .beginTransaction()
                .setCustomAnimations(R.anim.fragment_enter, R.anim.fragment_exit)
                .replace(noMainContainerViewId, fragment ?: return)
                .addToBackStack(null)
                .commit()
        }

        Utils.applyEdgeToEdgeActivity(this)
    }

    override fun openPlace(place: Place) {
        when (place.type) {
            Place.VIDEO_ALBUM -> {
                val fragment: Fragment = VideosFragment.newInstance(place.safeArguments())
                supportFragmentManager
                    .beginTransaction()
                    .setCustomAnimations(R.anim.fragment_enter_pop, R.anim.fragment_exit_pop)
                    .replace(noMainContainerViewId, fragment)
                    .addToBackStack("video_album")
                    .commit()
            }

            Place.SINGLE_SEARCH -> {
                val fragment: Fragment = SearchFragmentFactory.create(place.safeArguments())
                supportFragmentManager
                    .beginTransaction()
                    .setCustomAnimations(R.anim.fragment_enter_pop, R.anim.fragment_exit_pop)
                    .replace(noMainContainerViewId, fragment)
                    .addToBackStack("video_search")
                    .commit()
            }
        }
    }

    companion object {

        fun createIntent(context: Context, accountId: Long, type: Int): Intent {
            return Intent(context, AttachmentsActivity::class.java)
                .putExtra(Extra.TYPE, type)
                .putExtra(Extra.ACCOUNT_ID, accountId)
        }
    }
}

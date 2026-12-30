package com.vkmint.android.activity

import com.vkmint.common.activity.NoMainActivity

import android.os.Bundle
import com.vkmint.android.Extra
import com.vkmint.android.R
import com.vkmint.android.fragment.photos.vkphotoalbums.VKPhotoAlbumsFragment
import com.vkmint.android.fragment.photos.vkphotos.VKPhotosFragment
import com.vkmint.android.place.Place
import com.vkmint.android.place.PlaceProvider
import com.vkmint.android.util.Utils

class PhotoAlbumsActivity : NoMainActivity(), PlaceProvider {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            val intent = intent
            val accountId = (intent.extras ?: return).getLong(Extra.ACCOUNT_ID)
            val ownerId = (intent.extras ?: return).getLong(Extra.OWNER_ID)
            val action = intent.getStringExtra(Extra.ACTION)
            val fragment =
                VKPhotoAlbumsFragment.newInstance(accountId, ownerId, action, null, false)
            supportFragmentManager
                .beginTransaction()
                .setCustomAnimations(R.anim.fragment_enter, R.anim.fragment_exit)
                .add(noMainContainerViewId, fragment)
                .addToBackStack(null)
                .commit()
        }
        Utils.applyEdgeToEdgeActivity(this)
    }

    override fun openPlace(place: Place) {
        if (place.type == Place.VK_PHOTO_ALBUM) {
            val fragment = VKPhotosFragment.newInstance(place.safeArguments())
            supportFragmentManager
                .beginTransaction()
                .setCustomAnimations(R.anim.fragment_enter_pop, R.anim.fragment_exit_pop)
                .replace(noMainContainerViewId, fragment)
                .addToBackStack("photos")
                .commit()
        } else if (place.type == Place.SINGLE_PHOTO) {
            place.launchActivityForResult(
                this,
                SinglePhotoActivity.newInstance(this, place.safeArguments())
            )
        }
    }
}

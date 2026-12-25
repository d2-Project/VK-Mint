package com.vkmint.android.activity

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.tabs.TabLayoutMediator
import com.vkmint.android.Extra
import com.vkmint.android.Includes
import com.vkmint.android.R
import com.vkmint.common.activity.slidr.Slidr.attach
import com.vkmint.common.activity.slidr.model.SlidrConfig
import com.vkmint.common.activity.slidr.model.SlidrPosition
import com.vkmint.android.fragment.absownerslist.OwnersAdapter
import com.vkmint.common.getParcelableCompat
import com.vkmint.common.kJson
import com.vkmint.common.kJsonPretty
import com.vkmint.android.listener.ActivityFuturesListener
import com.vkmint.android.model.DeltaOwner
import com.vkmint.android.model.Owner
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.common.orZero
import com.vkmint.android.picasso.PicassoInstance
import com.vkmint.android.picasso.transforms.RoundTransformation
import com.vkmint.android.place.Place
import com.vkmint.android.place.PlaceFactory
import com.vkmint.android.place.PlaceProvider
import com.vkmint.android.push.OwnerInfo
import com.vkmint.android.settings.CurrentTheme
import com.vkmint.android.settings.Settings
import com.vkmint.android.settings.theme.ThemesController
import com.vkmint.android.util.AppTextUtils.getDateFromUnixTime
import com.vkmint.android.util.DownloadWorkUtils
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CancelableJob
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.toast.CustomToast
import kotlinx.serialization.json.decodeFromBufferedSource
import okio.buffer
import okio.source
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.max

class DeltaOwnerActivity : AppCompatActivity(), PlaceProvider, ActivityFuturesListener {
    private var mToolbar: Toolbar? = null
    private var disposable = CancelableJob()
    private val DOWNLOAD_DATE_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(ThemesController.currentStyle())
        Utils.prepareDensity(this)
        Utils.registerColorsThorVG(this)
        super.onCreate(savedInstanceState)
        attach(
            this,
            SlidrConfig.Builder().fromFromBlackToNormalNavigation(true)
                .position(SlidrPosition.LEFT).scrimColor(CurrentTheme.getColorBackground(this))
                .build()
        )
        setContentView(R.layout.activity_delta_owner)
        setSupportActionBar(findViewById(R.id.toolbar))

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.item_root)) { v, windowInsets ->
            val insets =
                windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val imeFixedBottom =
                if (windowInsets.isVisible(WindowInsetsCompat.Type.ime())) max(
                    windowInsets.getInsets(
                        WindowInsetsCompat.Type.ime()
                    ).bottom, insets.bottom
                ) else insets.bottom
            v.setPadding(
                insets.left, insets.top,
                insets.right,
                imeFixedBottom
            )
            WindowInsetsCompat.CONSUMED
        }

        Utils.applyEdgeToEdgeActivity(this)

        supportActionBar?.title = null
        supportActionBar?.subtitle = null

        val Export: FloatingActionButton = findViewById(R.id.delta_export)

        val action = intent.action
        val delta: DeltaOwner = if (Intent.ACTION_VIEW == action) {
            try {
                Export.visibility = View.GONE
                intent.data?.let { uri ->
                    contentResolver.openInputStream(
                        uri
                    )?.let {
                        val s = kJson.decodeFromBufferedSource(
                            DeltaOwner.serializer(),
                            it.source().buffer()
                        )
                        it.close()
                        s
                    }
                } ?: DeltaOwner()
            } catch (e: Exception) {
                e.printStackTrace()
                CustomToast.createCustomToast(this, null)?.showToastThrowable(e)
                DeltaOwner()
            }
        } else {
            Export.visibility = View.VISIBLE
            intent.extras?.getParcelableCompat(Extra.LIST) ?: DeltaOwner()
        }

        val accountId = intent.extras?.getLong(Extra.ACCOUNT_ID, Settings.get().accounts().current)
            ?: Settings.get().accounts().current

        val Title: TextView = findViewById(R.id.delta_title)
        val Time: TextView = findViewById(R.id.delta_time)
        val Avatar: ImageView = findViewById(R.id.toolbar_avatar)
        val EmptyAvatar: TextView = findViewById(R.id.empty_avatar_text)

        Time.text = getDateFromUnixTime(this, delta.time)

        disposable += OwnerInfo.getRx(this, accountId, delta.ownerId)
            .fromIOToMain(
                { owner ->
                    Export.setOnClickListener {
                        DownloadWorkUtils.CheckDirectory(Settings.get().main().docDir)
                        val file = File(
                            Settings.get().main().docDir, DownloadWorkUtils.makeLegalFilename(
                                "OwnerChanges_" + owner.owner.fullName.orEmpty() + "_" +
                                        Instant.ofEpochMilli(delta.time * 1000L)
                                            .atZone(ZoneId.systemDefault())
                                            .format(DOWNLOAD_DATE_FORMAT.withLocale(Utils.appLocale)), "json"
                            )
                        )
                        var out: FileOutputStream? = null
                        try {
                            val bytes = kJsonPretty.encodeToString(
                                DeltaOwner.serializer(),
                                delta
                            ).toByteArray(
                                Charsets.UTF_8
                            )
                            out = FileOutputStream(file)
                            val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
                            out.write(bom)
                            out.write(bytes)
                            out.flush()
                            Includes.provideApplicationContext().sendBroadcast(
                                @Suppress("deprecation")
                                Intent(
                                    Intent.ACTION_MEDIA_SCANNER_SCAN_FILE,
                                    Uri.fromFile(file)
                                )
                            )
                            CustomToast.createCustomToast(this@DeltaOwnerActivity, null)?.showToast(
                                R.string.saved_to_param_file_name,
                                file.absolutePath
                            )
                        } catch (e: Exception) {
                            e.printStackTrace()
                            CustomToast.createCustomToast(this@DeltaOwnerActivity, null)
                                ?.showToastThrowable(e)
                        } finally {
                            Utils.safelyClose(out)
                        }
                    }

                    Avatar.setOnClickListener {
                        PlaceFactory.getOwnerWallPlace(accountId, owner.owner)
                            .tryOpenWith(this@DeltaOwnerActivity)
                    }
                    if (owner.owner.maxSquareAvatar.nonNullNoEmpty()) {
                        EmptyAvatar.visibility = View.GONE
                        Avatar.let {
                            PicassoInstance.with()
                                .load(owner.owner.maxSquareAvatar)
                                .transform(RoundTransformation())
                                .into(it)
                        }
                    } else {
                        Avatar.let { PicassoInstance.with().cancelRequest(it) }
                        if (owner.owner.fullName.nonNullNoEmpty()) {
                            EmptyAvatar.visibility = View.VISIBLE
                            var name: String = owner.owner.fullName.orEmpty()
                            if (name.length > 2) name = name.take(2)
                            name = name.trim()
                            EmptyAvatar.text = name
                        } else {
                            EmptyAvatar.visibility = View.GONE
                        }
                        Avatar.setImageBitmap(
                            RoundTransformation().localTransform(
                                Utils.createGradientChatImage(
                                    200,
                                    200,
                                    owner.owner.ownerId.orZero()
                                )
                            )
                        )
                    }
                    Title.text = owner.owner.fullName
                },
                {
                    CustomToast.createCustomToast(this@DeltaOwnerActivity, null)
                        ?.showToastThrowable(it)
                }
            )

        val viewPager: ViewPager2 = findViewById(R.id.delta_pager)
        viewPager.setPageTransformer(
            Utils.createPageTransform(
                Settings.get().main().viewpager_page_transform
            )
        )
        val adapter = Adapter(delta, accountId)
        viewPager.adapter = adapter
        TabLayoutMediator(
            findViewById(R.id.delta_tabs),
            viewPager
        ) { tab, position ->
            tab.text = adapter.DeltaOwner.content[position].name
        }.attach()
    }

    private class RecyclerViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivRecycler: RecyclerView = view.findViewById(R.id.alert_recycle)
    }

    private inner class Adapter(val DeltaOwner: DeltaOwner, private val accountId: Long) :
        RecyclerView.Adapter<RecyclerViewHolder>() {
        @SuppressLint("ClickableViewAccessibility")
        override fun onCreateViewHolder(container: ViewGroup, viewType: Int): RecyclerViewHolder {
            return RecyclerViewHolder(
                LayoutInflater.from(container.context)
                    .inflate(R.layout.recycle_frame, container, false)
            )
        }

        override fun onBindViewHolder(holder: RecyclerViewHolder, position: Int) {
            val list = DeltaOwner.content[position]
            val adapter = OwnersAdapter(list.ownerList)
            adapter.setClickListener(object : OwnersAdapter.ClickListener {
                override fun onOwnerClick(owner: Owner) {
                    PlaceFactory.getOwnerWallPlace(accountId, owner)
                        .tryOpenWith(this@DeltaOwnerActivity)
                }
            })
            holder.ivRecycler.layoutManager =
                LinearLayoutManager(this@DeltaOwnerActivity, RecyclerView.VERTICAL, false)
            holder.ivRecycler.adapter = adapter
        }

        override fun getItemCount(): Int {
            return DeltaOwner.content.size
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Utils.updateActivityContext(newBase))
    }

    override fun openPlace(place: Place) {
        Utils.openPlaceWithSwipebleActivity(this, place)
    }

    override fun hideMenu(hide: Boolean) {}
    override fun openMenu(open: Boolean) {}

    override fun setSupportActionBar(toolbar: Toolbar?) {
        super.setSupportActionBar(toolbar)
        mToolbar = toolbar
        resolveToolbarNavigationIcon()
    }

    private fun resolveToolbarNavigationIcon() {
        mToolbar?.setNavigationIcon(com.vkmint.common.R.drawable.close)
        mToolbar?.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
    }

    override fun onDestroy() {
        super.onDestroy()
        disposable.cancel()
    }

    companion object {
        fun showDeltaActivity(context: Context, accountId: Long, delta: DeltaOwner) {
            if (delta.content.isEmpty()) {
                return
            }
            val intent = Intent(context, DeltaOwnerActivity::class.java)
            intent.putExtra(Extra.LIST, delta)
            intent.putExtra(Extra.ACCOUNT_ID, accountId)
            context.startActivity(intent)
        }
    }
}

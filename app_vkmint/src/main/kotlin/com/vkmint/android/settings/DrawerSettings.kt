package com.vkmint.android.settings

import android.content.Context
import androidx.core.content.edit
import de.maxr1998.modernpreferences.PreferenceScreen
import com.vkmint.common.kJson
import com.vkmint.android.model.DrawerCategory
import com.vkmint.android.model.SwitchableCategory
import com.vkmint.android.settings.ISettings.IDrawerSettings
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CoroutinesUtils.createPublishSubject
import com.vkmint.common.util.coroutines.CoroutinesUtils.myEmit
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.serialization.builtins.ListSerializer

internal class DrawerSettings(context: Context) : IDrawerSettings {
    private val app: Context = context.applicationContext
    internal fun makeDefaults(): List<DrawerCategory> {
        return listOf(
            DrawerCategory(SwitchableCategory.FRIENDS),
            DrawerCategory(SwitchableCategory.DIALOGS, false),
            DrawerCategory(SwitchableCategory.FEED, false),
            DrawerCategory(SwitchableCategory.FEEDBACK, false),
            DrawerCategory(SwitchableCategory.STORIES),
            DrawerCategory(SwitchableCategory.CLIPS, Utils.isOfficialDefault),
            DrawerCategory(SwitchableCategory.BIRTHDAYS),
            DrawerCategory(SwitchableCategory.GROUPS),
            DrawerCategory(SwitchableCategory.PHOTOS),
            DrawerCategory(SwitchableCategory.VIDEOS),
            DrawerCategory(SwitchableCategory.MUSIC),
            DrawerCategory(SwitchableCategory.DOCS),
            DrawerCategory(SwitchableCategory.FAVES),
            DrawerCategory(SwitchableCategory.SEARCH, false),
            DrawerCategory(SwitchableCategory.SETTINGS),
            DrawerCategory(SwitchableCategory.ACCOUNTS)
        )
    }

    override var categoriesOrder: List<DrawerCategory>
        get() {
            val defaults = makeDefaults()
            val jsonString =
                PreferenceScreen.getPreferences(app).getString("navigation_menu_order", null)
                    ?: return makeDefaults()

            return try {
                val data =
                    kJson.decodeFromString(ListSerializer(DrawerCategory.serializer()), jsonString)
                var needClear = false
                for (i in data) {
                    var has = false
                    for (s in defaults) {
                        if (s.id == i.id) {
                            has = true
                            break
                        }
                    }
                    if (!has) {
                        needClear = true
                        break
                    }
                }
                for (i in defaults) {
                    var has = false
                    for (s in data) {
                        if (s.id == i.id) {
                            has = true
                            break
                        }
                    }
                    if (!has) {
                        needClear = true
                        break
                    }
                }
                if (needClear) {
                    throw UnsupportedOperationException()
                }
                data
            } catch (_: Exception) {
                PreferenceScreen.getPreferences(app).edit {
                    putString(
                        "navigation_menu_order",
                        kJson.encodeToString(
                            ListSerializer(DrawerCategory.serializer()),
                            defaults
                        )
                    )
                }
                defaults
            }
        }
        set(list) {
            PreferenceScreen.getPreferences(app).edit {
                putString(
                    "navigation_menu_order",
                    kJson.encodeToString(ListSerializer(DrawerCategory.serializer()), list)
                )
            }
            observeChanges.myEmit(list)
        }

    override val observeChanges: SharedFlow<List<DrawerCategory>>
        field = createPublishSubject<List<DrawerCategory>>()

    override fun reset() {
        PreferenceScreen.getPreferences(app).edit {
            remove(
                "navigation_menu_order"
            )
        }
        observeChanges.myEmit(makeDefaults())
    }
}

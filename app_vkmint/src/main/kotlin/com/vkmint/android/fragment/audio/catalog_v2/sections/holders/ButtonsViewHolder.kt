package com.vkmint.android.fragment.audio.catalog_v2.sections.holders

import android.view.View
import com.google.android.material.button.MaterialButton
import com.vkmint.android.R
import com.vkmint.android.link.LinkHelper
import com.vkmint.android.model.AbsModel
import com.vkmint.android.model.catalog_v2_audio.CatalogV2Block
import com.vkmint.android.model.catalog_v2_audio.CatalogV2Button
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.android.place.PlaceFactory
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.Utils

class ButtonsViewHolder(itemView: View) : IViewHolder(itemView) {
    private val button: MaterialButton = itemView.findViewById(R.id.buttonNext)

    override fun bind(position: Int, itemDataHolder: AbsModel, listContentType: String?) {
        if (itemDataHolder !is CatalogV2Block) {
            button.visibility = View.GONE
            itemView.layoutParams.height = Utils.dp(1f)
            return
        }
        if (itemDataHolder.buttons.nonNullNoEmpty()) {
            var catalogAction: CatalogV2Button? = null
            for (i in itemDataHolder.buttons.orEmpty()) {
                if (i.action?.type == "open_section") {
                    //"select_sorting" -> {}
                    catalogAction = i
                }
            }
            if (catalogAction == null) {
                for (i in itemDataHolder.buttons.orEmpty()) {
                    if (i.action?.type == "open_url") {
                        catalogAction = i
                    }
                }
            }
            if (catalogAction == null) {
                if (button.visibility != View.GONE) {
                    button.visibility = View.GONE
                }
                itemView.layoutParams.height = Utils.dp(1f)
            } else {
                if (button.visibility != View.VISIBLE) {
                    button.visibility = View.VISIBLE
                }
                itemView.layoutParams.height = Utils.dp(48f)
                button.text = catalogAction.title
                button.setOnClickListener {
                    if (catalogAction.action?.type == "open_url") {
                        val context = itemView.context
                        if (context != null) {
                            LinkHelper.openUrl(
                                context,
                                Settings.get().accounts().current,
                                catalogAction.action?.url
                            )
                        }
                    } else {
                        catalogAction.section_id?.let { it1 ->
                            val context = itemView.context
                            if (context != null) {
                                PlaceFactory.getCatalogV2AudioSectionPlace(
                                    Settings.get().accounts().current,
                                    it1
                                ).tryOpenWith(context)
                            }
                        }
                    }
                }
            }
        } else {
            if (button.visibility != View.GONE) {
                button.visibility = View.GONE
            }
            itemView.layoutParams.height = Utils.dp(1f)
        }
    }

    class Fabric : ViewHolderFabric {
        override fun create(view: View): IViewHolder {
            return ButtonsViewHolder(
                view
            )
        }

        override fun getLayout(): Int {
            return R.layout.item_catalog_v2_extra_button
        }
    }
}

package com.vkmint.android.fragment.audio.catalog_v2.lists

import com.vkmint.android.fragment.base.core.IErrorView
import com.vkmint.android.fragment.base.core.IMvpView
import com.vkmint.android.model.catalog_v2_audio.CatalogV2List

interface ICatalogV2ListView : IMvpView, IErrorView {
    fun displayData(sections: List<CatalogV2List.CatalogV2ListItem>)
    fun setSection(position: Int)
    fun notifyDataSetChanged()
    fun resolveLoading(visible: Boolean)
}
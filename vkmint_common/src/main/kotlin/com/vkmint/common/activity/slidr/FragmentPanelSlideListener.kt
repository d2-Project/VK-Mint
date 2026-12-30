package com.vkmint.common.activity.slidr

import android.view.View
import androidx.fragment.app.FragmentActivity
import com.vkmint.common.activity.slidr.model.SlidrConfig
import com.vkmint.common.activity.slidr.widget.SliderPanel.OnPanelSlideListener
import com.vkmint.common.tryUnwrapBaseCtx
import com.vkmint.common.util.CommonUtils

internal class FragmentPanelSlideListener(private val view: View, private val config: SlidrConfig) :
    OnPanelSlideListener {
    override fun onStateChanged(state: Int) {
        config.listener?.onSlideStateChanged(state)
    }

    override fun onClosed() {
        if (config.listener?.onSlideClosed() == true) {
            return
        }

        // Ensure that we are attached to a FragmentActivity
        val activity = view.context?.tryUnwrapBaseCtx<FragmentActivity>()

        if (activity != null) {
            if (activity.supportFragmentManager.backStackEntryCount == 0) {
                CommonUtils.finishActivityImmediate(activity)
            } else {
                activity.supportFragmentManager.popBackStack()
            }
        }
    }

    override fun onOpened() {
        config.listener?.onSlideOpened()
    }

    override fun onSlideChange(percent: Float) {
        config.listener?.onSlideChange(percent)
    }
}
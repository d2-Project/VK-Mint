package com.vkmint.android.util.spots

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet

internal class AnimatorPlayer(private val animators: ArrayList<Animator>) :
    AnimatorListenerAdapter() {
    private var interrupted = false
    private var currentSet: AnimatorSet? = null

    override fun onAnimationEnd(animation: Animator) {
        if (!interrupted) animation.start()
    }

    fun play() {
        interrupted = false
        animate()
    }

    fun stop() {
        interrupted = true
        currentSet?.removeListener(this)
        currentSet?.cancel()
        currentSet = null
    }

    private fun animate() {
        if (animators.isEmpty()) {
            return
        }
        val set = AnimatorSet()
        currentSet = set
        set.playTogether(animators)
        set.addListener(this)
        set.start()
    }
}
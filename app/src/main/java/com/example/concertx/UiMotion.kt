package com.example.concertx

import android.animation.ValueAnimator
import android.view.View
import android.view.animation.DecelerateInterpolator

/** Short, interruptible feedback that respects the device's animation setting. */
fun View.pulseFeedback() {
    if (!ValueAnimator.areAnimatorsEnabled()) return
    animate().cancel()
    scaleX = 0.94f
    scaleY = 0.94f
    animate().scaleX(1f).scaleY(1f).setDuration(180)
        .setInterpolator(DecelerateInterpolator()).start()
}

fun View.enterSoftly() {
    if (!ValueAnimator.areAnimatorsEnabled()) return
    alpha = 0f
    translationY = 10f * resources.displayMetrics.density
    animate().alpha(1f).translationY(0f).setDuration(260)
        .setInterpolator(DecelerateInterpolator()).start()
}

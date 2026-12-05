package com.project.tukcompass.utills

import android.graphics.Rect
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnNextLayout
import kotlin.math.max

// For a whole screen (an activity). Use it on findViewById(android.R.id.content).
// Keeps the content clear of the system bars and the keyboard, so the
// scrolling form shrinks above the keyboard instead of hiding behind it.
fun View.applyScreenInsets() {
    val left = paddingLeft
    val top = paddingTop
    val right = paddingRight
    val bottom = paddingBottom

    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val space = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
        )
        v.setPadding(
            left + space.left,
            top + space.top,
            right + space.right,
            bottom + space.bottom
        )

        if (insets.isVisible(WindowInsetsCompat.Type.ime())) v.scrollFocusedFieldIntoView()
        insets
    }
    ViewCompat.requestApplyInsets(this)
}

// For the root of a form inside a fragment. Pads the bottom only by the amount
// the keyboard really covers this view, so it never double-counts space that
// the host activity already handles.
fun View.avoidKeyboard() {
    val basePadding = paddingBottom

    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom

        val location = IntArray(2)
        v.getLocationInWindow(location)
        val spaceBelow = v.rootView.height - (location[1] + v.height)

        val overlap = max(0, keyboard - max(0, spaceBelow))
        v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, basePadding + overlap)

        if (overlap > 0) v.scrollFocusedFieldIntoView()
        insets
    }
    ViewCompat.requestApplyInsets(this)
}

// After the layout shrinks, scroll so the field being typed in is fully visible
private fun View.scrollFocusedFieldIntoView() {
    doOnNextLayout { root ->
        val focused = root.findFocus() ?: return@doOnNextLayout
        val extra = (24 * focused.resources.displayMetrics.density).toInt()
        focused.requestRectangleOnScreen(
            Rect(0, 0, focused.width, focused.height + extra),
            false
        )
    }
}
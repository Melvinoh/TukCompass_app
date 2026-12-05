package com.project.tukcompass.utills

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** Pads this view for the system bars and the keyboard so content stays visible. */
fun View.applySystemBarsAndImePadding() {
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val i = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
        )
        v.setPadding(i.left, i.top, i.right, i.bottom)
        insets
    }
}
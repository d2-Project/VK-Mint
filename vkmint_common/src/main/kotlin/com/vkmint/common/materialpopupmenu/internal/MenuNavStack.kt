package com.vkmint.common.materialpopupmenu.internal

import com.vkmint.common.materialpopupmenu.MaterialPopupMenu

internal object MenuNavStack {

    private val stack = ArrayDeque<MaterialPopupMenu>()
    private var isNavigating = false

    /**
     * Only takes effect if [menu] is the root menu.
     */
    fun init(menu: MaterialPopupMenu) {
        if (menu.isRootMenu()) {
            stack.clear()
            stack.addLast(menu)
        }
    }

    fun navigateBackwards() {
        if (stack.size < 2) {
            stack.lastOrNull()?.dismiss()
            stack.clear()
            return
        }
        isNavigating = true
        try {
            stack.removeLast().dismiss()
            stack.lastOrNull()?.show()
        } finally {
            isNavigating = false
        }
    }

    fun navigateForward(menu: MaterialPopupMenu) {
        isNavigating = true
        try {
            stack.lastOrNull()?.dismiss()
            stack.addLast(menu)
            menu.show()
        } finally {
            isNavigating = false
        }
    }

    fun onDismissed(menu: MaterialPopupMenu) {
        if (isNavigating) return
        if (menu.isRootMenu() || stack.lastOrNull() === menu) {
            stack.clear()
        } else {
            stack.remove(menu)
        }
    }

    internal fun sizeForTest(): Int = stack.size

    internal fun clearForTest() {
        isNavigating = false
        stack.clear()
    }
}
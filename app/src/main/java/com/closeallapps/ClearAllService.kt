package com.closeallapps

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

/**
 * Opens the Recents screen and presses its "Clear all" / "Close all" button.
 *
 * Android doesn't let an ordinary app close other apps, so this does what you would
 * do by hand: open Recents, bring the button into view, tap it. On Pixel phones the
 * button sits past the last app card, off screen, so we swipe the list until it shows.
 * It does nothing until you tap the icon or the Quick Settings tile.
 */
class ClearAllService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: ClearAllService? = null
            private set

        private const val TAG = "CloseAll"
        private const val TICK_MS = 100L              // how often we look at the screen
        private const val MIN_OPEN_MS = 300L          // Recents' opening animation
        private const val READY_FALLBACK_MS = 700L    // start moving by now even if unsure
        private const val SWIPE_MS = 160L             // the swipe that 1.2 proved works on Pixel
        private const val SWIPE_SETTLE_MS = 290L      // let the list settle before the next
        private const val PRESS_CHECK_MS = 600L       // retry the press if Recents is still up
        private const val GIVE_UP_MS = 12_000L

        // Button wording on common phones, compared as whole lower-case phrases.
        private val BUTTON_WORDS = setOf(
            "clear all", "close all", "clear all apps", "close all apps",
            "remove all", "dismiss all", "clear everything", "clear", "kill all",
            "tout effacer", "tout fermer", "borrar todo", "cerrar todo", "limpiar todo",
            "limpar tudo", "fechar tudo", "alle schließen", "alles löschen",
            "chiudi tutto", "cancella tutto", "alles wissen", "alles sluiten",
            "सभी हटाएं", "सभी बंद करें", "সব মুছুন", "அனைத்தையும் அழி", "全部清除", "清除全部", "全部关闭"
        )

        // View ids that launchers use for the button (Pixel: ...:id/clear_all).
        private val BUTTON_ID_ENDINGS = listOf(
            "clear_all", "clear_all_button", "clearall", "clear_all_btn",
            "close_all", "closeall", "clearanimview", "clear_button", "btn_clear"
        )

        private val EMPTY_WORDS = listOf(
            "no recent items", "no recent apps", "no recently used apps",
            "no recent tasks", "nothing here", "no apps running"
        )
    }

    private val handler = Handler(Looper.getMainLooper())
    private var cover: CalmCover? = null
    private var running = false
    private var swipes = 0
    private var recentsOpenedAt = 0L
    private var pressedAt = 0L
    private var gestureTapUsed = false
    private var gestureBusyUntil = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        handler.removeCallbacksAndMessages(null)
        cover?.hide()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        handler.removeCallbacksAndMessages(null)
        cover?.hide()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    private fun now() = SystemClock.uptimeMillis()

    /**
     * Called by the launcher icon (fromTile = false) and the Quick Settings tile (true).
     */
    fun clearAll(fromTile: Boolean = false) {
        if (running) return
        running = true
        swipes = 0
        pressedAt = 0L
        gestureTapUsed = false
        gestureBusyUntil = 0L
        handler.removeCallbacksAndMessages(null)

        // Cover the screen so the apps sliding by in Recents stay out of sight.
        (cover ?: CalmCover(this).also { cover = it }).show()

        var delay = 200L                    // let our icon's screen close first
        if (fromTile && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Put the shade away first, so we never touch the notifications' own "Clear all".
            performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
            delay = 250L
        }
        handler.postDelayed({
            if (!performGlobalAction(GLOBAL_ACTION_RECENTS)) {
                done("Close All couldn't open Recents")
                return@postDelayed
            }
            recentsOpenedAt = now()
            tick()
        }, delay)
    }

    private fun tick() {
        val t = now()
        val elapsed = t - recentsOpenedAt
        if (elapsed < MIN_OPEN_MS) {
            // Too early: the home screen's hidden copy of Recents is still what's showing.
            next(); return
        }
        val roots = recentsRoots()
        val button = roots.firstNotNullOfOrNull { findButton(it) }

        // We pressed the button: did it work?
        if (pressedAt > 0) {
            if (button == null || !button.isVisibleToUser) {
                done(null)                       // Recents closed or the button is gone
                return
            }
            if (t - pressedAt < PRESS_CHECK_MS) {
                next(); return
            }
            pressedAt = 0L                       // still there: press again, with a tap
        }

        if (button != null && button.isVisibleToUser && onScreen(button)) {
            pressedAt = t
            val clicked = !gestureTapUsed && button.isClickable &&
                button.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            gestureTapUsed = true                // any retry taps the spot itself
            if (!clicked) tapCentre(button)
            next(); return
        }

        if (button == null && roots.any { containsEmptyMessage(it) }) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            done("No apps are open")
            return
        }

        if (elapsed >= GIVE_UP_MS) {
            done("Close All couldn't find Clear all, so Recents is still open for you. It saw: " +
                describe(roots))
            return
        }

        // Start moving as soon as Recents is on screen (or after a short wait if we
        // can't tell), and only once the previous swipe has settled. Version 1.3 flicked
        // the list during Recents' opening animation, which most likely stopped it.
        val recentsReady = elapsed >= READY_FALLBACK_MS || roots.any { looksLikeRecents(it) }
        if (recentsReady && t >= gestureBusyUntil) {
            if (button != null) {
                // Found but off screen: ask the list to show it, then swipe toward it.
                button.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
                swipeToward(button)
            } else {
                // On Pixel, Clear all sits past the oldest app, to the left. Swipe that way
                // first, then the other way in case this phone is laid out differently.
                swipes++
                swipeHorizontally(towardsLeftEnd = swipes <= 8)
            }
        }
        next()
    }

    private fun next() {
        handler.postDelayed({ tick() }, TICK_MS)
    }

    /**
     * Pixel's Recents list has the id overview_panel; other launchers use "recents".
     * The home screen holds a hidden copy, so it must also be visible on screen.
     */
    private fun looksLikeRecents(root: AccessibilityNodeInfo): Boolean =
        walk(root) { node ->
            val id = node.viewIdResourceName?.lowercase() ?: ""
            if (!node.isVisibleToUser) null
            else if (id.endsWith("overview_panel") || id.contains("recents") ||
                id.contains("recent_apps") || id.contains("task_view")
            ) node else null
        } != null

    private fun done(message: String?) {
        running = false
        handler.removeCallbacksAndMessages(null)
        // On success, wait a moment so the home screen is back before the cover lifts.
        cover?.hide(afterMs = if (message == null) 150L else 0L)
        if (message != null) {
            Log.i(TAG, message)
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
    }

    /** The active window first (that's Recents), then the other on-screen windows. */
    private fun recentsRoots(): List<AccessibilityNodeInfo> {
        val result = ArrayList<AccessibilityNodeInfo>()
        try {
            rootInActiveWindow?.let { if (it.packageName?.toString() != packageName) result.add(it) }
            for (w in windows) {
                val r = w.root ?: continue
                val pkg = r.packageName?.toString()
                if (pkg == packageName) continue
                if (result.any { it.windowId == r.windowId }) continue
                result.add(r)
            }
        } catch (e: Exception) {
            Log.w(TAG, "reading windows failed", e)
        }
        return result
    }

    private fun clean(s: CharSequence?): String =
        s?.toString()?.trim()?.lowercase()?.replace(Regex("\\s+"), " ") ?: ""

    private fun looksLikeButton(node: AccessibilityNodeInfo): Boolean {
        val id = node.viewIdResourceName?.lowercase() ?: ""
        if (id.contains("notification") || id.contains("dismiss_text")) return false
        val idName = id.substringAfter(":id/", id)
        if (idName.isNotEmpty() && BUTTON_ID_ENDINGS.any { idName == it || idName.endsWith("_$it") }) {
            return true
        }
        return clean(node.text) in BUTTON_WORDS || clean(node.contentDescription) in BUTTON_WORDS
    }

    /** Finds the button; one that's visible on screen wins over a hidden one. */
    private fun findButton(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var hidden: AccessibilityNodeInfo? = null
        walk(root) { node ->
            if (looksLikeButton(node)) {
                if (node.isVisibleToUser && onScreen(node)) return@walk node
                if (hidden == null) hidden = node
            }
            null
        }?.let { return it }
        return hidden
    }

    private fun containsEmptyMessage(root: AccessibilityNodeInfo): Boolean =
        walk(root) { node ->
            val t = clean(node.text)
            if (t.isNotEmpty() && EMPTY_WORDS.any { t.contains(it) }) node else null
        } != null

    /** Breadth-first walk; stops at the first node [visit] returns. */
    private inline fun walk(
        root: AccessibilityNodeInfo,
        visit: (AccessibilityNodeInfo) -> AccessibilityNodeInfo?
    ): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 3000) {
            val node = queue.removeFirst()
            visited++
            visit(node)?.let { return it }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun screenWidth() = resources.displayMetrics.widthPixels
    private fun screenHeight() = resources.displayMetrics.heightPixels

    private fun onScreen(node: AccessibilityNodeInfo): Boolean {
        val b = Rect()
        node.getBoundsInScreen(b)
        return !b.isEmpty && b.left >= 0 && b.top >= 0 &&
            b.right <= screenWidth() && b.bottom <= screenHeight() + 400
    }

    private fun tapCentre(node: AccessibilityNodeInfo): Boolean {
        val b = Rect()
        node.getBoundsInScreen(b)
        if (b.isEmpty) return false
        val path = Path().apply { moveTo(b.exactCenterX(), b.exactCenterY()) }
        return gesture(path, 60)
    }

    /** Swipes the app list so the off-screen button moves into view. */
    private fun swipeToward(node: AccessibilityNodeInfo) {
        val b = Rect()
        node.getBoundsInScreen(b)
        val w = screenWidth()
        when {
            b.right <= w / 2 -> swipeHorizontally(towardsLeftEnd = true)   // button is to the left
            b.left >= w / 2 -> swipeHorizontally(towardsLeftEnd = false)   // button is to the right
            else -> swipeHorizontally(towardsLeftEnd = swipes++ % 2 == 0)
        }
    }

    /**
     * A quick sideways swipe across the middle of the app cards.
     * towardsLeftEnd = finger moves left to right, revealing what's on the left.
     */
    private fun swipeHorizontally(towardsLeftEnd: Boolean) {
        val w = screenWidth().toFloat()
        val y = screenHeight() * 0.45f
        val (from, to) = if (towardsLeftEnd) w * 0.2f to w * 0.85f else w * 0.8f to w * 0.15f
        val path = Path().apply { moveTo(from, y); lineTo(to, y) }
        gestureBusyUntil = now() + SWIPE_MS + SWIPE_SETTLE_MS
        gesture(path, SWIPE_MS)
    }

    private fun gesture(path: Path, durationMs: Long): Boolean {
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
            .build()
        return dispatchGesture(g, null, null)
    }

    /** A short summary for the failure message, to help fix wording on new phones. */
    private fun describe(roots: List<AccessibilityNodeInfo>): String {
        val pkgs = roots.mapNotNull { it.packageName?.toString() }.distinct().take(3)
        val labels = LinkedHashSet<String>()
        roots.firstOrNull()?.let { root ->
            walk(root) { node ->
                val t = node.text?.toString()?.trim().orEmpty()
                val d = node.contentDescription?.toString()?.trim().orEmpty()
                val id = node.viewIdResourceName?.substringAfter(":id/").orEmpty()
                if (id.contains("clear", true) || id.contains("close", true)) labels.add("id:$id")
                for (s in listOf(t, d)) if (s.isNotEmpty() && s.length <= 24) labels.add(s)
                if (labels.size >= 8) node else null
            }
        }
        val summary = "windows ${pkgs.joinToString()}; labels ${labels.joinToString(" | ")}"
        return summary
    }
}

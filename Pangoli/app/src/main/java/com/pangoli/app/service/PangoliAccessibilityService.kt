package com.pangoli.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class PangoliAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: PangoliAccessibilityService? = null
            private set

        @Volatile
        var onCursorTarget: ((Int, Int, Boolean) -> Unit)? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance == this) instance = null
        super.onDestroy()
    }

    private fun moveCursorTo(x: Int, y: Int, isClick: Boolean = true) {
        onCursorTarget?.invoke(x, y, isClick)
    }

    private val refCache = mutableMapOf<String, Pair<Rect, AccessibilityNodeInfo>>()
    private val secretLabelRegex = Regex(
        "\\b(?:sk-|gh[pousr]_|xox[baprs]-|bearer\\b|otp\\b|password|passcode|secret|api[ _-]?key|verification code)\\b",
        RegexOption.IGNORE_CASE
    )

    private fun cleanControlName(raw: String): String {
        val cleaned = raw.replace(Regex("\\s+"), " ").trim()
        if (cleaned.isEmpty() || cleaned.length > 96) return ""
        if (secretLabelRegex.containsMatchIn(cleaned)) return ""
        return cleaned
    }

    /**
     * Opensky-style ref-indexed control map: compact [role, label, cx, cy, ref] rows
     * with cached bounds & node references so tapByRef runs immediately without a second walk.
     */
    fun captureScreenSummary(maxItems: Int = 48): String {
        refCache.clear()
        val root = rootInActiveWindow ?: return "No active window"
        val lines = mutableListOf<String>()
        val rect = Rect()

        fun traverse(node: AccessibilityNodeInfo?) {
            if (node == null || lines.size >= maxItems) return
            if (node.isPassword || !node.isVisibleToUser) return
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                node.hintText?.toString()?.trim().orEmpty()
            } else ""
            val resId = node.viewIdResourceName?.substringAfterLast('/')?.trim().orEmpty()

            val rawLabel = when {
                text.isNotEmpty() -> text
                desc.isNotEmpty() -> desc
                hint.isNotEmpty() -> "hint:$hint"
                node.isEditable && resId.isNotEmpty() -> "input:$resId"
                node.isEditable -> "input_box"
                node.isClickable && resId.isNotEmpty() -> "btn:$resId"
                else -> ""
            }
            val label = cleanControlName(rawLabel)

            if (label.isNotEmpty() && (node.isClickable || node.isEditable || node.isScrollable || text.isNotEmpty() || desc.isNotEmpty())) {
                node.getBoundsInScreen(rect)
                if (rect.width() > 4 && rect.height() > 4) {
                    val role = when {
                        node.isEditable -> "edit"
                        node.isCheckable -> "check"
                        node.isScrollable -> "scroll"
                        node.isClickable -> "click"
                        else -> "text"
                    }
                    val ref = "c${(lines.size + 1).toString().padStart(2, '0')}"
                    refCache[ref] = Rect(rect) to node
                    val focusedTag = if (node.isFocused) ",focused" else ""
                    lines.add("[$role$focusedTag] \"$label\" (${rect.centerX()},${rect.centerY()}) ref=$ref")
                }
            }
            for (i in 0 until node.childCount) {
                traverse(node.getChild(i))
            }
        }

        traverse(root)
        return if (lines.isEmpty()) "Empty screen" else lines.joinToString("\n")
    }

    fun tapByRef(ref: String): Boolean {
        val entry = refCache[ref] ?: return false
        val (rect, node) = entry
        if (rect.width() > 0 && rect.height() > 0) {
            moveCursorTo(rect.centerX(), rect.centerY(), true)
        }
        var clickable: AccessibilityNodeInfo? = node
        while (clickable != null && !clickable.isClickable) {
            clickable = clickable.parent
        }
        if (clickable != null && runCatching { clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK) }.getOrDefault(false)) {
            return true
        }
        return tapAt(rect.centerX(), rect.centerY())
    }

    fun screenFingerprint(): Int {
        val root = rootInActiveWindow ?: return 0
        var hash = 17
        var seen = 0
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || seen > 35) return
            seen++
            hash = 31 * hash + (n.text?.hashCode() ?: 0)
            hash = 31 * hash + (n.contentDescription?.hashCode() ?: 0)
            for (i in 0 until n.childCount) walk(n.getChild(i))
        }
        walk(root)
        return hash
    }

    fun openRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)
    fun openNotifications(): Boolean = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
    fun openQuickSettings(): Boolean = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)

    fun openApp(query: String): Boolean {
        val pm = packageManager
        val cleanQuery = query.lowercase().trim()

        val knownPackages = mapOf(
            "instagram" to "com.instagram.android",
            "insta" to "com.instagram.android",
            "roblox" to "com.roblox.client",
            "whatsapp" to "com.whatsapp",
            "youtube" to "com.google.android.youtube",
            "chrome" to "com.android.chrome",
            "google chrome" to "com.android.chrome",
            "edge" to "com.microsoft.emmx",
            "settings" to "com.android.settings",
            "camera" to "com.android.camera",
            "messages" to "com.google.android.apps.messaging",
            "tiktok" to "com.zhiliaoapp.musically",
            "telegram" to "org.telegram.messenger",
            "spotify" to "com.spotify.music",
            "gmail" to "com.google.android.gm",
            "maps" to "com.google.android.apps.maps",
            "files" to "com.google.android.apps.nbu.files",
            "calculator" to "com.google.android.calculator",
            "clock" to "com.google.android.deskclock",
            "calendar" to "com.google.android.calendar",
            "x" to "com.twitter.android",
            "twitter" to "com.twitter.android",
            "facebook" to "com.facebook.katana"
        )

        knownPackages[cleanQuery]?.let { pkg ->
            pm.getLaunchIntentForPackage(pkg)?.let { intent ->
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                return true
            }
        }

        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        val match = apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase().contains(cleanQuery)
        } ?: return false

        val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)
        return true
    }

    fun tapByText(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val clean = query.lowercase().trim()
        val target = findNodeByText(root, clean) ?: return false
        val rect = Rect()
        target.getBoundsInScreen(rect)
        if (rect.width() > 0 && rect.height() > 0) {
            moveCursorTo(rect.centerX(), rect.centerY(), true)
        }

        var clickable: AccessibilityNodeInfo? = target
        while (clickable != null && !clickable.isClickable) {
            clickable = clickable.parent
        }
        if (clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }
        return tapAt(rect.centerX(), rect.centerY())
    }

    fun tapAt(x: Int, y: Int): Boolean {
        moveCursorTo(x, y, true)
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 70L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun typeText(text: String, submit: Boolean = true): Boolean {
        val clean = text.trim()
        if (clean.isEmpty() || clean.equals("null", ignoreCase = true)) return false
        val root = rootInActiveWindow ?: return false
        val editable = findEditableNode(root) ?: return false

        val rect = Rect()
        editable.getBoundsInScreen(rect)
        if (rect.width() > 0 && rect.height() > 0) {
            moveCursorTo(rect.centerX(), rect.centerY(), true)
        }
        if (!editable.isFocused) {
            editable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            editable.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            if (rect.width() > 0 && rect.height() > 0) {
                tapAt(rect.centerX(), rect.centerY())
            }
        }

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, clean)
        }
        val setOk = editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

        if (submit && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            editable.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        }
        return setOk
    }

    fun pressEnter(): Boolean {
        val root = rootInActiveWindow ?: return false
        val editable = findEditableNode(root)
        if (editable != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val rect = Rect()
            editable.getBoundsInScreen(rect)
            if (rect.width() > 0 && rect.height() > 0) {
                moveCursorTo(rect.centerX(), rect.centerY(), true)
            }
            if (editable.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)) {
                return true
            }
        }
        val dm = resources.displayMetrics
        return tapAt((dm.widthPixels * 0.91f).toInt(), (dm.heightPixels * 0.92f).toInt())
    }

    fun scroll(direction: String): Boolean {
        val dm = resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val startY = if (direction.lowercase().contains("up")) dm.heightPixels * 0.35f else dm.heightPixels * 0.72f
        val endY = if (direction.lowercase().contains("up")) dm.heightPixels * 0.72f else dm.heightPixels * 0.35f
        moveCursorTo(cx.toInt(), startY.toInt(), false)

        val root = rootInActiveWindow ?: return false
        val scrollable = findScrollableNode(root)
        if (scrollable != null) {
            val action = if (direction.lowercase().contains("up")) {
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            } else {
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            }
            if (scrollable.performAction(action)) return true
        }
        val path = Path().apply {
            moveTo(cx, startY)
            lineTo(cx, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 280L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun pressBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun pressHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    fun hasActiveElements(): Boolean {
        val root = rootInActiveWindow ?: return false
        return root.childCount > 0
    }

    fun tapEditable(): Boolean {
        val root = rootInActiveWindow ?: return false
        val editable = findEditableNode(root) ?: return false
        val rect = Rect()
        editable.getBoundsInScreen(rect)
        if (rect.width() > 0 && rect.height() > 0) {
            moveCursorTo(rect.centerX(), rect.centerY(), true)
        }
        if (editable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        return tapAt(rect.centerX(), rect.centerY())
    }

    private fun findNodeByText(node: AccessibilityNodeInfo?, query: String): AccessibilityNodeInfo? {
        if (node == null) return null
        var exactMatch: AccessibilityNodeInfo? = null
        var partialMatch: AccessibilityNodeInfo? = null

        fun scan(cur: AccessibilityNodeInfo?) {
            if (cur == null || exactMatch != null) return
            val text = cur.text?.toString()?.lowercase()?.trim() ?: ""
            val desc = cur.contentDescription?.toString()?.lowercase()?.trim() ?: ""
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                cur.hintText?.toString()?.lowercase()?.trim() ?: ""
            } else ""
            val resId = cur.viewIdResourceName?.substringAfterLast('/')?.lowercase() ?: ""

            if (text == query || desc == query || hint == query) {
                exactMatch = cur
                return
            }
            if (partialMatch == null && (text.contains(query) || desc.contains(query) || hint.contains(query) || resId.contains(query))) {
                partialMatch = cur
            }
            for (i in 0 until cur.childCount) {
                scan(cur.getChild(i))
            }
        }

        scan(node)
        return exactMatch ?: partialMatch
    }

    private fun findEditableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable && node.isFocused) return node
        if (node.isEditable) return node
        for (i in 0 until node.childCount) {
            findEditableNode(node.getChild(i))?.let { return it }
        }
        return null
    }

    private fun findScrollableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            findScrollableNode(node.getChild(i))?.let { return it }
        }
        return null
    }
}

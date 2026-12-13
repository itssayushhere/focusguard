package com.focusguard

import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView

class MainActivity : Activity() {
    private lateinit var content: LinearLayout
    private var apps: List<Pair<String, String>>? = null // (package, label), null while loading

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(context, 20), Ui.dp(context, 16), Ui.dp(context, 20), Ui.dp(context, 32))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.INK)
            addView(ScrollView(context).apply { addView(content) }, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        setContentView(root)
        Ui.edgeToEdge(this, root)
    }

    override fun onResume() {
        super.onResume()
        loadApps() // reload ticks: the pause screen may have removed one
        render()
    }

    private fun render() {
        content.removeAllViews()
        content.addView(header())
        guard()
    }

    // ---------- shared ----------

    private fun header() = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, 0, 0, Ui.dp(context, 20))
        addView(ImageView(context).apply { setImageResource(R.drawable.ic_logo) }, LinearLayout.LayoutParams(Ui.dp(context, 36), Ui.dp(context, 36)))
        addView(Ui.title(context, "FOCUSGUARD", 24f).apply { setPadding(Ui.dp(context, 8), 0, 0, 0) }, LinearLayout.LayoutParams(0, -2, 1f))
        val on = serviceOn()
        addView(Ui.label(context, if (on) "■ ONLINE" else "■ OFFLINE", if (on) Ui.CYAN else Ui.SIGNAL))
    }

    private fun intro(kicker: String, title: String) {
        content.addView(Ui.label(this, kicker))
        content.addView(Ui.title(this, title).apply { setPadding(0, Ui.dp(context, 6), 0, Ui.dp(context, 4)) })
        content.addView(View(this).apply { setBackgroundColor(Ui.AMBER) }, LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 4)))
        content.addView(Ui.gap(this, 20))
    }

    private fun section(card: LinearLayout) {
        content.addView(card)
        content.addView(Ui.gap(this))
    }

    /** Text field + ADD button; blank input is ignored. */
    private fun addRow(hint: String, onAdd: (String) -> Unit) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        val field = Ui.input(context, hint)
        addView(field, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = Ui.dp(context, 10) })
        addView(Ui.button(context, "Add") {
            field.text.toString().trim().takeIf { it.isNotEmpty() }?.let { onAdd(it); render() }
        })
        setPadding(0, 0, 0, Ui.dp(context, 8))
    }

    // ---------- GUARD ----------

    private fun guard() {
        intro("Shield // status", "Focus")
        val on = serviceOn()
        val admin = getSystemService(DevicePolicyManager::class.java).isAdminActive(AdminReceiver.component(this))
        // Power saving modes kill the blocker unless FocusGuard is exempt from battery optimization.
        val battery = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        section(Ui.card(this, "Systems").apply {
            fun status(name: String, ok: Boolean, okText: String, badText: String) = addView(LinearLayout(context).apply {
                setPadding(0, Ui.dp(context, 6), 0, Ui.dp(context, 6))
                addView(Ui.body(context, name), LinearLayout.LayoutParams(0, -2, 1f))
                addView(Ui.label(context, if (ok) okText else badText, if (ok) Ui.CYAN else Ui.SIGNAL))
            })
            status("Scroll & porn blocker", on, "■ online", "■ offline")
            status("Uninstall lock", admin, "■ locked", "■ open")
            status("Power saving mode", battery, "■ survives", "■ stops it")
            addView(Ui.gap(context, 12))
            addView(Ui.button(context, if (on) "Accessibility settings" else "Turn on protection", primary = !on) {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            })
            if (!battery) {
                addView(Ui.gap(context, 8))
                addView(Ui.button(context, "Keep running in power saving") {
                    try {
                        startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                    } catch (e: ActivityNotFoundException) {
                        startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                })
            }
            if (!admin) {
                addView(Ui.gap(context, 8))
                addView(Ui.button(context, "Lock uninstall (device admin)") {
                    startActivity(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, AdminReceiver.component(this@MainActivity))
                        .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                            // No guard words (Detector.TAMPER_TERMS) here, or the guard would block this screen.
                            "Keeps FocusGuard on your phone through weak moments."))
                })
            }
        })
        content.addView(Ui.body(this, "FocusGuard only wakes up inside the apps you tick. It closes Reels, Shorts and " +
            "TikTok when you scroll, and adult content when it shows up. Tick your browsers too.\n\n" +
            "Unticking an app makes you stop, wait 5:00 and think first. Turning FocusGuard off or uninstalling it " +
            "makes you wait 10:00.\n\n" +
            "Super / maximum power saving freezes FocusGuard, so switching it on also needs the 10:00 pause. " +
            "If you use it anyway, add FocusGuard to its allowed apps.",
            Ui.MUTED).apply { textSize = 14f })
        content.addView(Ui.gap(this, 20))

        blockedWords()
        val watched = WatchList.get(this)
        section(Ui.card(this, "Apps to watch", "${apps?.count { it.first in watched } ?: 0} watched").apply {
            val list = apps
            if (list == null) addView(Ui.body(context, "Loading apps…", Ui.MUTED))
            // Watched apps first, so the important ones are at the top.
            list?.sortedBy { it.first !in watched }?.forEach { (pkg, label) ->
                addView(Ui.checkRow(context, label, null, pkg in watched, onToggle = { toggleApp(pkg, label, pkg in watched) }))
            }
        })
    }

    /** Built-in words are only counted, not listed or removable; removing your own goes through the pause screen. */
    private fun blockedWords() {
        val mine = WatchList.userWords(this).sorted()
        section(Ui.card(this, "Blocked words", "${Detector.DEFAULT_WORDS.size + mine.size} words").apply {
            addView(Ui.body(context, "Any screen in a watched app showing one of these is closed, and any installed app " +
                "named after one is blocked. ${Detector.DEFAULT_WORDS.size} built-in words (porn sites, Tango, eLive, " +
                "hot pics…) are always on.", Ui.MUTED).apply { textSize = 13f })
            addView(Ui.gap(context, 12))
            addView(addRow("Add a word or phrase, e.g. hot pics") {
                WatchList.setUserWords(this@MainActivity, WatchList.userWords(this@MainActivity) + it.lowercase())
            })
            mine.forEach { w ->
                addView(Ui.body(context, "✕  $w").apply {
                    setPadding(0, Ui.dp(context, 10), 0, Ui.dp(context, 10))
                    setOnClickListener {
                        startActivity(Intent(this@MainActivity, BlockActivity::class.java)
                            .putExtra(BlockActivity.EXTRA_REASON, BlockActivity.REASON_UNTICK)
                            .putExtra(BlockActivity.EXTRA_WORD, w))
                    }
                })
            }
        })
    }

    private fun toggleApp(pkg: String, label: String, watched: Boolean) {
        if (watched) {
            // Unticking goes through the pause screen, which removes the app if you get through it.
            startActivity(Intent(this, BlockActivity::class.java)
                .putExtra(BlockActivity.EXTRA_REASON, BlockActivity.REASON_UNTICK)
                .putExtra(BlockActivity.EXTRA_PKG, pkg))
            return
        }
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Protect yourself from $label?")
            .setMessage("Are you sure you want to do this? FocusGuard will step in whenever " +
                "$label starts stealing your time or pulling you toward things you'll regret.\n\n" +
                "Every no to a cheap dopamine hit is a yes to the person you want to become. " +
                "Unticking it later will take 5:00 of waiting and thinking.")
            .setPositiveButton("Confirm") { _, _ ->
                // Keep defaults that aren't installed, so they work if installed later.
                WatchList.set(this, WatchList.get(this) + pkg)
                render()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun loadApps() = Thread {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = packageManager.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.packageName to it.loadLabel(packageManager).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        runOnUiThread { apps = list; render() }
    }.start()

    private fun serviceOn() = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        ?.contains("$packageName/") == true

}

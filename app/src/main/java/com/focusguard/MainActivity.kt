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
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.Toast
import kotlin.concurrent.thread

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
        ReviveJob.schedule(this)
        thread {
            if (Revive.restartIfDead(this)) {
                Thread.sleep(1_500) // Android connects the service a moment after it is switched on
                runOnUiThread { render() }
            }
        }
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
        val on = serviceRunning()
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
        val on = serviceRunning()
        val stopped = !on && Revive.isOn(this)
        val restart = Revive.canRestart(this)
        val admin = getSystemService(DevicePolicyManager::class.java).isAdminActive(AdminReceiver.component(this))
        // Power saving modes kill the blocker unless FocusGuard is exempt from battery optimization.
        val battery = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        section(Ui.card(this, "Systems").apply {
            fun status(name: String, ok: Boolean, okText: String, badText: String) = addView(LinearLayout(context).apply {
                setPadding(0, Ui.dp(context, 6), 0, Ui.dp(context, 6))
                addView(Ui.body(context, name), LinearLayout.LayoutParams(0, -2, 1f))
                addView(Ui.label(context, if (ok) okText else badText, if (ok) Ui.CYAN else Ui.SIGNAL))
            })
            status("Scroll & porn blocker", on, "■ online", if (stopped) "■ stopped" else "■ offline")
            if (BuildConfig.GUARDED) status("Uninstall lock", admin, "■ locked", "■ open")
            status("Normal power saving", battery, "■ survives", "■ stops it")
            if (BuildConfig.GUARDED) status("Self-restart", restart, "■ ready", "■ not set up")
            if (stopped) {
                addView(Ui.body(context, "The phone stopped FocusGuard. Turn it off and on again in Accessibility.", Ui.SIGNAL))
            }
            if (BuildConfig.GUARDED && !restart) {
                addView(Ui.body(context, "To let FocusGuard restart itself, run once from a computer:\n" +
                    "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS", Ui.MUTED).apply {
                    textSize = 13f
                    setTextIsSelectable(true)
                })
            }
            addView(Ui.gap(context, 12))
            addView(Ui.button(context, if (on) "Accessibility settings" else "Turn on protection", primary = !on) {
                if (on) startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) else askConsent()
            })
            if (!battery) {
                addView(Ui.gap(context, 8))
                addView(Ui.button(context, "Keep running in power saving") {
                    // Asking directly needs a permission the Play build doesn't have; there the user picks us from the list.
                    try {
                        if (!BuildConfig.GUARDED) throw ActivityNotFoundException()
                        startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                    } catch (e: ActivityNotFoundException) {
                        startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                })
            }
            if (BuildConfig.GUARDED && !admin) {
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
            "Unticking an app makes you stop, wait 5:00 and think first." +
            (if (BuildConfig.GUARDED) " Turning FocusGuard off or uninstalling it makes you wait 10:00." else "") + "\n\n" +
            "Super / maximum power saving stops FocusGuard unless it is one of that mode's allowed apps. " +
            "Add it now: turn the mode on, tap Edit and add FocusGuard." +
            (if (BuildConfig.GUARDED) " Switching the mode on needs the 10:00 pause." else ""),
            Ui.MUTED).apply { textSize = 14f })
        content.addView(Ui.gap(this, 20))

        blockedWords()
        blockScreen()
        val watched = WatchList.get(this)
        val timers = WatchList.timers(this)
        section(Ui.card(this, "Apps to watch", "${apps?.count { it.first in watched } ?: 0} watched").apply {
            addView(Ui.body(context, "Tick the box to block Reels, Shorts and porn in an app. Tap + TIMER to limit how long " +
                "you can use it each day; when the time is up it stays closed until midnight. " +
                "You can use one, both or neither. Raising or removing a limit needs the 5:00 pause.", Ui.MUTED).apply { textSize = 13f })
            addView(Ui.gap(context, 8))
            val list = apps
            if (list == null) addView(Ui.body(context, "Loading apps…", Ui.MUTED))
            // Picked apps first, so the important ones are at the top.
            list?.sortedBy { it.first !in watched && it.first !in timers }?.forEach { (pkg, label) ->
                val limit = timers[pkg]
                val used = limit?.let { "${Ui.duration((WatchList.usedMs(context, pkg) / 60_000).toInt())} of ${Ui.duration(it)} used" }
                addView(Ui.checkRow(context, label, used, pkg in watched, onToggle = { toggleApp(pkg, label, pkg in watched) }).apply {
                    addView(Ui.timerTick(context, label, limit) { editTimer(pkg, label, limit) })
                })
            }
        })
        content.addView(Ui.button(this, "Privacy policy", primary = false) { showPrivacy() })
    }

    /** Google Play requires this consent before accessibility is switched on. */
    private fun askConsent() {
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("How FocusGuard uses accessibility")
            .setMessage("FocusGuard uses Android's Accessibility API to see which app is open and to read the text and " +
                "layout on screen in the apps you tick. It needs this to close Reels, Shorts and adult content. " +
                "In apps you set a limit for, it also counts how long you use them.\n\n" +
                "What it reads is checked on your phone and thrown away. It is never saved, sent or shared. " +
                "Only the minutes used today are kept, on this phone.\n\n" +
                "You can switch it off at any time in Accessibility settings.")
            .setPositiveButton("I agree") { _, _ -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            .setNegativeButton("No thanks", null)
            .show()
    }

    private fun showPrivacy() {
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Privacy policy")
            .setMessage(resources.openRawResource(R.raw.privacy).bufferedReader().use { it.readText() })
            .setPositiveButton("Close", null)
            .show()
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

    /** Changing these needs no pause: it doesn't weaken blocking. */
    private fun blockScreen() {
        val pictures = BlockMedia.pictures(this)
        val lines = BlockMedia.lines(this).sorted()
        section(Ui.card(this, "Block screen", if (pictures.size == 1) "1 picture" else "${pictures.size} pictures").apply {
            addView(Ui.body(context, "Add your own pictures or lines for the block screens. With none, you see quotes.",
                Ui.MUTED).apply { textSize = 13f })
            addView(Ui.gap(context, 12))
            pictures.forEach { file ->
                addView(LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, Ui.dp(context, 6), 0, Ui.dp(context, 6))
                    addView(ImageView(context).apply {
                        setImageDrawable(BlockMedia.load(file, 240))
                        scaleType = ImageView.ScaleType.CENTER_CROP
                    }, LinearLayout.LayoutParams(Ui.dp(context, 64), Ui.dp(context, 64)))
                    addView(Ui.body(context, "✕  Remove").apply { setPadding(Ui.dp(context, 14), 0, 0, 0) })
                    setOnClickListener { file.delete(); render() }
                })
            }
            addView(Ui.gap(context, 6))
            addView(Ui.button(context, "Add pictures") {
                startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("image/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), PICK_PICTURES)
            })
            addView(Ui.gap(context, 12))
            addView(addRow("Add your own line, e.g. Call mum") {
                BlockMedia.setLines(this@MainActivity, BlockMedia.lines(this@MainActivity) + it)
            })
            lines.forEach { line ->
                addView(Ui.body(context, "✕  $line").apply {
                    setPadding(0, Ui.dp(context, 10), 0, Ui.dp(context, 10))
                    setOnClickListener {
                        BlockMedia.setLines(this@MainActivity, BlockMedia.lines(this@MainActivity) - line)
                        render()
                    }
                })
            }
        })
    }

    @Deprecated("Plain Activity has no result API without adding a library.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != PICK_PICTURES || resultCode != RESULT_OK || data == null) return
        val uris = data.clipData?.let { clip -> (0 until clip.itemCount).map { clip.getItemAt(it).uri } }
            ?: listOfNotNull(data.data)
        thread {
            val refused = uris.count { !BlockMedia.add(this, it) }
            runOnUiThread {
                if (refused > 0) Toast.makeText(this, "$refused not added: not a picture, or over 20 MB.", Toast.LENGTH_LONG).show()
                render()
            }
        }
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

    /** Setting or lowering a limit is instant; raising or removing one goes through the pause screen. */
    private fun editTimer(pkg: String, label: String, limit: Int?) {
        val builder = AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
        fun picker(max: Int, start: Int, unit: String) = NumberPicker(builder.context).apply {
            maxValue = max; value = start; setFormatter { "$it $unit" }
        }
        val hours = picker(23, (limit ?: 30) / 60, "h")
        val minutes = picker(59, (limit ?: 30) % 60, "min")
        fun loosen(newLimit: Int?) = startActivity(Intent(this, BlockActivity::class.java)
            .putExtra(BlockActivity.EXTRA_REASON, BlockActivity.REASON_UNTICK)
            .putExtra(BlockActivity.EXTRA_TIMER, pkg)
            .apply { newLimit?.let { putExtra(BlockActivity.EXTRA_MINUTES, it) } })
        builder.setTitle("$label: time allowed each day")
            .setMessage("When it runs out, $label stays closed until midnight. 0 keeps it closed all day. " +
                "Raising or removing the limit later takes 5:00 of waiting and thinking.")
            .setView(LinearLayout(builder.context).apply { gravity = Gravity.CENTER; addView(hours); addView(minutes) })
            .setPositiveButton("Save") { _, _ ->
                hours.clearFocus(); minutes.clearFocus() // takes over a number still being typed
                val chosen = hours.value * 60 + minutes.value
                if (limit != null && chosen > limit) loosen(chosen)
                else { WatchList.setTimer(this, pkg, chosen); render() }
            }
            .setNegativeButton("Cancel", null)
            .apply { if (limit != null) setNeutralButton("Remove limit") { _, _ -> loosen(null) } }
            .show()
    }

    private fun loadApps() = Thread {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = packageManager.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.packageName to it.loadLabel(packageManager).toString() }
            .filter { it.first != packageName && (BuildConfig.GUARDED || it.first !in Detector.GUARD_PKGS) }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        runOnUiThread { apps = list; render() }
    }.start()

    // Switched on is not enough: the phone can kill the service and leave the switch on.
    private fun serviceRunning() = Revive.isOn(this) && GuardService.running

    private companion object {
        const val PICK_PICTURES = 1
    }

}

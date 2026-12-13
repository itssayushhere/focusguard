package com.focusguard

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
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
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var planner: Planner
    private lateinit var content: LinearLayout
    private lateinit var tabBar: LinearLayout
    private var tab = GUARD
    private var apps: List<Pair<String, String>>? = null // (package, label), null while loading
    private var habitStart = LocalDate.now()
    private var habitEnd = YearMonth.now().atEndOfMonth()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        planner = Planner.load(this)
        tab = savedInstanceState?.getInt("tab") ?: GUARD
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(context, 20), Ui.dp(context, 16), Ui.dp(context, 20), Ui.dp(context, 32))
        }
        tabBar = LinearLayout(this).apply {
            setBackgroundColor(Ui.INK2)
            setPadding(Ui.dp(context, 12), Ui.dp(context, 10), Ui.dp(context, 12), Ui.dp(context, 10))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.INK)
            addView(ScrollView(context).apply { addView(content) }, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(tabBar)
        }
        setContentView(root)
        Ui.edgeToEdge(this, root)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt("tab", tab)
    }

    override fun onResume() {
        super.onResume()
        loadApps() // reload ticks: the pause screen may have removed one
        AdminReceiver.lockDown(this)
        render()
        Cloud.sync(this, planner) { planner = it; render() }
    }

    private fun render() {
        content.removeAllViews()
        content.addView(header())
        when (tab) {
            TODAY -> today()
            MONTH -> month()
            else -> guard()
        }
        tabBar.removeAllViews()
        listOf(GUARD to "Focus", TODAY to "Today", MONTH to "Month").forEach { (t, name) ->
            val b = Ui.button(this, name, primary = t == tab) { tab = t; render() }
            if (t != tab) { b.background = null; b.setTextColor(Ui.MUTED) }
            tabBar.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        }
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
            field.text.toString().trim().takeIf { it.isNotEmpty() }?.let { onAdd(it); save() }
        })
        setPadding(0, 0, 0, Ui.dp(context, 8))
    }

    private fun confirmDelete(what: String, onYes: () -> Unit) {
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Delete \"$what\"?")
            .setPositiveButton("Delete") { _, _ -> onYes(); save() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun save() {
        planner.save(this)
        Cloud.push(this, planner)
        render()
    }

    private fun empty(card: LinearLayout, text: String) = card.addView(Ui.body(this, text, Ui.MUTED))

    // ---------- TODAY ----------

    private fun today() {
        val day = LocalDate.now()
        intro("Daily ops // ${day.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH))}", "Today")
        content.addView(Ui.body(this, "“${Quotes.ALL[day.dayOfYear % Quotes.ALL.size]}”", Ui.MUTED).apply { textSize = 14f })
        content.addView(Ui.gap(this, 20))
        if (!serviceOn()) {
            section(Ui.card(this, "⚠ Protection offline", headingColor = Ui.SIGNAL).apply {
                addView(Ui.body(context, "The scroll and porn blocker is off. Turn it on in the FOCUS tab."))
            })
        }

        val habits = planner.habitsOn(day)
        section(Ui.card(this, "Habits", "${habits.count { day in it.doneDays }}/${habits.size} done").apply {
            if (habits.isEmpty()) empty(this, "No habits for today. Add them in the MONTH tab.")
            habits.forEach { h ->
                val streak = h.streak(day)
                addView(Ui.checkRow(context, h.title,
                    (if (streak > 0) "🔥 $streak day streak · " else "") + "ends ${fmt(h.end)}",
                    day in h.doneDays, onToggle = {
                        if (!h.doneDays.remove(day)) h.doneDays += day
                        save()
                    }))
            }
        })

        val tasks = planner.tasksFor(day)
        section(Ui.card(this, "Tasks", "${tasks.count { it.done }}/${tasks.size} done").apply {
            addView(addRow("What needs to get done today?") { planner.tasks += Item(planner.newId(), it, day.toString()) })
            if (tasks.isEmpty()) empty(this, "Nothing yet. Add your first task above.")
            tasks.forEach { t ->
                val carried = if (t.day < day.toString()) "carried over from ${fmt(LocalDate.parse(t.day))}" else null
                addView(Ui.checkRow(context, t.title, carried, t.done,
                    onToggle = { t.done = !t.done; save() },
                    onLong = { confirmDelete(t.title) { planner.tasks.remove(t) } }))
            }
        })
        content.addView(Ui.label(this, "Long-press a task to delete it", Ui.MUTED).apply { textSize = 10f })
    }

    // ---------- MONTH ----------

    private fun month() {
        val month = YearMonth.now()
        val today = LocalDate.now()
        intro("Monthly ops // ${month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))}", "This month")

        val goals = planner.goalsFor(month)
        section(Ui.card(this, "Goals", "${goals.count { it.done }}/${goals.size} done").apply {
            addView(addRow("A goal for this month") { planner.goals += Item(planner.newId(), it, month.toString()) })
            if (goals.isNotEmpty()) addView(Ui.meter(context, goals.count { it.done }, goals.size))
            goals.forEach { g ->
                addView(Ui.checkRow(context, g.title, null, g.done,
                    onToggle = { g.done = !g.done; save() },
                    onLong = { confirmDelete(g.title) { planner.goals.remove(g) } }))
            }
        })

        section(Ui.card(this, "Daily habits", "${planner.habits.count { it.activeOn(today) }} active").apply {
            val field = Ui.input(context, "Habit to do every day, e.g. Gym")
            addView(field)
            addView(Ui.gap(context, 8))
            // Update the buttons in place: a full render() would wipe the habit name being typed.
            lateinit var endBtn: android.widget.Button
            val startBtn = Ui.button(context, "Start ${fmt(habitStart)}", primary = false) {}
            endBtn = Ui.button(context, "End ${fmt(habitEnd)}", primary = false) {
                pickDate(habitEnd, min = habitStart) { habitEnd = it; endBtn.text = "END ${fmt(it)}" }
            }
            startBtn.setOnClickListener {
                pickDate(habitStart) {
                    habitStart = it; startBtn.text = "START ${fmt(it)}"
                    if (habitEnd.isBefore(it)) { habitEnd = it; endBtn.text = "END ${fmt(it)}" }
                }
            }
            addView(LinearLayout(context).apply {
                addView(startBtn, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = Ui.dp(context, 8) })
                addView(endBtn, LinearLayout.LayoutParams(0, -2, 1f))
            })
            addView(Ui.gap(context, 8))
            addView(Ui.button(context, "Add habit") {
                field.text.toString().trim().takeIf { it.isNotEmpty() }?.let {
                    planner.habits += Habit(planner.newId(), it, habitStart, habitEnd)
                    save()
                }
            })
            addView(Ui.gap(context, 8))
            planner.habits.sortedBy { it.start }.forEach { h ->
                val done = h.doneDays.count { h.activeOn(it) }
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, Ui.dp(context, 12), 0, Ui.dp(context, 4))
                    addView(Ui.body(context, h.title))
                    addView(Ui.label(context, "${fmt(h.start)} → ${fmt(h.end)} · $done/${h.totalDays} days" +
                        if (h.end.isBefore(today)) " · finished" else "", Ui.MUTED).apply { textSize = 11f })
                    addView(Ui.meter(context, done, h.totalDays))
                    isLongClickable = true
                    setOnLongClickListener { confirmDelete(h.title) { planner.habits.remove(h) }; true }
                })
            }
        })
        content.addView(Ui.label(this, "Tick habits in TODAY · long-press to delete", Ui.MUTED).apply { textSize = 10f })
    }

    private fun pickDate(initial: LocalDate, min: LocalDate? = null, onPick: (LocalDate) -> Unit) {
        DatePickerDialog(this, android.R.style.Theme_Material_Dialog_Alert,
            { _, y, m, d -> onPick(LocalDate.of(y, m + 1, d)) }, initial.year, initial.monthValue - 1, initial.dayOfMonth
        ).apply {
            min?.let { datePicker.minDate = it.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }
            show()
        }
    }

    // ---------- GUARD ----------

    private fun guard() {
        intro("Shield // status", "Focus")
        val user = Cloud.user(this)
        section(Ui.card(this, "Cloud backup", if (user != null) "■ synced" else "■ off",
            headingColor = if (user != null) Ui.CYAN else Ui.AMBER).apply {
            if (user == null) {
                addView(Ui.body(context, "Sign in with Google to back up your tasks, goals and habits, and get them back on a new phone."))
                addView(Ui.gap(context, 12))
                addView(Ui.button(context, "Sign in with Google") {
                    Cloud.signIn(this@MainActivity) { error ->
                        if (error != null) android.widget.Toast.makeText(this@MainActivity, error, android.widget.Toast.LENGTH_LONG).show()
                        else Cloud.sync(this@MainActivity, planner) { planner = it; render() }
                        render()
                    }
                })
            } else {
                addView(Ui.body(context, "Signed in as ${user.email ?: user.displayName ?: "Google account"}. Every change is backed up."))
                addView(Ui.gap(context, 12))
                addView(Ui.button(context, "Sign out", primary = false) {
                    AlertDialog.Builder(this@MainActivity, android.R.style.Theme_Material_Dialog_Alert)
                        .setTitle("Sign out?")
                        .setMessage("Your data stays on this phone, but new changes won't be backed up until you sign in again.")
                        .setPositiveButton("Sign out") { _, _ -> Cloud.signOut(this@MainActivity); render() }
                        .setNegativeButton("Cancel", null)
                        .show()
                })
            }
        })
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
            val owner = AdminReceiver.isOwner(this@MainActivity)
            status("Absolute lock", owner, "■ locked", "■ off")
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
            if (!owner) {
                addView(Ui.gap(context, 8))
                // Device owner can only be set over adb, and only while no accounts are on the phone.
                addView(Ui.body(context, "For an uninstall lock that can't be switched off in Settings (and no safe mode), " +
                    "remove your accounts from the phone, connect it to a computer with USB debugging on and run:\n\n" +
                    "adb shell dpm set-device-owner $packageName/.AdminReceiver\n\nThen add your accounts back.", Ui.MUTED).apply {
                    textSize = 13f; setTextIsSelectable(true)
                })
            } else if (WatchList.isUnlocked(this@MainActivity)) {
                addView(Ui.gap(context, 8))
                addView(Ui.button(context, "Remove absolute lock", primary = false) {
                    AdminReceiver.release(this@MainActivity); render()
                })
            }
        })
        content.addView(Ui.body(this, "FocusGuard only wakes up inside the apps you tick. It closes Reels, Shorts and " +
            "TikTok when you scroll, and adult content when it shows up. Tick your browsers too.\n\n" +
            "Unticking an app, turning FocusGuard off or uninstalling it makes you stop, wait 5:00 and think first.\n\n" +
            "Super / maximum power saving freezes FocusGuard, so switching it on also needs the 5:00 pause. " +
            "If you use it anyway, add FocusGuard to its allowed apps.",
            Ui.MUTED).apply { textSize = 14f })
        content.addView(Ui.gap(this, 20))

        blockedWords()
        val watched = WatchList.get(this)
        section(Ui.card(this, "Apps to watch", "${apps?.count { it.first in watched } ?: 0} watched").apply {
            val list = apps
            if (list == null) empty(this, "Loading apps…")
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
        runOnUiThread { apps = list; if (tab == GUARD) render() }
    }.start()

    private fun serviceOn() = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        ?.contains("$packageName/") == true

    private fun fmt(d: LocalDate) = d.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)).uppercase()

    companion object {
        private const val TODAY = 0
        private const val MONTH = 1
        private const val GUARD = 2
    }
}

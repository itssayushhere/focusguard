package com.focusguard

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var list: ListView
    private lateinit var battery: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        status = TextView(this).apply {
            textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }
        val info = TextView(this).apply {
            text = "FocusGuard only wakes up inside the apps you tick below. It sends you home when you " +
                "scroll Reels, Shorts or TikTok, or when adult content shows up.\n\nTick your browsers too, " +
                "so the porn blocker works there."
            setTextColor(Color.parseColor("#C8C8D0")); textSize = 15f; gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }
        val open = Button(this).apply {
            text = "Open accessibility settings"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        battery = Button(this).apply {
            text = "Keep running in power saving mode"
            setOnClickListener {
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                } catch (e: ActivityNotFoundException) {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
        }
        val header = TextView(this).apply {
            text = "Apps to watch"; textSize = 18f; setTextColor(Color.WHITE)
            setPadding(0, 32, 0, 8)
        }
        list = ListView(this).apply { choiceMode = ListView.CHOICE_MODE_MULTIPLE }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#101018"))
            setPadding(48, 72, 48, 24)
            addView(status); addView(info); addView(open); addView(battery); addView(header)
            addView(list, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        })
        loadApps()
    }

    private fun loadApps() = Thread {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.packageName to it.loadLabel(packageManager).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        runOnUiThread { showApps(apps) }
    }.start()

    private fun showApps(apps: List<Pair<String, String>>) {
        val watched = WatchList.get(this).toMutableSet()
        list.adapter = object : ArrayAdapter<String>(
            this, android.R.layout.simple_list_item_multiple_choice, apps.map { it.second }
        ) {
            override fun getView(position: Int, convertView: android.view.View?, parent: android.view.ViewGroup) =
                super.getView(position, convertView, parent).also { (it as TextView).setTextColor(Color.WHITE) }
        }
        apps.forEachIndexed { i, (pkg, _) -> list.setItemChecked(i, pkg in watched) }
        list.setOnItemClickListener { _, _, i, _ ->
            val pkg = apps[i].first
            if (list.isItemChecked(i)) watched += pkg else watched -= pkg
            // Keep defaults that aren't installed, so they work if installed later.
            WatchList.set(this, watched)
        }
    }

    override fun onResume() {
        super.onResume()
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.contains("$packageName/") == true
        status.text = if (enabled) "✅ FocusGuard is ON" else "⚠️ FocusGuard is OFF"
        val exempt = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        battery.visibility = if (exempt) android.view.View.GONE else android.view.View.VISIBLE
    }
}

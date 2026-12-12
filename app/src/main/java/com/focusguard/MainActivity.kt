package com.focusguard

import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var list: ListView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        status = TextView(this).apply {
            textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }
        val info = TextView(this).apply {
            text = "FocusGuard only wakes up inside the apps you tick below. It sends you home when you " +
                "scroll Reels, Shorts or TikTok, or when adult content shows up.\n\nTick your browsers too, " +
                "so the porn blocker works there.\n\nUnticking an app, turning FocusGuard off or uninstalling it " +
                "makes you stop, wait 1:30 and think first."
            setTextColor(Color.parseColor("#C8C8D0")); textSize = 15f; gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }
        val open = Button(this).apply {
            text = "Open accessibility settings"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        val admin = Button(this).apply {
            text = "Block uninstalling (device admin)"
            setOnClickListener {
                startActivity(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, AdminReceiver.component(this@MainActivity))
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        // No guard words (Detector.TAMPER_TERMS) here, or the guard would block this screen.
                        "Keeps FocusGuard on your phone through weak moments."))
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
            addView(ImageView(this@MainActivity).apply { setImageResource(R.drawable.ic_logo) },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 220))
            addView(status); addView(info); addView(open); addView(admin); addView(header)
            addView(list, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        })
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
            if (list.isItemChecked(i)) {
                list.setItemChecked(i, false) // ticked only once confirmed
                AlertDialog.Builder(this)
                    .setTitle("Protect yourself from ${apps[i].second}?")
                    .setMessage("Are you sure you want to do this? FocusGuard will step in whenever " +
                        "${apps[i].second} starts stealing your time or pulling you toward things you'll regret.\n\n" +
                        "Every no to a cheap dopamine hit is a yes to the person you want to become. " +
                        "Unticking it later will take 1:30 of waiting and thinking.")
                    .setPositiveButton("Confirm") { _, _ ->
                        list.setItemChecked(i, true)
                        watched += pkg
                        // Keep defaults that aren't installed, so they work if installed later.
                        WatchList.set(this, watched)
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            } else {
                // Unticking goes through the pause screen, which removes the app if you get through it.
                list.setItemChecked(i, true)
                startActivity(Intent(this, BlockActivity::class.java)
                    .putExtra(BlockActivity.EXTRA_REASON, BlockActivity.REASON_UNTICK)
                    .putExtra(BlockActivity.EXTRA_PKG, pkg))
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.contains("$packageName/") == true
        loadApps() // reload ticks: the pause screen may have removed one
        val adminOn = getSystemService(DevicePolicyManager::class.java).isAdminActive(AdminReceiver.component(this))
        status.text = (if (enabled) "✅ FocusGuard is ON" else "⚠️ FocusGuard is OFF") +
            (if (adminOn) "\n🔒 Uninstall blocked" else "\n⚠️ Uninstall not blocked")
    }
}

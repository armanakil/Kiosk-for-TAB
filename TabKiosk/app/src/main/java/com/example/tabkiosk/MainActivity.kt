package com.example.tabkiosk

import android.app.Activity
import android.app.ActivityManager
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Kiosk home screen: shows only the apps the admin selected. Registered as the HOME launcher. */
class MainActivity : Activity() {

    private lateinit var grid: GridView
    private lateinit var banner: TextView
    private var apps: List<AppItem> = emptyList()

    private val adapter = object : BaseAdapter() {
        override fun getCount() = apps.size
        override fun getItem(position: Int) = apps[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val item = apps[position]
            val cell = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(8), dp(8), dp(8), dp(8))
            }
            cell.addView(ImageView(this@MainActivity).apply {
                setImageDrawable(item.icon)
                layoutParams = LinearLayout.LayoutParams(dp(72), dp(72))
            })
            cell.addView(TextView(this@MainActivity).apply {
                text = item.label
                setTextColor(Color.WHITE)
                textSize = 14f
                gravity = Gravity.CENTER
                maxLines = 2
                setPadding(0, dp(6), 0, 0)
            })
            return cell
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        KioskPolicy.apply(this)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        apps = Apps.allowed(this)
        adapter.notifyDataSetChanged()
        enterKioskMode()
        hideStatusBar()
    }

    private fun buildUi() {
        val root = FrameLayout(this).apply { setBackgroundColor(0xFF101820.toInt()) }

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        banner = TextView(this).apply {
            text = "Limited mode: this app is not Device Owner yet (see README). " +
                "Apps are filtered but the tablet is not locked down."
            setTextColor(Color.BLACK)
            setBackgroundColor(0xFFFFC107.toInt())
            setPadding(dp(12), dp(8), dp(12), dp(8))
            visibility = View.GONE
        }
        column.addView(banner)

        grid = GridView(this).apply {
            numColumns = GridView.AUTO_FIT
            columnWidth = dp(120)
            verticalSpacing = dp(16)
            horizontalSpacing = dp(8)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            selector = ColorDrawable(Color.TRANSPARENT)
            adapter = this@MainActivity.adapter
            setOnItemClickListener { _, _, position, _ -> Apps.launch(this@MainActivity, apps[position].pkg) }
        }
        column.addView(
            grid,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(16) }
        )
        root.addView(column)

        val empty = TextView(this).apply {
            text = "No apps assigned.\nTap the gear icon (bottom right) and enter the admin PIN."
            setTextColor(Color.LTGRAY)
            textSize = 18f
            gravity = Gravity.CENTER
        }
        root.addView(empty, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        grid.emptyView = empty

        val gear = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_manage)
            setBackgroundColor(Color.TRANSPARENT)
            alpha = 0.45f
            contentDescription = "Admin"
            setOnClickListener {
                PinGate.require(this@MainActivity) {
                    startActivity(Intent(this@MainActivity, AdminActivity::class.java))
                }
            }
        }
        root.addView(
            gear,
            FrameLayout.LayoutParams(dp(56), dp(56), Gravity.BOTTOM or Gravity.END).apply {
                setMargins(0, 0, dp(16), dp(16))
            }
        )

        setContentView(root)
    }

    /** Starts lock-task mode (needs Device Owner). Also resumes it after the admin used Settings. */
    private fun enterKioskMode() {
        val owner = KioskPolicy.isDeviceOwner(this)
        banner.visibility = if (owner) View.GONE else View.VISIBLE
        if (!owner) return
        val am = getSystemService(ActivityManager::class.java)
        if (am.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_NONE) {
            runCatching { startLockTask() }
        }
    }

    @Suppress("DEPRECATION")
    private fun hideStatusBar() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    // The home screen must not be dismissable with Back.
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
    }
}

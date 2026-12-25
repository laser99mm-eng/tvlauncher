package ru.tvlauncher

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    data class AppInfo(
        val label: String,
        val icon: Drawable?,
        val pkg: String,
        val isGame: Boolean
    )

    private lateinit var tabHome: TextView
    private lateinit var tabApps: TextView
    private lateinit var contentHome: LinearLayout
    private lateinit var contentApps: LinearLayout

    private var apps: List<AppInfo> = emptyList()
    private var games: List<AppInfo> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val all = loadApps()
        apps = all.filterNot { it.isGame }
        games = all.filter { it.isGame }

        tabHome = findViewById(R.id.tabHome)
        tabApps = findViewById(R.id.tabApps)
        contentHome = findViewById(R.id.contentHome)
        contentApps = findViewById(R.id.contentApps)

        tabHome.isSelected = true
        tabApps.isSelected = false
        tabHome.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                tabHome.isSelected = true
                tabApps.isSelected = false
                showHome(true)
            }
        }
        tabApps.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                tabApps.isSelected = true
                tabHome.isSelected = false
                showHome(false)
            }
        }
        tabHome.setOnClickListener { tabHome.requestFocus() }
        tabApps.setOnClickListener { tabApps.requestFocus() }

        val hero = findViewById<CardView>(R.id.heroCard)
        val heroIcon = findViewById<ImageView>(R.id.heroIcon)
        val heroLabel = findViewById<TextView>(R.id.heroLabel)
        val featured = apps.firstOrNull { it.pkg == "ru.tvbrowser" } ?: apps.firstOrNull()
        if (featured == null) {
            hero.visibility = View.GONE
        } else {
            heroIcon.setImageDrawable(featured.icon)
            heroLabel.text = featured.label
            hero.setOnClickListener {
                packageManager.getLaunchIntentForPackage(featured.pkg)?.let { startActivity(it) }
            }
            hero.setOnFocusChangeListener { v, hasFocus ->
                if (hasFocus) {
                    v.animate().scaleX(1.03f).scaleY(1.03f).setDuration(160).start()
                    hero.cardElevation = 20f
                } else {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
                    hero.cardElevation = 0f
                }
            }
        }

        val rowApps = findViewById<RecyclerView>(R.id.rowApps)
        rowApps.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rowApps.adapter = RoundAdapter(apps)
        rowApps.clipChildren = false
        rowApps.clipToPadding = false

        val gamesSection = findViewById<LinearLayout>(R.id.gamesSection)
        if (games.isEmpty()) {
            gamesSection.visibility = View.GONE
        } else {
            gamesSection.visibility = View.VISIBLE
            val rowGames = findViewById<RecyclerView>(R.id.rowGames)
            rowGames.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
            rowGames.adapter = RoundAdapter(games)
            rowGames.clipChildren = false
            rowGames.clipToPadding = false
        }

        val gridApps = findViewById<RecyclerView>(R.id.gridApps)
        gridApps.layoutManager = GridLayoutManager(this, 6)
        gridApps.adapter = RoundAdapter(apps + games)
        gridApps.clipChildren = false
        gridApps.clipToPadding = false

        findViewById<View>(R.id.btnSearch).setOnClickListener {
            try {
                startActivity(Intent("android.search.action.GLOBAL_SEARCH"))
            } catch (e: Exception) {
                Toast.makeText(this, "Поиск недоступен", Toast.LENGTH_SHORT).show()
            }
        }
        findViewById<View>(R.id.btnSettings).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (e: Exception) {
                Toast.makeText(this, "Настройки недоступны", Toast.LENGTH_SHORT).show()
            }
        }

        hero.post { hero.requestFocus() }
    }

    private fun showHome(home: Boolean) {
        contentHome.visibility = if (home) View.VISIBLE else View.GONE
        contentApps.visibility = if (home) View.GONE else View.VISIBLE
        if (home) {
            val hero = findViewById<CardView>(R.id.heroCard)
            hero.post { hero.requestFocus() }
        } else {
            val grid = findViewById<RecyclerView>(R.id.gridApps)
            grid.post {
                val holder = grid.findViewHolderForAdapterPosition(0)
                holder?.itemView?.requestFocus()
            }
        }
    }

    private fun loadApps(): List<AppInfo> {
        val pm = packageManager
        val merged = LinkedHashMap<String, AppInfo>()

        val tvIntent = Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.LEANBACK_LAUNCHER")
        for (info in pm.queryIntentActivities(tvIntent, 0)) {
            put(pm, info, merged)
        }
        val normalIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        for (info in pm.queryIntentActivities(normalIntent, 0)) {
            put(pm, info, merged)
        }

        val own = packageName
        return merged.values
            .filter { it.pkg != own }
            .sortedBy { it.label.lowercase() }
    }

    private fun put(pm: PackageManager, info: ResolveInfo, target: LinkedHashMap<String, AppInfo>) {
        val pkg = info.activityInfo?.packageName ?: return
        if (target.containsKey(pkg)) return
        val label = try {
            info.loadLabel(pm)?.toString() ?: pkg
        } catch (e: Exception) {
            pkg
        }
        val ai = info.activityInfo?.applicationInfo
        val isGame = Build.VERSION.SDK_INT >= 26 && ai != null &&
                ai.category == ApplicationInfo.CATEGORY_GAME
        target[pkg] = AppInfo(label, info.loadIcon(pm), pkg, isGame)
    }

    private inner class RoundAdapter(private val items: List<AppInfo>) :
        RecyclerView.Adapter<RoundAdapter.Holder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_round, parent, false)
            return Holder(view)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val app = items[position]
            holder.icon.setImageDrawable(app.icon)
            holder.label.text = app.label

            holder.itemView.setOnClickListener {
                packageManager.getLaunchIntentForPackage(app.pkg)?.let { startActivity(it) }
            }

            holder.itemView.setOnFocusChangeListener { view, hasFocus ->
                if (hasFocus) {
                    view.animate().scaleX(1.15f).scaleY(1.15f).setDuration(150).start()
                } else {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(150).start()
                }
            }
        }

        inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val icon: ImageView = view.findViewById(R.id.appIcon)
            val label: TextView = view.findViewById(R.id.appLabel)
        }
    }
}

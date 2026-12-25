package com.nothing.launcher.drawer

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.nothing.launcher.R
import com.nothing.launcher.data.LauncherSettings
import com.nothing.launcher.icon.IconEngine
import com.nothing.launcher.model.AppEntry
import com.nothing.launcher.ui.AnimationController
import com.nothing.launcher.ui.DotIconView
import com.nothing.launcher.ui.ThemeManager
import com.nothing.launcher.util.AppLauncher
import com.nothing.launcher.util.AppSearch

/** Real installed-app drawer with literal instant search and package-change updates. */
class AppDrawerFragment : Fragment() {
    interface Host {
        fun drawerApps(): List<AppEntry>
        fun drawerSettings(): LauncherSettings
        fun drawerIconEngine(): IconEngine
        fun closeDrawer()
        fun launchFromDrawer(app: AppEntry)
        fun hideFromDrawer(entry: AppEntry)
    }

    private var host: Host? = null
    private var recycler: RecyclerView? = null
    private var search: EditText? = null
    private var clear: Button? = null
    private var empty: TextView? = null
    private var adapter: AppAdapter? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        host = context as? Host
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_app_drawer, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        recycler = view.findViewById(R.id.drawerRecycler)
        search = view.findViewById(R.id.searchInput)
        clear = view.findViewById(R.id.searchClear)
        empty = view.findViewById(R.id.noAppsText)
        val settings = host?.drawerSettings() ?: LauncherSettings()
        recycler?.layoutManager = GridLayoutManager(requireContext(), settings.drawerColumns)
        recycler?.setHasFixedSize(true)
        recycler?.setItemViewCacheSize(24)
        adapter = AppAdapter()
        recycler?.adapter = adapter
        search?.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { filter() }
            override fun afterTextChanged(s: Editable?) {}
        })
        search?.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) { filter(); true } else false
        }
        clear?.setOnClickListener { search?.setText(""); search?.requestFocus() }
        view.findViewById<View>(R.id.drawerClose)?.setOnClickListener {
            host?.closeDrawer()
        }
        applyTheme()
        filter()
        val animation = AnimationController(requireContext()).apply { speed = settings.animationSpeed }
        animation.entrance(search ?: view)
    }

    override fun onResume() {
        super.onResume()
        applyTheme()
        filter()
    }

    override fun onDetach() {
        host = null
        super.onDetach()
    }

    override fun onDestroyView() {
        recycler?.adapter = null
        recycler = null; search = null; clear = null; empty = null; adapter = null
        super.onDestroyView()
    }

    fun animateSearch() {
        val input = search ?: return
        val settings = host?.drawerSettings() ?: LauncherSettings()
        AnimationController(requireContext()).apply { speed = settings.animationSpeed }.entrance(input)
    }

    fun submit() {
        if (view == null) return
        val settings = host?.drawerSettings() ?: return
        (recycler?.layoutManager as? GridLayoutManager)?.spanCount = settings.drawerColumns
        applyTheme()
        filter()
    }

    private fun applyTheme() {
        val settings = host?.drawerSettings() ?: return
        val view = view ?: return
        val foreground = if (settings.darkTheme) Color.WHITE else Color.BLACK
        val secondary = if (settings.darkTheme) Color.rgb(158, 158, 158) else Color.rgb(80, 80, 80)
        view.setBackgroundColor(if (settings.darkTheme) Color.BLACK else Color.WHITE)
        view.findViewById<View>(R.id.searchBox)?.background = GradientDrawable().apply {
            cornerRadius = 22 * resources.displayMetrics.density
            setColor(if (settings.darkTheme) Color.rgb(34, 34, 34) else Color.rgb(242, 242, 242))
            setStroke(resources.displayMetrics.density.toInt().coerceAtLeast(1),
                if (settings.darkTheme) Color.rgb(74, 74, 74) else Color.rgb(208, 208, 208))
        }
        val typeface = ThemeManager.typeface(requireContext(), settings)
        view.findViewById<TextView>(R.id.drawerTitle)?.apply {
            setTextColor(foreground)
            this.typeface = typeface
        }
        view.findViewById<TextView>(R.id.drawerSubtitle)?.apply {
            setTextColor(secondary)
            this.typeface = typeface
        }
        view.findViewById<TextView>(R.id.drawerClose)?.setTextColor(foreground)
        search?.setTextColor(foreground)
        search?.setHintTextColor(secondary)
        search?.typeface = typeface
        clear?.setTextColor(secondary)
        empty?.setTextColor(secondary)
        empty?.typeface = typeface
        adapter?.notifyDataSetChanged()
    }

    private fun filter() {
        val h = host ?: return
        val settings = h.drawerSettings()
        val query = search?.text?.toString() ?: ""
        clear?.visibility = if (query.isEmpty()) View.GONE else View.VISIBLE
        var result = AppSearch.filter(h.drawerApps(), query, settings.hiddenPackages)
        if (!settings.drawerSort) result = result.sortedBy { it.packageName.lowercase() }
        adapter?.submitList(result)
        empty?.visibility = if (result.isEmpty()) View.VISIBLE else View.GONE
        recycler?.visibility = if (result.isEmpty()) View.GONE else View.VISIBLE
    }

    private inner class AppAdapter : ListAdapter<AppEntry, AppHolder>(Diff) {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppHolder {
            return AppHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false))
        }

        override fun onBindViewHolder(holder: AppHolder, position: Int) {
            val app = getItem(position)
            val settings = host?.drawerSettings() ?: LauncherSettings()
            val icon = holder.itemView.findViewById<DotIconView>(R.id.appIcon)
            val label = holder.itemView.findViewById<TextView>(R.id.appLabel)
            val drawerPadding = (40 * resources.displayMetrics.density).toInt()
            val columnWidth = (resources.displayMetrics.widthPixels - drawerPadding) /
                settings.drawerColumns.coerceAtLeast(1)
            val requestedSize = (settings.iconSizeDp * resources.displayMetrics.density).toInt()
            val iconSize = requestedSize.coerceAtMost((columnWidth - (16 * resources.displayMetrics.density).toInt())
                .coerceAtLeast((32 * resources.displayMetrics.density).toInt()))
            icon.bind(app, host?.drawerIconEngine() ?: return, iconSize, settings.darkTheme)
            label.text = app.label
            label.setTextColor(if (settings.darkTheme) Color.WHITE else Color.BLACK)
            label.typeface = ThemeManager.typeface(requireContext(), settings)
            holder.itemView.setOnClickListener { host?.launchFromDrawer(app) }
            holder.itemView.setOnLongClickListener {
                showAppActions(app)
                true
            }
        }

        private fun showAppActions(app: AppEntry) {
            val context = context ?: return
            AlertDialog.Builder(context)
                .setTitle(app.label)
                .setItems(arrayOf("App info", "Uninstall", "Hide from drawer", "Cancel")) { dialog, which ->
                    when (which) {
                        0 -> AppLauncher.appInfo(context, app.packageName)
                        1 -> AppLauncher.uninstall(context, app.packageName)
                        2 -> host?.hideFromDrawer(app)
                    }
                    dialog.dismiss()
                }
                .show()
        }
    }

    private inner class AppHolder(view: View) : RecyclerView.ViewHolder(view)

    companion object {
        private val Diff = object : DiffUtil.ItemCallback<AppEntry>() {
            override fun areItemsTheSame(oldItem: AppEntry, newItem: AppEntry): Boolean = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: AppEntry, newItem: AppEntry): Boolean = oldItem == newItem
        }
    }
}

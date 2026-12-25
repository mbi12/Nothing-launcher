package com.nothing.launcher.home

import android.app.AlertDialog
import android.content.ClipData
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import android.view.DragEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.nothing.launcher.R
import com.nothing.launcher.data.AppDiscoveryManager
import com.nothing.launcher.data.LauncherSettings
import com.nothing.launcher.data.LayoutStore
import com.nothing.launcher.icon.IconEngine
import com.nothing.launcher.model.AppEntry
import com.nothing.launcher.model.HomePage
import com.nothing.launcher.model.LauncherLayout
import com.nothing.launcher.model.Shortcut
import com.nothing.launcher.model.WidgetPlacement
import com.nothing.launcher.model.WidgetType
import com.nothing.launcher.ui.AnimationController
import com.nothing.launcher.ui.DotIconView
import com.nothing.launcher.ui.ThemeManager
import com.nothing.launcher.widget.NothingWidgetView
import com.nothing.launcher.widget.WeatherRepository
import com.nothing.launcher.widget.WidgetViewFactory
import java.util.UUID

/** Coordinates pages, shortcuts, dock, editing, drag/drop and widget placement. */
class HomeScreenManager(
    private val activity: AppCompatActivity,
    private val pager: ViewPager2,
    private val indicator: LinearLayout,
    private val dock: RecyclerView,
    private val trashZone: View,
    private val layoutStore: LayoutStore,
    private val discovery: AppDiscoveryManager,
    private val iconEngine: IconEngine,
    private val weather: WeatherRepository,
    private val animation: AnimationController,
    private val actions: HomeActions
) {
    class HomeActions(
        val launch: (AppEntry) -> Unit,
        val pickApp: (String, (AppEntry) -> Unit) -> Unit,
        val pickWidget: (Int) -> Unit,
        val widgetOptions: (Int, WidgetPlacement) -> Unit,
        val systemWidgetView: (WidgetPlacement) -> View?,
        val removeSystemWidget: (Int) -> Unit,
        val editModeChanged: (Boolean) -> Unit,
        val widgetAction: (String) -> Unit,
        val message: (String) -> Unit
    )

    private data class DragState(val page: Int, val slot: Int, val component: String)

    var settings: LauncherSettings = LauncherSettings()
        private set
    var apps: List<AppEntry> = emptyList()
        private set
    var editing: Boolean = false
        private set

    private val pageAdapter = PageAdapter()
    private val dockAdapter = DockAdapter()
    private val pool = RecyclerView.RecycledViewPool()
    private var lastEdgeTime = 0L
    private val animatedWidgets = mutableSetOf<String>()

    private val layoutListener: (LauncherLayout) -> Unit = { submitLayout(it) }
    private val pageCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) { updateIndicator(position) }
    }

    init {
        pager.adapter = pageAdapter
        pager.offscreenPageLimit = 1
        pager.registerOnPageChangeCallback(pageCallback)
        dock.layoutManager = LinearLayoutManager(activity, LinearLayoutManager.HORIZONTAL, false)
        dock.adapter = dockAdapter
        dock.isNestedScrollingEnabled = false
        layoutStore.addListener(layoutListener)
        trashZone.setOnDragListener { _, event ->
            if (event.action == DragEvent.ACTION_DROP) {
                val state = event.localState as? DragState
                if (state != null) removeShortcut(state.page, state.slot)
                true
            } else event.action == DragEvent.ACTION_DRAG_STARTED || event.action == DragEvent.ACTION_DRAG_ENTERED ||
                event.action == DragEvent.ACTION_DRAG_LOCATION || event.action == DragEvent.ACTION_DRAG_EXITED || event.action == DragEvent.ACTION_DRAG_ENDED
        }
        submitLayout(layoutStore.value)
    }

    fun submit(apps: List<AppEntry>, settings: LauncherSettings) {
        val old = this.settings
        this.apps = apps
        this.settings = settings
        animation.speed = settings.animationSpeed
        val capacity = settings.homeColumns * settings.homeRows
        val invalidSlots = layoutStore.value.pages.any { page ->
            page.shortcuts.any { it.slot !in 0 until capacity } ||
                page.shortcuts.map { it.slot }.distinct().size != page.shortcuts.size
        }
        val dockMismatch = layoutStore.value.dock.size != settings.dockCount
        if (!layoutStore.value.initialized) {
            ensureDefaults()
        } else if (old.homeColumns != settings.homeColumns || old.homeRows != settings.homeRows ||
            old.dockCount != settings.dockCount || invalidSlots || dockMismatch) {
            layoutStore.update { layout ->
                reflow(layout, settings.homeColumns, settings.homeRows)
                while (layout.dock.size < settings.dockCount) layout.dock.add(null)
                while (layout.dock.size > settings.dockCount) layout.dock.removeAt(layout.dock.lastIndex)
            }
        }
        pageAdapter.submit(layoutStore.value, settings)
        dockAdapter.submit(layoutStore.value, settings)
        updateIndicator(pager.currentItem)
    }

    fun reconcile() {
        layoutStore.update { layout ->
            layout.pages.forEach { page ->
                page.shortcuts.removeAll { discovery.find(it.component) == null }
            }
            for (i in layout.dock.indices) {
                val component = layout.dock[i]
                if (component != null && !discovery.isInstalled(component)) layout.dock[i] = null
            }
        }
    }

    private fun ensureDefaults() {
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
            Intent(Settings.ACTION_SETTINGS)
        )
        // These are resolved system/user activities, never hardcoded package launches.
        val resolved = intents.map { discovery.resolveIntent(it)?.id }
        val used = mutableSetOf<String>()
        val dockDefaults = resolved.map { id ->
            val chosen = if (id != null && id !in used) id
            else apps.firstOrNull { it.id !in used }?.id
            if (chosen != null) used.add(chosen)
            chosen
        }.toMutableList()
        while (dockDefaults.size < settings.dockCount) dockDefaults.add(null)
        while (dockDefaults.size > settings.dockCount) dockDefaults.removeAt(dockDefaults.lastIndex)
        val shortcuts = apps.filter { it.id !in used }.take(settings.homeColumns * settings.homeRows)
            .mapIndexed { index, app -> Shortcut(app.id, index) }.toMutableList()
        layoutStore.update { layout ->
            layout.initialized = true
            layout.dock = dockDefaults
            layout.pages = mutableListOf(HomePage(shortcuts = shortcuts))
        }
    }

    private fun reflow(layout: LauncherLayout, columns: Int, rows: Int) {
        val capacity = columns.coerceIn(3, 6) * rows.coerceIn(3, 6)
        var pending = mutableListOf<Shortcut>()
        layout.pages.forEach { page ->
            val all = (page.shortcuts.sortedBy { it.slot } + pending).toMutableList()
            pending = mutableListOf()
            val assigned = mutableListOf<Shortcut>()
            all.forEachIndexed { index, shortcut ->
                if (index < capacity) assigned.add(shortcut.copy(slot = index)) else pending.add(shortcut)
            }
            page.shortcuts.clear(); page.shortcuts.addAll(assigned)
        }
        while (pending.isNotEmpty()) {
            val page = HomePage()
            val take = pending.take(capacity)
            page.shortcuts.addAll(take.mapIndexed { index, shortcut -> shortcut.copy(slot = index) })
            pending = pending.drop(take.size).toMutableList()
            layout.pages.add(page)
        }
    }

    private fun submitLayout(layout: LauncherLayout) {
        pageAdapter.submit(layout, settings)
        dockAdapter.submit(layout, settings)
        if (pager.currentItem >= layout.pages.size) pager.setCurrentItem(layout.pages.lastIndex, false)
        updateIndicator(pager.currentItem.coerceAtMost(layout.pages.lastIndex))
    }

    fun setEditing(value: Boolean) {
        if (editing == value) return
        editing = value
        pager.isUserInputEnabled = !value
        pageAdapter.notifyDataSetChanged()
        dockAdapter.notifyDataSetChanged()
        actions.editModeChanged(value)
    }

    fun toggleEditing() = setEditing(!editing)
    fun currentPage(): Int = pager.currentItem.coerceIn(0, layoutStore.value.pages.lastIndex)

    fun addPage() {
        if (layoutStore.value.pages.size >= 12) { actions.message("Maximum 12 pages"); return }
        layoutStore.update { it.pages.add(HomePage()) }
        pager.setCurrentItem(layoutStore.value.pages.lastIndex, true)
    }

    fun removeCurrentPage() {
        if (layoutStore.value.pages.size <= 1) { actions.message("Keep at least one home page"); return }
        val index = currentPage()
        layoutStore.value.pages[index].widgets.forEach { widget ->
            widget.appWidgetId?.let(actions.removeSystemWidget)
        }
        layoutStore.update { it.pages.removeAt(index) }
        pager.setCurrentItem(index.coerceAtMost(layoutStore.value.pages.lastIndex), false)
    }

    fun moveCurrentPage(direction: Int) {
        val from = currentPage()
        val to = from + direction
        if (to !in layoutStore.value.pages.indices) return
        layoutStore.update { layout ->
            val page = layout.pages.removeAt(from)
            layout.pages.add(to, page)
        }
        pager.setCurrentItem(to, false)
    }

    fun addShortcut(app: AppEntry) {
        val page = currentPage()
        val capacity = settings.homeColumns * settings.homeRows
        val used = layoutStore.value.pages[page].shortcuts.map { it.slot }.toSet()
        val slot = (0 until capacity).firstOrNull { it !in used }
        if (slot == null) { actions.message("This page is full — add another page"); return }
        addShortcutAt(page, slot, app.id)
    }

    fun addShortcutAt(page: Int, slot: Int, component: String) {
        if (page !in layoutStore.value.pages.indices) return
        layoutStore.update { layout ->
            val target = layout.pages[page]
            val existing = target.shortcuts.firstOrNull { it.slot == slot }
            val previous = layout.pages.flatMap { it.shortcuts }.firstOrNull { it.component == component }
            if (previous != null) {
                val oldPage = layout.pages.first { it.shortcuts.contains(previous) }
                oldPage.shortcuts.remove(previous)
                if (existing != null && existing.component != component) {
                    oldPage.shortcuts.add(existing.copy(slot = previous.slot))
                    target.shortcuts.remove(existing)
                }
            } else if (existing != null) target.shortcuts.remove(existing)
            target.shortcuts.removeAll { it.slot == slot }
            target.shortcuts.add(Shortcut(component, slot))
        }
    }

    fun removeShortcut(page: Int, slot: Int) {
        layoutStore.update { layout ->
            layout.pages.getOrNull(page)?.shortcuts?.removeAll { it.slot == slot }
        }
    }

    private fun moveShortcut(sourcePage: Int, sourceSlot: Int, targetPage: Int, targetSlot: Int) {
        if (sourcePage == targetPage && sourceSlot == targetSlot) return
        layoutStore.update { layout ->
            val source = layout.pages.getOrNull(sourcePage) ?: return@update
            val target = layout.pages.getOrNull(targetPage) ?: return@update
            val moving = source.shortcuts.firstOrNull { it.slot == sourceSlot } ?: return@update
            val occupant = target.shortcuts.firstOrNull { it.slot == targetSlot }
            source.shortcuts.remove(moving)
            if (occupant != null) {
                target.shortcuts.remove(occupant)
                source.shortcuts.add(occupant.copy(slot = sourceSlot))
            }
            target.shortcuts.removeAll { it.slot == targetSlot }
            target.shortcuts.add(moving.copy(slot = targetSlot))
        }
    }

    fun setDockSlot(slot: Int, app: AppEntry) {
        layoutStore.update { layout ->
            while (layout.dock.size <= slot) layout.dock.add(null)
            val old = layout.dock.indexOf(app.id)
            if (old >= 0 && old != slot) layout.dock[old] = layout.dock[slot]
            layout.dock[slot] = app.id
        }
    }

    fun addWidget(page: Int, placement: WidgetPlacement) {
        layoutStore.update { layout -> layout.pages.getOrNull(page)?.widgets?.add(placement) }
    }

    fun removeWidget(page: Int, placement: WidgetPlacement) {
        placement.appWidgetId?.let(actions.removeSystemWidget)
        layoutStore.update { layout -> layout.pages.getOrNull(page)?.widgets?.removeAll { it.id == placement.id } }
    }

    fun resizeWidget(page: Int, placement: WidgetPlacement) {
        layoutStore.update { layout ->
            layout.pages.getOrNull(page)?.widgets?.firstOrNull { it.id == placement.id }?.let { old ->
                val index = layout.pages[page].widgets.indexOf(old)
                layout.pages[page].widgets[index] = old.copy(span = if (old.span == 1) 2 else 1)
            }
        }
    }

    fun refreshWidgets() { pageAdapter.notifyDataSetChanged() }

    fun destroy() {
        layoutStore.removeListener(layoutListener)
        pager.unregisterOnPageChangeCallback(pageCallback)
    }

    private fun updateIndicator(selected: Int) {
        indicator.removeAllViews()
        val pages = layoutStore.value.pages
        val foreground = if (settings.darkTheme) Color.WHITE else Color.BLACK
        val secondary = if (settings.darkTheme) Color.rgb(110, 110, 110) else Color.rgb(160, 160, 160)
        pages.indices.forEach { index ->
            val dot = View(activity).apply {
                val size = dp(7)
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    setMargins(dp(5), 0, dp(5), 0)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (index == selected) setColor(foreground)
                    else {
                        setColor(Color.TRANSPARENT)
                        setStroke(dp(1), secondary)
                    }
                }
                contentDescription = "Page ${index + 1}"
            }
            indicator.addView(dot)
        }
    }

    private fun dp(value: Int): Int = (value * activity.resources.displayMetrics.density).toInt()

    private inner class PageAdapter : RecyclerView.Adapter<PageHolder>() {
        private var layout: LauncherLayout = LauncherLayout()
        private var currentSettings: LauncherSettings = LauncherSettings()
        fun submit(value: LauncherLayout, settings: LauncherSettings) {
            layout = value; currentSettings = settings; notifyDataSetChanged()
        }
        override fun getItemCount(): Int = layout.pages.size
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.fragment_home_page, parent, false)
            view.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            return PageHolder(view)
        }
        override fun onBindViewHolder(holder: PageHolder, position: Int) {
            holder.bind(layout.pages[position], position, currentSettings)
        }
    }

    private inner class PageHolder(view: View) : RecyclerView.ViewHolder(view) {
        val grid: RecyclerView = view.findViewById(R.id.homeGrid)
        val widgets: LinearLayout = view.findViewById(R.id.widgetContainer)
        fun bind(page: HomePage, pageIndex: Int, settings: LauncherSettings) {
            grid.layoutManager = GridLayoutManager(activity, settings.homeColumns)
            grid.setRecycledViewPool(pool)
            grid.adapter = GridAdapter(page, pageIndex, settings)
            attachPageDrag(itemView, grid, pageIndex)
            widgets.removeAllViews()
            page.widgets.forEach { placement ->
                val view = if (placement.type == WidgetType.SYSTEM.id) actions.systemWidgetView(placement)
                else WidgetViewFactory.create(activity, placement, settings, weather, widgetActions)
                if (view != null) {
                    val width = if (placement.span == 2) dp(300) else dp(156)
                    val params = LinearLayout.LayoutParams(width, LinearLayout.LayoutParams.WRAP_CONTENT)
                    params.setMargins(dp(4), dp(4), dp(4), dp(4))
                    view.layoutParams = params
                    if (view is NothingWidgetView) {
                        view.editMode = editing
                        view.onEditClick = { actions.widgetOptions(pageIndex, placement) }
                    } else {
                        view.setOnLongClickListener {
                            if (!editing) setEditing(true) else actions.widgetOptions(pageIndex, placement)
                            true
                        }
                        if (editing) view.setOnClickListener { actions.widgetOptions(pageIndex, placement) }
                    }
                    widgets.addView(view)
                    if (animatedWidgets.add(placement.id)) animation.entrance(view)
                }
            }
        }
    }

    private val widgetActions = object : NothingWidgetView.Actions {
        override fun weatherPermission() = actions.widgetAction("weather")
        override fun usageAccess() = actions.widgetAction("usage")
        override fun notificationAccess() = actions.widgetAction("notifications")
    }

    private inner class GridAdapter(
        private val page: HomePage,
        private val pageIndex: Int,
        private val settings: LauncherSettings
    ) : RecyclerView.Adapter<GridHolder>() {
        private val capacity = settings.homeColumns * settings.homeRows
        private val items: List<Shortcut?> = List(capacity) { slot -> page.shortcuts.firstOrNull { it.slot == slot } }
        override fun getItemCount(): Int = capacity
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GridHolder {
            return GridHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_home_app, parent, false))
        }
        override fun onBindViewHolder(holder: GridHolder, position: Int) {
            val shortcut = items[position]
            val app = shortcut?.let { discovery.find(it.component) }
            val icon = holder.itemView.findViewById<DotIconView>(R.id.appIcon)
            val label = holder.itemView.findViewById<TextView>(R.id.appLabel)
            val columnWidth = activity.resources.displayMetrics.widthPixels / settings.homeColumns.coerceAtLeast(1)
            val size = dp(settings.iconSizeDp).coerceAtMost((columnWidth - dp(16)).coerceAtLeast(dp(32)))
            val foreground = if (settings.darkTheme) Color.WHITE else Color.BLACK
            label.setTextColor(foreground)
            label.typeface = ThemeManager.typeface(activity, settings)
            holder.itemView.background = if (editing) activity.getDrawable(if (settings.darkTheme) R.drawable.bg_card else R.drawable.bg_card_light) else null
            if (shortcut == null) {
                icon.showEmpty(size)
                label.text = if (editing) "+" else ""
                holder.itemView.contentDescription = if (editing) "Add shortcut" else null
            } else if (app == null) {
                icon.showEmpty(size)
                label.text = "UNAVAILABLE"
                holder.itemView.contentDescription = "Unavailable shortcut"
            } else {
                icon.bind(app, iconEngine, size, settings.darkTheme)
                label.text = app.label
                holder.itemView.contentDescription = app.label
            }
            holder.itemView.setOnClickListener {
                if (editing) {
                    actions.pickApp(if (shortcut == null) "Add shortcut" else "Replace shortcut") { selected ->
                        addShortcutAt(pageIndex, position, selected.id)
                    }
                } else if (app != null) actions.launch(app)
            }
            holder.itemView.setOnLongClickListener {
                if (!editing) { setEditing(true); true }
                else if (shortcut != null) {
                    val state = DragState(pageIndex, position, shortcut.component)
                    animation.spring(icon)
                    val shadow = View.DragShadowBuilder(icon)
                    holder.itemView.startDragAndDrop(ClipData.newPlainText("shortcut", shortcut.component), shadow, state, 0)
                    true
                } else false
            }
            attachItemDrag(holder.itemView, pageIndex, position)
            animation.press(icon)
        }
    }

    private inner class GridHolder(view: View) : RecyclerView.ViewHolder(view)

    private inner class DockAdapter : RecyclerView.Adapter<DockHolder>() {
        private var components: List<String?> = emptyList()
        private var currentSettings: LauncherSettings = LauncherSettings()
        fun submit(layout: LauncherLayout, settings: LauncherSettings) {
            currentSettings = settings
            components = layout.dock.take(settings.dockCount)
            notifyDataSetChanged()
        }
        override fun getItemCount(): Int = components.size
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DockHolder {
            return DockHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_dock_app, parent, false))
        }
        override fun onBindViewHolder(holder: DockHolder, position: Int) {
            val component = components[position]
            val app = component?.let(discovery::find)
            val icon = holder.itemView.findViewById<DotIconView>(R.id.appIcon)
            val label = holder.itemView.findViewById<TextView>(R.id.appLabel)
            val dockColumnWidth = (if (dock.width > 0) dock.width else activity.resources.displayMetrics.widthPixels) /
                components.size.coerceAtLeast(1)
            val size = dp((currentSettings.iconSizeDp - 8).coerceAtLeast(36))
                .coerceAtMost((dockColumnWidth - dp(12)).coerceAtLeast(dp(28)))
            label.setTextColor(if (currentSettings.darkTheme) Color.WHITE else Color.BLACK)
            label.typeface = ThemeManager.typeface(activity, currentSettings)
            label.visibility = if (currentSettings.dockLabels) View.VISIBLE else View.GONE
            holder.itemView.layoutParams = RecyclerView.LayoutParams(
                (if (dock.width > 0) dock.width else activity.resources.displayMetrics.widthPixels) / components.size.coerceAtLeast(1),
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            if (app != null) {
                icon.bind(app, iconEngine, size, currentSettings.darkTheme)
                label.text = app.label
                holder.itemView.contentDescription = app.label
            } else {
                icon.showEmpty(size)
                label.text = if (editing) "+" else ""
                holder.itemView.contentDescription = if (editing) "Choose dock app" else null
            }
            holder.itemView.setOnClickListener {
                if (editing || app == null) actions.pickApp("Choose dock app") { selected -> setDockSlot(position, selected) }
                else actions.launch(app)
            }
            holder.itemView.setOnLongClickListener {
                if (!editing) setEditing(true)
                else actions.pickApp("Choose dock app") { selected -> setDockSlot(position, selected) }
                true
            }
            animation.press(icon)
        }
    }

    private inner class DockHolder(view: View) : RecyclerView.ViewHolder(view)

    private fun attachItemDrag(view: View, page: Int, slot: Int) {
        view.setOnDragListener { _, event ->
            when (event.action) {
                DragEvent.ACTION_DROP -> {
                    val state = event.localState as? DragState
                    if (state != null) moveShortcut(state.page, state.slot, page, slot)
                    true
                }
                DragEvent.ACTION_DRAG_STARTED, DragEvent.ACTION_DRAG_ENTERED,
                DragEvent.ACTION_DRAG_LOCATION, DragEvent.ACTION_DRAG_EXITED, DragEvent.ACTION_DRAG_ENDED -> true
                else -> false
            }
        }
    }

    private fun attachPageDrag(view: View, grid: RecyclerView, page: Int) {
        view.setOnDragListener { _, event ->
            when (event.action) {
                DragEvent.ACTION_DRAG_LOCATION -> {
                    val now = System.currentTimeMillis()
                    if (now - lastEdgeTime > 650L) {
                        val edge = dp(56)
                        when {
                            event.x < edge && page > 0 -> {
                                lastEdgeTime = now; pager.setCurrentItem(page - 1, false)
                            }
                            event.x > view.width - edge && page < layoutStore.value.pages.lastIndex -> {
                                lastEdgeTime = now; pager.setCurrentItem(page + 1, false)
                            }
                        }
                    }
                    true
                }
                DragEvent.ACTION_DROP -> {
                    val state = event.localState as? DragState
                    if (state != null) {
                        val child = grid.findChildViewUnder(event.x - grid.left, event.y - grid.top)
                        val slot = if (child != null) grid.getChildAdapterPosition(child) else grid.adapter?.getItemCount()?.minus(1) ?: 0
                        if (slot >= 0) moveShortcut(state.page, state.slot, page, slot)
                    }
                    true
                }
                DragEvent.ACTION_DRAG_STARTED, DragEvent.ACTION_DRAG_ENTERED,
                DragEvent.ACTION_DRAG_EXITED, DragEvent.ACTION_DRAG_ENDED -> true
                else -> false
            }
        }
    }
}

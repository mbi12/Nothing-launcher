package com.nothing.launcher.home

import android.content.ClipData
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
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
import com.nothing.launcher.model.LayoutJson
import com.nothing.launcher.model.Shortcut
import com.nothing.launcher.model.WidgetPlacement
import com.nothing.launcher.model.WidgetType
import com.nothing.launcher.ui.AnimationController
import com.nothing.launcher.ui.DotIconView
import com.nothing.launcher.ui.ThemeManager
import com.nothing.launcher.util.GridMath
import com.nothing.launcher.widget.NothingWidgetView
import com.nothing.launcher.widget.WeatherRepository
import com.nothing.launcher.widget.WidgetViewFactory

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
    private val dockLayoutListener = View.OnLayoutChangeListener {
        _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
        if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
            // RecyclerView cannot be notified synchronously while it is computing layout.
            dock.post { dockAdapter.notifyDataSetChanged() }
        }
    }

    init {
        pager.adapter = pageAdapter
        pager.offscreenPageLimit = 1
        pager.registerOnPageChangeCallback(pageCallback)
        dock.layoutManager = LinearLayoutManager(activity, LinearLayoutManager.HORIZONTAL, false)
        dock.adapter = dockAdapter
        dock.isNestedScrollingEnabled = false
        dock.addOnLayoutChangeListener(dockLayoutListener)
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
            if (!ensureDefaults()) actions.message("Home layout is not available yet")
        } else if (old.homeColumns != settings.homeColumns || old.homeRows != settings.homeRows ||
            old.dockCount != settings.dockCount || invalidSlots || dockMismatch) {
            val saved = layoutStore.update { layout ->
                reflow(layout, settings.homeColumns, settings.homeRows)
                while (layout.dock.size < settings.dockCount) layout.dock.add(null)
                while (layout.dock.size > settings.dockCount) layout.dock.removeAt(layout.dock.lastIndex)
            }
            if (!saved) actions.message("Could not save the home layout")
        }
        pageAdapter.submit(layoutStore.value, settings)
        dockAdapter.submit(layoutStore.value, settings)
        updateIndicator(pager.currentItem)
    }

    fun reconcile(): Boolean = layoutStore.update { layout ->
        layout.pages.forEach { page ->
            page.shortcuts.removeAll { discovery.isDefinitelyUninstalled(it.component) }
        }
        for (i in layout.dock.indices) {
            val component = layout.dock[i]
            if (component != null && discovery.isDefinitelyUninstalled(component)) layout.dock[i] = null
        }
    }

    private fun ensureDefaults(): Boolean {
        // These are resolved system/user activities, never hardcoded package launches.
        val resolved = AppDiscoveryManager.defaultDockIntents().map { discovery.resolveIntent(it)?.id }
        if (apps.isEmpty() && resolved.all { it == null }) return false
        val used = mutableSetOf<String>()
        val dockDefaults = resolved.map { id ->
            val chosen = if (id != null && id !in used) id
            else apps.firstOrNull { it.id !in used }?.id
            if (chosen != null) used.add(chosen)
            chosen
        }.toMutableList()
        while (dockDefaults.size < settings.dockCount) dockDefaults.add(null)
        while (dockDefaults.size > settings.dockCount) dockDefaults.removeAt(dockDefaults.lastIndex)
        // Keep a fresh stock-inspired home uncluttered; the drawer still exposes every app.
        // Existing initialized layouts are never rewritten by this default.
        val shortcuts = apps.filter { it.id !in used }.take(GridMath.defaultHomeShortcutCount(settings.homeColumns))
            .mapIndexed { index, app -> Shortcut(app.id, index) }.toMutableList()
        return layoutStore.update { layout ->
            layout.initialized = true
            layout.dock = dockDefaults
            layout.pages = mutableListOf(HomePage(shortcuts = shortcuts))
        }
    }

    private fun reflow(layout: LauncherLayout, columns: Int, rows: Int) {
        val capacity = columns.coerceIn(4, 5) * rows.coerceIn(3, 6)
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

    fun addPage(): Boolean {
        if (layoutStore.value.pages.size >= 12) { actions.message("Maximum 12 pages"); return false }
        val saved = layoutStore.update { it.pages.add(HomePage()) }
        if (saved) pager.setCurrentItem(layoutStore.value.pages.lastIndex, true)
        return saved
    }

    fun removeCurrentPage(): Boolean {
        if (layoutStore.value.pages.size <= 1) { actions.message("Keep at least one home page"); return false }
        val index = currentPage()
        val removedWidgets = layoutStore.value.pages[index].widgets.toList()
        val saved = layoutStore.update { it.pages.removeAt(index) }
        if (saved) {
            removedWidgets.forEach { widget -> widget.appWidgetId?.let(actions.removeSystemWidget) }
            pager.setCurrentItem(index.coerceAtMost(layoutStore.value.pages.lastIndex), false)
        }
        return saved
    }

    fun moveCurrentPage(direction: Int): Boolean {
        val from = currentPage()
        val to = from + direction
        if (to !in layoutStore.value.pages.indices) return false
        val saved = layoutStore.update { layout ->
            val page = layout.pages.removeAt(from)
            layout.pages.add(to, page)
        }
        if (saved) pager.setCurrentItem(to, false)
        return saved
    }

    fun addShortcut(app: AppEntry): Boolean {
        val page = currentPage()
        val capacity = settings.homeColumns * settings.homeRows
        val used = layoutStore.value.pages[page].shortcuts.map { it.slot }.toSet()
        val slot = (0 until capacity).firstOrNull { it !in used }
        if (slot == null) { actions.message("This page is full — add another page"); return false }
        return addShortcutAt(page, slot, app.id)
    }

    fun addShortcutAt(page: Int, slot: Int, component: String): Boolean {
        if (page !in layoutStore.value.pages.indices || slot !in 0 until settings.homeColumns * settings.homeRows ||
            !LayoutJson.isValidComponent(component)) return false
        return layoutStore.update { layout ->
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

    fun removeShortcut(page: Int, slot: Int): Boolean {
        if (page !in layoutStore.value.pages.indices || slot !in 0 until settings.homeColumns * settings.homeRows) return false
        return layoutStore.update { layout ->
            layout.pages[page].shortcuts.removeAll { it.slot == slot }
        }
    }

    private fun moveShortcut(sourcePage: Int, sourceSlot: Int, targetPage: Int, targetSlot: Int): Boolean {
        if (sourcePage == targetPage && sourceSlot == targetSlot) return true
        if (sourcePage !in layoutStore.value.pages.indices || targetPage !in layoutStore.value.pages.indices ||
            sourceSlot !in 0 until settings.homeColumns * settings.homeRows ||
            targetSlot !in 0 until settings.homeColumns * settings.homeRows) return false
        return layoutStore.update { layout ->
            val source = layout.pages[sourcePage]
            val target = layout.pages[targetPage]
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

    fun setDockSlot(slot: Int, app: AppEntry): Boolean {
        if (slot !in 0 until settings.dockCount || !LayoutJson.isValidComponent(app.id)) return false
        return layoutStore.update { layout ->
            while (layout.dock.size < settings.dockCount) layout.dock.add(null)
            while (layout.dock.size > settings.dockCount) layout.dock.removeAt(layout.dock.lastIndex)
            val old = layout.dock.indexOf(app.id)
            if (old >= 0 && old != slot) layout.dock[old] = layout.dock[slot]
            layout.dock[slot] = app.id
        }
    }

    fun addWidget(page: Int, placement: WidgetPlacement): Boolean {
        if (page !in layoutStore.value.pages.indices) return false
        return layoutStore.update { layout -> layout.pages[page].widgets.add(placement) }
    }

    fun removeWidget(page: Int, placement: WidgetPlacement): Boolean {
        val existing = layoutStore.value.pages.getOrNull(page)?.widgets?.firstOrNull { it.id == placement.id } ?: return false
        val saved = layoutStore.update { layout -> layout.pages[page].widgets.removeAll { it.id == placement.id } }
        if (saved) existing.appWidgetId?.let(actions.removeSystemWidget)
        return saved
    }

    fun resizeWidget(page: Int, placement: WidgetPlacement): Boolean {
        if (layoutStore.value.pages.getOrNull(page)?.widgets?.none { it.id == placement.id } != false) return false
        return layoutStore.update { layout ->
            val widgets = layout.pages[page].widgets
            val index = widgets.indexOfFirst { it.id == placement.id }
            if (index >= 0) widgets[index] = widgets[index].copy(span = if (widgets[index].span == 1) 2 else 1)
        }
    }

    fun refreshWidgets() { pageAdapter.notifyDataSetChanged() }

    fun destroy() {
        layoutStore.removeListener(layoutListener)
        pager.unregisterOnPageChangeCallback(pageCallback)
        dock.removeOnLayoutChangeListener(dockLayoutListener)
    }

    private fun updateIndicator(selected: Int) {
        indicator.removeAllViews()
        val pages = layoutStore.value.pages
        val accent = ThemeManager.accent(settings)
        val secondary = if (settings.darkTheme) Color.rgb(110, 110, 110) else Color.rgb(160, 160, 160)
        pages.indices.forEach { index ->
            val selectedPage = index == selected
            val pageMarker = View(activity).apply {
                val width = if (selectedPage) dp(20) else dp(7)
                layoutParams = LinearLayout.LayoutParams(width, dp(7)).apply {
                    setMargins(dp(4), 0, dp(4), 0)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(4).toFloat()
                    setColor(if (selectedPage) accent else secondary)
                }
                contentDescription = "Page ${index + 1}${if (selectedPage) ", selected" else ""}"
            }
            indicator.addView(pageMarker)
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
            val foreground = ThemeManager.homeLabelColor(settings)
            label.setTextColor(foreground)
            label.setShadowLayer(if (foreground == Color.WHITE) 2f else 0f, 0f, 1f,
                if (foreground == Color.WHITE) 0x80000000.toInt() else Color.TRANSPARENT)
            label.visibility = if (settings.homeLabels || shortcut == null && editing) View.VISIBLE else View.GONE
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
                icon.bind(app, iconEngine, size, ThemeManager.homeIconDark(settings))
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
            val foreground = ThemeManager.homeLabelColor(currentSettings)
            label.setTextColor(foreground)
            label.setShadowLayer(if (foreground == Color.WHITE) 2f else 0f, 0f, 1f,
                if (foreground == Color.WHITE) 0x80000000.toInt() else Color.TRANSPARENT)
            label.typeface = ThemeManager.typeface(activity, currentSettings)
            label.visibility = if (currentSettings.dockLabels) View.VISIBLE else View.GONE
            val fallbackWidth = activity.resources.displayMetrics.widthPixels - dp(24)
            val totalWidth = if (dock.width > 0) dock.width else fallbackWidth
            val availableWidth = (totalWidth - dock.paddingLeft - dock.paddingRight).coerceAtLeast(1)
            val dockColumnWidth = availableWidth / components.size.coerceAtLeast(1)
            val labelParams = label.layoutParams as? ViewGroup.MarginLayoutParams
            val fontMetrics = label.paint.fontMetricsInt
            val labelAllowance = if (currentSettings.dockLabels) {
                fontMetrics.bottom - fontMetrics.top + (labelParams?.topMargin ?: 0) +
                    (labelParams?.bottomMargin ?: 0)
            } else 0
            val dockHeight = if (dock.height > 0) dock.height else dp(92)
            val heightLimit = (dockHeight - holder.itemView.paddingTop - holder.itemView.paddingBottom -
                labelAllowance).coerceAtLeast(dp(28))
            val size = dp((currentSettings.iconSizeDp - 8).coerceAtLeast(36))
                .coerceAtMost((dockColumnWidth - dp(12)).coerceAtLeast(dp(28)))
                .coerceAtMost(heightLimit)
            holder.itemView.layoutParams = RecyclerView.LayoutParams(
                dockColumnWidth,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            if (app != null) {
                icon.bind(app, iconEngine, size, ThemeManager.homeIconDark(currentSettings))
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

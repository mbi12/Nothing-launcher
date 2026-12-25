package com.nothing.launcher.data

/** Pure, testable policy for the one-time transition from the original dot-only defaults. */
internal object LegacyVisualMigration {
    const val VERSION = 1

    data class Defaults(
        val font: String,
        val dockLabels: Boolean,
        val clockStyle: String
    )

    /**
     * Only migrate the exact persisted legacy combination. In particular, do not overwrite an
     * explicit Doto or hidden-label choice when only one of the old defaults is present.
     * Writing [VERSION] with the next settings transaction makes the migration one-time.
     */
    fun defaults(
        storedVersion: Int,
        storedFont: String?,
        storedDockLabels: Boolean?,
        storedClockStyle: String?
    ): Defaults {
        val migrate = storedVersion < VERSION && storedFont == "doto" &&
            storedDockLabels == false && storedClockStyle == null
        return Defaults(
            font = if (migrate) "system" else storedFont ?: "system",
            dockLabels = if (migrate) true else storedDockLabels ?: true,
            clockStyle = if (migrate) "solid" else storedClockStyle ?: "solid"
        )
    }
}

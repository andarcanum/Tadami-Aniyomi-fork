package eu.kanade.presentation.seasonal.winter

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Switches between the default Tadami launcher icon alias and the permanent
 * Winter Edition I "Winter Hearth 2027" launcher icon alias without disabling [MainActivity].
 */
object WinterLauncherIconManager {

    const val DEFAULT_ALIAS = "eu.kanade.tachiyomi.ui.main.MainActivityDefault"
    const val WINTER_2027_ALIAS = "eu.kanade.tachiyomi.ui.main.MainActivityWinter2027"

    fun isWinterIconActive(context: Context): Boolean {
        val pm = context.packageManager
        val state = pm.getComponentEnabledSetting(ComponentName(context, WINTER_2027_ALIAS))
        return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }

    fun setWinterIconEnabled(context: Context, enabled: Boolean) {
        val pm = context.packageManager
        val defaultComponent = ComponentName(context, DEFAULT_ALIAS)
        val winterComponent = ComponentName(context, WINTER_2027_ALIAS)

        val enableTarget = if (enabled) winterComponent else defaultComponent
        val disableTarget = if (enabled) defaultComponent else winterComponent

        // Enable the new alias first so the launcher always sees a valid LAUNCHER component.
        pm.setComponentEnabledSetting(
            enableTarget,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        pm.setComponentEnabledSetting(
            disableTarget,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }
}

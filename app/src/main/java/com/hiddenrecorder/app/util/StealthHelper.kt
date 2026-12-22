package com.hiddenrecorder.app.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.hiddenrecorder.app.MainActivity
import com.hiddenrecorder.app.data.AppSettings

/**
 * Hidden / stealth helpers:
 * - Hide launcher icon (app disappears from home screen / drawer)
 * - Disguise as Calculator or Notes (activity-alias in manifest)
 * - Secret dialer code to reopen: *#*#7376#*#*
 *
 * Note: activity-alias has no Java class, so we use string component names.
 */
object StealthHelper {

    private const val CALC_ALIAS = "com.hiddenrecorder.app.CalculatorAlias"
    private const val NOTES_ALIAS = "com.hiddenrecorder.app.NotesAlias"

    fun applyStealth(context: Context) {
        val settings = AppSettings(context)
        val pm = context.packageManager
        val main = ComponentName(context, MainActivity::class.java)
        val calc = ComponentName(context.packageName, CALC_ALIAS)
        val notes = ComponentName(context.packageName, NOTES_ALIAS)

        when (settings.disguise) {
            "notes" -> {
                pm.setComponentEnabledSetting(notes, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
                pm.setComponentEnabledSetting(calc, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
            "calculator" -> {
                pm.setComponentEnabledSetting(calc, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
                pm.setComponentEnabledSetting(notes, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
            else -> {
                pm.setComponentEnabledSetting(calc, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
                pm.setComponentEnabledSetting(notes, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
        }

        if (settings.stealth) {
            pm.setComponentEnabledSetting(main, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        } else {
            pm.setComponentEnabledSetting(main, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        }
    }

    /** Fully hide: no icon at all. Reopen via dialer code *#*#7376#*#* */
    fun hideCompletely(context: Context) {
        val pm = context.packageManager
        pm.setComponentEnabledSetting(
            ComponentName(context, MainActivity::class.java),
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP
        )
        pm.setComponentEnabledSetting(
            ComponentName(context.packageName, CALC_ALIAS),
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP
        )
        pm.setComponentEnabledSetting(
            ComponentName(context.packageName, NOTES_ALIAS),
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP
        )
    }

    /** Bring icon back (called from dialer code receiver). */
    fun showAgain(context: Context) {
        val pm = context.packageManager
        pm.setComponentEnabledSetting(
            ComponentName(context, MainActivity::class.java),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP
        )
    }

    fun isHidden(context: Context): Boolean {
        val state = context.packageManager.getComponentEnabledSetting(
            ComponentName(context, MainActivity::class.java)
        )
        return state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    }
}

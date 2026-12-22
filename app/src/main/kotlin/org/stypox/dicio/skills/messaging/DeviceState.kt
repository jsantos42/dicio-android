package org.stypox.dicio.skills.messaging

import android.app.KeyguardManager
import android.content.Context
import android.telephony.TelephonyManager

fun isDeviceLocked(context: Context): Boolean =
    (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager?)
        ?.isKeyguardLocked == true

/**
 * The country to add a country code to numbers that lack one, see [deviceCountryIso].
 */
fun deviceCountryIso(context: Context): String? {
    val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager?
    return deviceCountryIso(telephonyManager?.simCountryIso, telephonyManager?.networkCountryIso)
}

/**
 * The SIM's country, or the network's only if the SIM's is unknown: a number that the SIM's
 * country cannot complete is not tried with another, since a guessed country code can address a
 * different person. The locale's country is not used for the same reason.
 *
 * @return the ISO 3166-1 alpha-2 country, or null if both are unknown
 */
fun deviceCountryIso(simCountryIso: String?, networkCountryIso: String?): String? =
    simCountryIso?.takeIf { it.isNotBlank() }
        ?: networkCountryIso?.takeIf { it.isNotBlank() }

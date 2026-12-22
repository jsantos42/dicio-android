package org.stypox.dicio.skills.messaging

import android.app.KeyguardManager
import android.content.Context
import android.telephony.TelephonyManager
import java.util.Locale

fun isDeviceLocked(context: Context): Boolean =
    (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager?)
        ?.isKeyguardLocked == true

/**
 * The countries to try, in order, to add a country code to numbers that lack one: the SIM's, the
 * network's, and finally the locale's.
 */
fun countryIsoCandidates(context: Context): List<String> {
    val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager?
    return listOfNotNull(
        telephonyManager?.simCountryIso,
        telephonyManager?.networkCountryIso,
        Locale.getDefault().country,
    )
}

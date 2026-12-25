package com.mehmetmetintekin.gorevlialarm

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityChecker
import java.util.Date
import java.util.Locale

/** Version and device, as the first line of anything sent to us. */
fun deviceLine(context: Context): String {
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
    return "WakeCoach $version, ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, ${Locale.getDefault().toLanguageTag()}"
}

/**
 * Opens the user's own mail app with a message to us. The technical lines stand in the message
 * itself, so the user sees them and can delete any of them; nothing leaves without "send".
 */
fun reportProblem(context: Context, container: AppContainer) {
    val checks = ReliabilityChecker(context).runChecks(container.alarmStore.alarms.value)
    val body = listOfNotNull(
        context.getString(R.string.report_ask),
        "\n\n\n" + context.getString(R.string.report_details),
        deviceLine(context),
        checks.joinToString { "${it.id}: ${it.status}" },
        container.engine.history.value.take(10).joinToString("\n") {
            "${Date(it.plannedAt)}: ${it.outcome}, " + (it.rangAt?.let { at -> "${(at - it.plannedAt) / 1000} s" } ?: "-")
        }.ifBlank { null },
        container.engineState.get(WakeCoachApp.KEY_LAST_ERROR),
    ).joinToString("\n")
    val subject = context.getString(R.string.report_subject)
    val address = context.getString(R.string.support_email)
    val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$address?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"))
    try {
        context.startActivity(mail)
    } catch (_: ActivityNotFoundException) {
        // No mail app: any other way of sending text will do.
        val text = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(address))
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .putExtra(Intent.EXTRA_TEXT, "$address\n\n$body")
        context.startActivity(Intent.createChooser(text, null))
    }
}

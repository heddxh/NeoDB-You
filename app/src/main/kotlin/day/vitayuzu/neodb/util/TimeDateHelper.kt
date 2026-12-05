package day.vitayuzu.neodb.util

import android.app.LocaleConfig
import android.content.Context
import android.content.res.Configuration
import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.Direction
import android.icu.text.RelativeDateTimeFormatter.RelativeUnit
import android.icu.util.ULocale
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.periodUntil
import kotlinx.datetime.todayIn
import java.util.Locale
import kotlin.time.Clock

/**
 * Resolve the effective app UI [Locale] from [LocaleConfig] on Android 13+,
 * falling back to the primary system configuration locale on older versions.
 */
fun resolveAppLocale(context: Context, configuration: Configuration): Locale {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val supported = LocaleConfig(context).supportedLocales
        if (supported != null && supported.size() > 0) {
            val supportedTags = buildList {
                add("en")
                for (i in 0 until supported.size()) {
                    val tag = supported[i].toLanguageTag()
                    if (tag !in this) {
                        add(tag)
                    }
                }
            }.toTypedArray()
            return configuration.locales.getFirstMatch(supportedTags) ?: Locale.ENGLISH
        }
    }
    return configuration.locales[0] ?: Locale.getDefault()
}

@Composable
fun rememberAppLocale(): Locale {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) {
        resolveAppLocale(context, configuration)
    }
}

/**
 * Convert [LocalDate] to a localized relative string, like "3 days ago"/"3天前".
 * Dates of today or in the future fall back to ISO-8601.
 */
fun LocalDate.toReadableString(locale: Locale = Locale.getDefault()): String {
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    val period = this.periodUntil(today)
    val [amount, unit] = when {
        period.years >= 1 -> period.years to RelativeUnit.YEARS
        period.months >= 1 -> period.months to RelativeUnit.MONTHS
        period.days >= 7 -> period.days / 7 to RelativeUnit.WEEKS
        period.days >= 1 -> period.days to RelativeUnit.DAYS
        else -> return this.toString()
    }
    return RelativeDateTimeFormatter
        .getInstance(ULocale.forLocale(locale))
        .format(amount.toDouble(), Direction.LAST, unit)
}

@Composable
fun LocalDate.toLocalizedReadableString(): String = toReadableString(rememberAppLocale())

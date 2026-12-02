package com.ori.app.voice

import com.ori.app.data.local.entity.HomeReminder
import java.util.Calendar

interface BriefingGenerator {
    fun generateReturnHomeBriefing(
        memberName: String,
        reminders: List<HomeReminder>,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): String
}

/**
 * Local deterministic briefing generator.
 * Designed behind [BriefingGenerator] so an LLM/cloud AI client can be plugged in later.
 */
class LocalBriefingGenerator : BriefingGenerator {

    override fun generateReturnHomeBriefing(
        memberName: String,
        reminders: List<HomeReminder>,
        hourOfDay: Int
    ): String {
        val greeting = when (hourOfDay) {
            in 5..11 -> "Buongiorno"
            in 12..17 -> "Buon pomeriggio"
            in 18..22 -> "Buonasera"
            else -> "Bentornato"
        }

        if (reminders.isEmpty()) {
            return "$greeting $memberName, bentornato a casa. Non hai promemoria attivi per ora."
        }

        if (reminders.size == 1) {
            return "$greeting $memberName, bentornato a casa! Hai un promemoria: ${reminders.first().titolo}."
        }

        val itemsList = reminders.mapIndexed { index, reminder ->
            val prefix = when {
                index == reminders.lastIndex -> "e infine "
                index == 0 -> ""
                else -> ""
            }
            "$prefix${reminder.titolo}"
        }.joinToString(separator = ", ")

        return "$greeting $memberName, bentornato a casa! Hai ${reminders.size} promemoria: $itemsList."
    }
}

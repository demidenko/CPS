package com.demich.cps.platforms.utils.codeforces

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.alternativeParsing
import kotlinx.datetime.format.char
import kotlinx.datetime.toInstant
import org.jsoup.nodes.Element
import kotlin.time.Instant

internal interface CodeforcesPageDateTimeParser {
    fun parse(input: String): Instant
}

internal class CodeforcesPageDateTimeParserImpl: CodeforcesPageDateTimeParser {
    private val moscowUtcOffset = UtcOffset(hours = +3) // TimeZone "Europe/Moscow"

    private val dateTimeFormat = LocalDateTime.Format {
        alternativeParsing({
            //RU format: "dd.MM.yyyy HH:mm"
            day()
            char('.')
            monthNumber()
            char('.')
            year()
        }) {
            //EN format: "MMM/dd/yyyy HH:mm"
            monthName(MonthNames.ENGLISH_ABBREVIATED)
            char('/')
            day()
            char('/')
            year()
        }
        char(' ')
        hour()
        char(':')
        minute()
    }

    override fun parse(input: String) =
        LocalDateTime.parse(input = input, format = dateTimeFormat)
            .toInstant(offset = moscowUtcOffset)
}

context(parser: CodeforcesPageDateTimeParser)
internal fun Element.extractTime(): Instant = parser.parse(input = attr("title"))
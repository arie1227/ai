package ecsite.service

import java.time.Instant
import java.time.LocalDateTime

import spock.lang.Specification

class TimesSpec extends Specification {

    def "注文番号の日付は日本時間で決まる"() {
        given: '2026-09-21 15:30 UTC は日本時間では 2026-09-22 00:30'
        def now = Instant.parse('2026-09-21T15:30:00Z')

        expect:
        Times.formatOrderNumber(now, 42) == '20260922-000042'
        Times.formatOrderNumber(now, 999999) ==~ /^\d{8}-\d{6}$/
    }

    def "DB の timestamp を日本時間の RFC 3339 にし、秒未満は切り捨てる"() {
        expect:
        Times.asJstRfc3339(LocalDateTime.of(2026, 9, 21, 14, 5, 0)) == '2026-09-21T14:05:00+09:00'
        Times.asJstRfc3339(LocalDateTime.of(2026, 9, 21, 14, 5, 7, 123_456_000)) == '2026-09-21T14:05:07+09:00'
    }
}

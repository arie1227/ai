package ecsite.service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/** 日時の扱い（共通仕様 1.3：すべて日本時間）。 */
public final class Times {

    private Times() {
    }

    public static final ZoneId JST = ZoneId.of("Asia/Tokyo");
    private static final ZoneOffset JST_OFFSET = ZoneOffset.ofHours(9);
    private static final DateTimeFormatter ORDER_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** 注文番号 "yyyyMMdd-NNNNNN"（日付は日本時間）。 */
    public static String formatOrderNumber(Instant now, int random) {
        return ORDER_DATE.format(now.atZone(JST)) + "-" + String.format("%06d", random % 1000000);
    }

    /**
     * "timestamp without time zone" の値を日本時間として RFC 3339 の文字列にする（秒未満は切り捨て）。
     * 例: 2026-09-21T14:05:00+09:00
     */
    public static String asJstRfc3339(LocalDateTime stored) {
        OffsetDateTime t = stored.withNano(0).atOffset(JST_OFFSET);
        return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(t);
    }
}

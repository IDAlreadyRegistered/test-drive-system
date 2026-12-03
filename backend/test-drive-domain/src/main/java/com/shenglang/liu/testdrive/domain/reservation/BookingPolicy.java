package com.shenglang.liu.testdrive.domain.reservation;

import com.shenglang.liu.testdrive.domain.RuleViolation;

import java.time.*;

/** 第一版固定14天窗口、30分钟提前量、一小时整点时段。 */
public final class BookingPolicy {
    /** 业务日期与营业时间唯一使用Asia/Shanghai。 */
    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    /** 工具类不允许实例化。 */
    private BookingPolicy() {}

    /** 校验Shanghai本地14天窗口和至少30分钟提前量，使用调用方提供的可信时刻。 */
    public static void requireBookable(TimeRange range, Instant now) {
        LocalDate date = range.start().atZone(ZONE).toLocalDate();
        LocalDate today = now.atZone(ZONE).toLocalDate();
        if (date.isBefore(today)
                || date.isAfter(today.plusDays(13))
                || range.start().isBefore(now.plusSeconds(1800))) {
            throw new RuleViolation("BOOKING_WINDOW_CLOSED", "仅可预约未来14天且至少提前30分钟的时段");
        }
    }

    /** 校验同日营业范围内整点开始、连续60分钟的排班规则。 */
    public static void requireSlot(TimeRange range, LocalTime opening, LocalTime closing) {
        var start = range.start().atZone(ZONE);
        var end = range.end().atZone(ZONE);
        if (!range.end().equals(range.start().plusSeconds(3600))
                || start.getMinute() != 0
                || start.getSecond() != 0
                || start.getNano() != 0
                || !start.toLocalDate().equals(end.toLocalDate())
                || start.toLocalTime().isBefore(opening)
                || end.toLocalTime().isAfter(closing)) {
            throw new RuleViolation("VALIDATION_ERROR", "时段须为营业时间内整点开始的一小时");
        }
    }
}

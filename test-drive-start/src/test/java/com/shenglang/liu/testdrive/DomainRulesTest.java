package com.shenglang.liu.testdrive;

import com.shenglang.liu.testdrive.domain.RuleViolation;
import com.shenglang.liu.testdrive.domain.reservation.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.time.*;
import static org.assertj.core.api.Assertions.*;
import static com.shenglang.liu.testdrive.domain.reservation.Reservation.Status.*;

class DomainRulesTest {
    /** 固定测试试驾开始时刻，避免用例受机器时间影响。 */
    private static final Instant START = Instant.parse("2026-12-04T02:00:00Z");

    /** 固定的一小时半开区间，供领域规则验证。 */
    private static final TimeRange RANGE = new TimeRange(START, START.plusSeconds(3600));

    /** 构造固定时段的领域预约，供时间与状态规则验证。 */
    private Reservation reservation(Reservation.Status status) {
        return new Reservation("id", "user", "slot", status, RANGE);
    }

    /** 验证相邻时段允许、实际重叠时段冲突。 */
    @Test
    void halfOpenRangesAllowAdjacentButRejectOverlap() {
        assertThat(RANGE.overlaps(new TimeRange(RANGE.end(), RANGE.end().plusSeconds(3600))))
                .isFalse();
        assertThat(RANGE.overlaps(new TimeRange(START.plusSeconds(1), RANGE.end().plusSeconds(1))))
                .isTrue();
    }

    /** 验证恰好30分钟及本地第14天边界，不依赖当前日期。 */
    @Test
    void exactLeadAndHorizonBoundaries() {
        assertThatCode(() -> BookingPolicy.requireBookable(RANGE, START.minusSeconds(1800)))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> BookingPolicy.requireBookable(RANGE, START.minusSeconds(1799)))
                .isInstanceOf(RuleViolation.class);
        Instant now = Instant.parse("2026-12-03T02:00:00Z");
        assertThatCode(
                        () ->
                                BookingPolicy.requireBookable(
                                        new TimeRange(
                                                now.plusSeconds(13 * 86400),
                                                now.plusSeconds(13 * 86400 + 3600)),
                                        now))
                .doesNotThrowAnyException();
        assertThatThrownBy(
                        () ->
                                BookingPolicy.requireBookable(
                                        new TimeRange(
                                                now.plusSeconds(14 * 86400),
                                                now.plusSeconds(14 * 86400 + 3600)),
                                        now))
                .isInstanceOf(RuleViolation.class);
    }

    /** 验证确认、取消、过期、完成与未到店的时刻守卫。 */
    @Test
    void stateAndTimeBoundaries() {
        assertThat(reservation(PENDING).transition(CONFIRMED, START.minusSeconds(1), "").status())
                .isEqualTo(CONFIRMED);
        assertThatThrownBy(() -> reservation(PENDING).transition(CONFIRMED, START, ""))
                .isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> reservation(CONFIRMED).transition(CANCELLED, START, ""))
                .isInstanceOf(RuleViolation.class);
        assertThat(reservation(PENDING).transition(EXPIRED, START, "").status()).isEqualTo(EXPIRED);
        assertThat(reservation(CONFIRMED).transition(COMPLETED, START, "").status())
                .isEqualTo(COMPLETED);
        assertThatThrownBy(
                        () ->
                                reservation(CONFIRMED)
                                        .transition(NO_SHOW, RANGE.end().plusSeconds(899), ""))
                .isInstanceOf(RuleViolation.class);
        assertThat(
                        reservation(CONFIRMED)
                                .transition(NO_SHOW, RANGE.end().plusSeconds(900), "")
                                .status())
                .isEqualTo(NO_SHOW);
        assertThatThrownBy(
                        () -> reservation(PENDING).transition(REJECTED, START.minusSeconds(1), " "))
                .isInstanceOf(RuleViolation.class);
    }

    /** 逐个验证终态同动作幂等，且不能重新变回待确认。 */
    @ParameterizedTest
    @EnumSource(
            value = Reservation.Status.class,
            names = {"CANCELLED", "REJECTED", "EXPIRED", "COMPLETED", "NO_SHOW"})
    void terminalStatesAreIdempotentAndCannotReopen(Reservation.Status status) {
        assertThat(reservation(status).transition(status, START, ""))
                .isEqualTo(reservation(status));
        assertThatThrownBy(() -> reservation(status).transition(PENDING, START, ""))
                .isInstanceOf(RuleViolation.class);
    }

    /** 验证最后名额、零下限、关闭状态及容量调整约束。 */
    @Test
    void slotCapacityAndReleaseGuards() {
        var slot = new TestDriveSlot("s", "o", RANGE, 1, 0, true);
        var allocated = slot.allocate();
        assertThatThrownBy(allocated::allocate).isInstanceOf(RuleViolation.class);
        assertThat(allocated.release()).isEqualTo(slot);
        assertThatThrownBy(slot::release).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> allocated.change(0, true)).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> slot.change(1, false).allocate())
                .isInstanceOf(RuleViolation.class);
    }

    /** 验证整点一小时与营业起止范围，不把SQL检查代替领域规则。 */
    @Test
    void slotsRequireWholeHoursAndStayWithinBusinessHours() {
        assertThatCode(
                        () ->
                                BookingPolicy.requireSlot(
                                        RANGE, LocalTime.of(9, 0), LocalTime.of(18, 0)))
                .doesNotThrowAnyException();
        assertThatThrownBy(
                        () ->
                                BookingPolicy.requireSlot(
                                        new TimeRange(
                                                START.plusSeconds(60), RANGE.end().plusSeconds(60)),
                                        LocalTime.of(9, 0),
                                        LocalTime.of(18, 0)))
                .isInstanceOf(RuleViolation.class);
        assertThatThrownBy(
                        () ->
                                BookingPolicy.requireSlot(
                                        new TimeRange(START, RANGE.end().plusSeconds(3600)),
                                        LocalTime.of(9, 0),
                                        LocalTime.of(18, 0)))
                .isInstanceOf(RuleViolation.class);
        assertThatThrownBy(
                        () ->
                                BookingPolicy.requireSlot(
                                        RANGE, LocalTime.of(10, 30), LocalTime.of(18, 0)))
                .isInstanceOf(RuleViolation.class);
        assertThatThrownBy(
                        () ->
                                BookingPolicy.requireSlot(
                                        RANGE, LocalTime.of(9, 0), LocalTime.of(10, 30)))
                .isInstanceOf(RuleViolation.class);
    }
}

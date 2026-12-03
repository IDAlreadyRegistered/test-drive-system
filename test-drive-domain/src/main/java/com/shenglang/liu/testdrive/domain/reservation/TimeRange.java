package com.shenglang.liu.testdrive.domain.reservation;

import java.time.Instant;
import java.util.Objects;

/**
 * 半开试驾区间，相邻区间不重叠。
 *
 * @param start 区间开始（包含）；筛选中可为空。
 * @param end 区间结束（不包含）；筛选中可为空。
 */
public record TimeRange(Instant start, Instant end) {
    /** 创建半开区间，拒绝空时刻或开始不早于结束的输入。 */
    public TimeRange {
        Objects.requireNonNull(start);
        Objects.requireNonNull(end);
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("开始时间必须早于结束时间");
        }
    }

    /** 按半开区间判断重叠；相邻结束/开始时刻不冲突。 */
    public boolean overlaps(TimeRange other) {
        return start.isBefore(other.end) && end.isAfter(other.start);
    }
}

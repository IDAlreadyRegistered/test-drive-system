package com.shenglang.liu.testdrive.domain.reservation;

import com.shenglang.liu.testdrive.domain.RuleViolation;

import java.time.Instant;

/**
 * 预约聚合，以显式时刻维护合法状态转换。
 *
 * @param id 当前资源的唯一标识。
 * @param userId 预约客户ID，必须来自可信主体。
 * @param slotId 预约时段ID；它唯一决定门店、车型和试驾时间。
 * @param status 预约状态；筛选条件中可为空。
 * @param time 试驾半开时间区间。
 */
public record Reservation(String id, String userId, String slotId, Status status, TimeRange time) {
    public enum Status {
        /** 已占名额、等待门店确认。 */
        PENDING,
        /** 门店已确认，仍占用名额。 */
        CONFIRMED,
        /** 客户在开始前取消，已释放名额。 */
        CANCELLED,
        /** 门店在开始前拒绝，已释放名额。 */
        REJECTED,
        /** 开始前未确认而过期，已释放名额。 */
        EXPIRED,
        /** 试驾已完成，保留历史分配量。 */
        COMPLETED,
        /** 门店确认未到店，保留历史分配量。 */
        NO_SHOW
    }

    /** 把已到开始时间的PENDING视为EXPIRED，保证任务延迟时查询口径仍正确。 */
    public Status effectiveStatus(Instant now) {
        return status == Status.PENDING && !now.isBefore(time.start()) ? Status.EXPIRED : status;
    }

    /** 校验状态与业务时刻后返回新预约；同目标状态重放直接返回原对象。 */
    public Reservation transition(Status target, Instant now, String reason) {
        if (status == target) {
            return this;
        }
        boolean before = now.isBefore(time.start());
        boolean allowed =
                switch (target) {
                    case CONFIRMED -> status == Status.PENDING && before;
                    case CANCELLED ->
                            (status == Status.PENDING || status == Status.CONFIRMED) && before;
                    case REJECTED -> status == Status.PENDING && before;
                    case EXPIRED -> status == Status.PENDING && !before;
                    case COMPLETED -> status == Status.CONFIRMED && !before;
                    case NO_SHOW ->
                            status == Status.CONFIRMED
                                    && !now.isBefore(time.end().plusSeconds(900));
                    default -> false;
                };
        if (!allowed) {
            throw new RuleViolation("INVALID_STATUS", "当前预约状态或时间不允许此操作，请刷新后重试");
        }
        if (target == Status.REJECTED
                && (reason == null || reason.isBlank() || reason.length() > 200)) {
            throw new RuleViolation("VALIDATION_ERROR", "拒绝原因须为1至200字");
        }
        return new Reservation(id, userId, slotId, target, time);
    }

    /** 判断目标终态是否释放容量；完成和未到店保留历史名额。 */
    public static boolean releases(Status target) {
        return target == Status.CANCELLED || target == Status.REJECTED || target == Status.EXPIRED;
    }
}

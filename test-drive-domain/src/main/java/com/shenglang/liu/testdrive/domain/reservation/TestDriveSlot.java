package com.shenglang.liu.testdrive.domain.reservation;

import com.shenglang.liu.testdrive.domain.RuleViolation;

/**
 * 时段聚合，维护名额与容量不变量。
 *
 * @param id 时段唯一标识。
 * @param offeringId 门店车型关系ID。
 * @param time 试驾半开时间区间。
 * @param capacity 时段容量，1至20，不能低于已分配量。
 * @param allocatedCount 占用及保留历史的分配数量，必须在0与capacity之间。
 * @param open 时段是否对新预约开放。
 */
public record TestDriveSlot(
        String id,
        String offeringId,
        TimeRange time,
        int capacity,
        int allocatedCount,
        boolean open) {
    /** 创建时段快照并校验容量与已分配量的不变量。 */
    public TestDriveSlot {
        if (capacity < 1 || capacity > 20 || allocatedCount < 0 || allocatedCount > capacity) {
            throw new RuleViolation("CAPACITY_BELOW_ALLOCATED", "容量必须为1至20且不能小于已分配名额");
        }
    }

    /** 开放且有剩余容量时分配一个名额，满额或关闭时拒绝。 */
    public TestDriveSlot allocate() {
        if (!open) {
            throw new RuleViolation("SLOT_UNAVAILABLE", "时段已关闭");
        }
        if (allocatedCount == capacity) {
            throw new RuleViolation("SLOT_FULL", "该时段已约满，请选择其他时段");
        }
        return new TestDriveSlot(id, offeringId, time, capacity, allocatedCount + 1, open);
    }

    /** 释放一个已分配名额；零分配量表示数据不一致，不能继续扣减。 */
    public TestDriveSlot release() {
        if (allocatedCount == 0) {
            throw new IllegalStateException("时段名额与预约状态不一致");
        }
        return new TestDriveSlot(id, offeringId, time, capacity, allocatedCount - 1, open);
    }

    /** 返回调整容量/开放标记后的时段，容量不得小于已分配名额。 */
    public TestDriveSlot change(int newCapacity, boolean newOpen) {
        return new TestDriveSlot(id, offeringId, time, newCapacity, allocatedCount, newOpen);
    }
}

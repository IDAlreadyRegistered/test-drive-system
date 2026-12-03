package com.shenglang.liu.testdrive.infrastructure.persistence;

import com.shenglang.liu.testdrive.domain.catalog.Catalog;
import com.shenglang.liu.testdrive.domain.identity.Account;
import com.shenglang.liu.testdrive.domain.reservation.*;

import java.time.*;

/** MyBatis行对象与领域的显式映射，只在基础设施内部使用。 */
public final class PersistenceModels {
    /** 工具类不允许实例化。 */
    private PersistenceModels() {}

    /**
     * 数据库行对象，仅在基础设施内部映射使用。
     *
     * @param id 当前资源的唯一标识。
     * @param username 规范化账户名；注册/登录忽略大小写。
     * @param passwordHash BCrypt密码散列，仅限内部认证使用。
     * @param role 可信角色CUSTOMER或STORE_ADMIN。
     * @param dealerId 门店唯一标识；客户账户的所属门店为空。
     * @param enabled 账户是否启用，停用账户不能继续访问业务。
     */
    public record AccountDO(
            String id,
            String username,
            String passwordHash,
            String role,
            String dealerId,
            boolean enabled) {
        /** 将数据库行显式转换为不可变领域对象或业务投影。 */
        Account domain() {
            return new Account(id, username, passwordHash, role, dealerId, enabled);
        }
    }

    /**
     * 数据库行对象，仅在基础设施内部映射使用。
     *
     * @param id 当前资源的唯一标识。
     * @param name 门店展示名称。
     * @param city 门店所在城市。
     * @param address 门店展示地址。
     * @param phone 门店联系电话。
     * @param businessOpen Shanghai本地营业开始时间。
     * @param businessClose Shanghai本地营业结束时间。
     */
    public record DealerDO(
            String id,
            String name,
            String city,
            String address,
            String phone,
            LocalTime businessOpen,
            LocalTime businessClose) {
        /** 将数据库行显式转换为不可变领域对象或业务投影。 */
        Catalog.Dealer domain() {
            return new Catalog.Dealer(id, name, city, address, phone, businessOpen, businessClose);
        }
    }

    /**
     * 数据库行对象，仅在基础设施内部映射使用。
     *
     * @param id 当前资源的唯一标识。
     * @param name 车型展示名称。
     * @param description 车型展示说明。
     * @param enabled 本店车型是否上架；下架只阻止新预约。
     */
    public record ModelDO(String id, String name, String description, boolean enabled) {
        /** 将数据库行显式转换为不可变领域对象或业务投影。 */
        Catalog.Model domain() {
            return new Catalog.Model(id, name, description, enabled);
        }
    }

    /**
     * 数据库行对象，仅在基础设施内部映射使用。
     *
     * @param id 当前资源的唯一标识。
     * @param dealerId 预约或资源所属门店ID。
     * @param modelId 全局车型唯一标识。
     * @param enabled 本店车型是否上架；下架只阻止新预约。
     * @param dealerName 门店展示名称；预约中为创建时快照。
     * @param modelName 车型展示名称；预约中为创建时快照。
     * @param address 门店展示地址。
     * @param businessOpen Shanghai本地营业开始时间。
     * @param businessClose Shanghai本地营业结束时间。
     */
    public record OfferingDO(
            String id,
            String dealerId,
            String modelId,
            boolean enabled,
            String dealerName,
            String modelName,
            String address,
            LocalTime businessOpen,
            LocalTime businessClose) {
        /** 将数据库行显式转换为不可变领域对象或业务投影。 */
        Catalog.Offering domain() {
            return new Catalog.Offering(
                    id,
                    dealerId,
                    modelId,
                    enabled,
                    dealerName,
                    modelName,
                    address,
                    businessOpen,
                    businessClose);
        }
    }

    /**
     * 数据库行对象，仅在基础设施内部映射使用。
     *
     * @param id 当前资源的唯一标识。
     * @param dealerModelId 数据库中的门店车型关系ID。
     * @param startAt 试驾开始UTC时刻。
     * @param endAt 试驾结束UTC时刻。
     * @param capacity 时段容量，1至20，不能低于已分配量。
     * @param allocatedCount 占用及保留历史的分配数量，必须在0与capacity之间。
     * @param open 时段是否对新预约开放。
     */
    public record SlotDO(
            String id,
            String dealerModelId,
            Instant startAt,
            Instant endAt,
            int capacity,
            int allocatedCount,
            boolean open) {
        /** 将数据库行显式转换为不可变领域对象或业务投影。 */
        TestDriveSlot domain() {
            return new TestDriveSlot(
                    id,
                    dealerModelId,
                    new TimeRange(startAt, endAt),
                    capacity,
                    allocatedCount,
                    open);
        }
    }

    /**
     * 数据库行对象，仅在基础设施内部映射使用。
     *
     * @param id 当前资源的唯一标识。
     * @param dealerModelId 数据库中的门店车型关系ID。
     * @param startAt 试驾开始UTC时刻。
     * @param endAt 试驾结束UTC时刻。
     * @param capacity 时段容量，1至20，不能低于已分配量。
     * @param allocatedCount 占用及保留历史的分配数量，必须在0与capacity之间。
     * @param open 时段是否对新预约开放。
     * @param dealerId 预约或资源所属门店ID。
     * @param modelId 全局车型唯一标识。
     * @param enabled 本店车型是否上架；下架只阻止新预约。
     * @param dealerName 门店展示名称；预约中为创建时快照。
     * @param modelName 车型展示名称；预约中为创建时快照。
     * @param address 门店展示地址。
     * @param businessOpen Shanghai本地营业开始时间。
     * @param businessClose Shanghai本地营业结束时间。
     */
    public record SlotJoinDO(
            String id,
            String dealerModelId,
            Instant startAt,
            Instant endAt,
            int capacity,
            int allocatedCount,
            boolean open,
            String dealerId,
            String modelId,
            boolean enabled,
            String dealerName,
            String modelName,
            String address,
            LocalTime businessOpen,
            LocalTime businessClose) {
        /** 将数据库行显式转换为不可变领域对象或业务投影。 */
        Catalog.Slot domain() {
            return new Catalog.Slot(
                    new TestDriveSlot(
                            id,
                            dealerModelId,
                            new TimeRange(startAt, endAt),
                            capacity,
                            allocatedCount,
                            open),
                    new Catalog.Offering(
                            dealerModelId,
                            dealerId,
                            modelId,
                            enabled,
                            dealerName,
                            modelName,
                            address,
                            businessOpen,
                            businessClose));
        }
    }

    /**
     * 数据库行对象，仅在基础设施内部映射使用。
     *
     * @param id 当前资源的唯一标识。
     * @param reservationNo 完整UUID预约编号，不是访问凭证。
     * @param userId 预约客户ID，必须来自可信主体。
     * @param slotId 预约时段ID；它唯一决定门店、车型和试驾时间。
     * @param dealerId 预约或资源所属门店ID。
     * @param modelId 全局车型唯一标识。
     * @param dealerName 门店展示名称；预约中为创建时快照。
     * @param modelName 车型展示名称；预约中为创建时快照。
     * @param dealerAddress 创建预约时保存的门店地址快照。
     * @param startAt 试驾开始UTC时刻。
     * @param endAt 试驾结束UTC时刻。
     * @param status 预约状态；筛选条件中可为空。
     * @param contactName 联系人，必填且最多30字符。
     * @param contactPhone 联系手机号；列表响应脱敏，授权详情才返回完整值。
     * @param note 可选备注，最多200字符。
     * @param noticeVersion 提交时确认的须知版本，当前为v1。
     * @param requestKey 本客户创建意图的UUID幂等号。
     * @param requestHash 规范化业务参数的SHA-256摘要。
     * @param createdAt 记录创建UTC时刻。
     * @param updatedAt 最后更新UTC时刻。
     */
    public record ReservationDO(
            String id,
            String reservationNo,
            String userId,
            String slotId,
            String dealerId,
            String modelId,
            String dealerName,
            String modelName,
            String dealerAddress,
            Instant startAt,
            Instant endAt,
            String status,
            String contactName,
            String contactPhone,
            String note,
            String noticeVersion,
            String requestKey,
            String requestHash,
            Instant createdAt,
            Instant updatedAt) {
        /** 将数据库行显式转换为不可变领域对象或业务投影。 */
        ReservationRepository.Details domain() {
            return new ReservationRepository.Details(
                    new Reservation(
                            id,
                            userId,
                            slotId,
                            Reservation.Status.valueOf(status),
                            new TimeRange(startAt, endAt)),
                    reservationNo,
                    dealerId,
                    modelId,
                    dealerName,
                    modelName,
                    dealerAddress,
                    contactName,
                    contactPhone,
                    note,
                    noticeVersion,
                    requestKey,
                    requestHash,
                    createdAt);
        }

        /** 把创建用例的完整业务快照转换为待持久化预约行。 */
        static ReservationDO from(ReservationRepository.Details d, Instant now) {
            var r = d.reservation();
            return new ReservationDO(
                    r.id(),
                    d.reservationNo(),
                    r.userId(),
                    r.slotId(),
                    d.dealerId(),
                    d.modelId(),
                    d.dealerName(),
                    d.modelName(),
                    d.dealerAddress(),
                    r.time().start(),
                    r.time().end(),
                    r.status().name(),
                    d.contactName(),
                    d.contactPhone(),
                    d.note(),
                    d.noticeVersion(),
                    d.requestKey(),
                    d.requestHash(),
                    d.createdAt(),
                    now);
        }
    }

    /**
     * 数据库行对象，仅在基础设施内部映射使用。
     *
     * @param fromStatus 变更前状态；首次提交为空。
     * @param toStatus 变更后的状态。
     * @param actorRole 实际操作者角色，自动过期使用SYSTEM。
     * @param reason 状态变更原因，拒绝时必填。
     * @param createdAt 记录创建UTC时刻。
     */
    public record HistoryDO(
            String fromStatus,
            String toStatus,
            String actorRole,
            String reason,
            Instant createdAt) {
        /** 将数据库行显式转换为不可变领域对象或业务投影。 */
        ReservationRepository.History domain() {
            return new ReservationRepository.History(
                    fromStatus, toStatus, actorRole, reason, createdAt);
        }
    }

    /**
     * 数据库行对象，仅在基础设施内部映射使用。
     *
     * @param total 满足当前范围/筛选的记录总数。
     * @param pending 本店所有未来尚未到开始时间的待确认数量。
     * @param completed 指定日期内已完成数量。
     * @param noShow 指定日期内未到店数量。
     */
    public record CountsDO(long total, long pending, long completed, long noShow) {
        /** 将数据库行显式转换为不可变领域对象或业务投影。 */
        ReservationRepository.Counts domain() {
            return new ReservationRepository.Counts(total, pending, completed, noShow);
        }
    }
}

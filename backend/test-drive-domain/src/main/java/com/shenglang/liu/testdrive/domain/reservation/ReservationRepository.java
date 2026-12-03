package com.shenglang.liu.testdrive.domain.reservation;

import java.time.Instant;
import java.util.*;

/** 预约存储与有界查询端口。lock读取须遵循客户→门店车型→时段→预约锁序；写入不自行开启新事务。 list/count必须带可信账户或门店范围，due仅供系统有界过期扫描使用。 */
public interface ReservationRepository {
    /**
     * 预约业务快照，内部查询与持久化端口使用。
     *
     * @param reservation 预约领域对象。
     * @param reservationNo 完整UUID预约编号，不是访问凭证。
     * @param dealerId 预约或资源所属门店ID。
     * @param modelId 全局车型唯一标识。
     * @param dealerName 门店展示名称；预约中为创建时快照。
     * @param modelName 车型展示名称；预约中为创建时快照。
     * @param dealerAddress 创建预约时保存的门店地址快照。
     * @param contactName 联系人，必填且最多30字符。
     * @param contactPhone 联系手机号；列表响应脱敏，授权详情才返回完整值。
     * @param note 可选备注，最多200字符。
     * @param noticeVersion 提交时确认的须知版本，当前为v1。
     * @param requestKey 本客户创建意图的UUID幂等号。
     * @param requestHash 规范化业务参数的SHA-256摘要。
     * @param createdAt 记录创建UTC时刻。
     */
    record Details(
            Reservation reservation,
            String reservationNo,
            String dealerId,
            String modelId,
            String dealerName,
            String modelName,
            String dealerAddress,
            String contactName,
            String contactPhone,
            String note,
            String noticeVersion,
            String requestKey,
            String requestHash,
            Instant createdAt) {}

    /**
     * 不可变状态历史投影。
     *
     * @param fromStatus 变更前状态；首次提交为空。
     * @param toStatus 变更后的状态。
     * @param actorRole 实际操作者角色，自动过期使用SYSTEM。
     * @param reason 状态变更原因，拒绝时必填。
     * @param createdAt 记录创建UTC时刻。
     */
    record History(
            String fromStatus,
            String toStatus,
            String actorRole,
            String reason,
            Instant createdAt) {}

    /**
     * 有界预约筛选，必须指定可信账户或门店范围。
     *
     * @param userId 可选客户数据范围，与dealerId至少指定一个。
     * @param dealerId 可选门店数据范围，来自可信管理员身份。
     * @param status 预约状态；筛选条件中可为空。
     * @param start 区间开始（包含）；筛选中可为空。
     * @param end 区间结束（不包含）；筛选中可为空。
     * @param now 当前可信业务时刻，用于有效状态判断。
     * @param offset 查询偏移量，从0开始。
     * @param size 每页条数，应用入口限制为1至100。
     */
    record Filter(
            String userId,
            String dealerId,
            String status,
            Instant start,
            Instant end,
            Instant now,
            int offset,
            int size) {}

    /**
     * 门店概览聚合结果。
     *
     * @param total 满足当前范围/筛选的记录总数。
     * @param pending 本店所有未来尚未到开始时间的待确认数量。
     * @param completed 指定日期内已完成数量。
     * @param noShow 指定日期内未到店数量。
     */
    record Counts(long total, long pending, long completed, long noShow) {}

    /** 按预约ID读取记录；写路径可在固定锁序末尾请求行锁。 */
    Optional<Details> find(String id, boolean lock);

    /** 按客户及请求号查找已成功创建的预约，供幂等重放使用。 */
    Optional<Details> byRequest(String userId, String requestKey);

    /** 查询同一客户在全部门店的有效重叠预约；不把已到期PENDING视为占用。 */
    boolean overlaps(String userId, TimeRange range, Instant now);

    /** 保存新记录；由调用方事务保证与相关名额和历史一起提交或回滚。 */
    void create(Details details, Instant now);

    /** 仅更新预约状态和更新时间，保留创建时快照。 */
    void saveState(Reservation reservation, Instant now);

    /** 追加状态历史，必须与预约和名额变更共事务。 */
    void history(
            String id,
            String from,
            String to,
            String actorId,
            String role,
            String reason,
            Instant now);

    /** 有序读取预约状态历史，不返回内部操作者凭据。 */
    List<History> history(String id);

    /** 在可信账户/门店范围分页读取预约，筛选按有效状态判断。 */
    List<Details> list(Filter filter);

    /** 按与列表相同的数据范围、日期和有效状态统计总数。 */
    long count(Filter filter);

    /** 按开始时刻和ID取有界到期待确认ID，供系统补偿处理。 */
    List<String> due(Instant now, int limit);

    /** 聚合本店当天履约量与全部未来待处理量。 */
    Counts counts(String dealerId, Instant start, Instant end, Instant now);
}

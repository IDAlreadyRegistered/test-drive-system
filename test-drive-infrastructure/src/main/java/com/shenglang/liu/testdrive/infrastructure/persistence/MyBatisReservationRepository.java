package com.shenglang.liu.testdrive.infrastructure.persistence;

import com.shenglang.liu.testdrive.domain.reservation.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import java.time.Instant;
import java.util.*;

@Repository
@Profile("!skeleton")
public class MyBatisReservationRepository implements ReservationRepository {
    /** 基础设施内部SQL映射器，不传出到应用或领域层。 */
    private final StoreMapper mapper;

    /** 注入基础设施Mapper，存储操作参加调用方事务。 */
    public MyBatisReservationRepository(StoreMapper mapper) {
        this.mapper = mapper;
    }

    /** 按预约ID读取记录；写路径可在固定锁序末尾请求行锁。 */
    @Override
    public Optional<Details> find(String id, boolean lock) {
        return Optional.ofNullable(lock ? mapper.lockReservation(id) : mapper.reservation(id))
                .map(PersistenceModels.ReservationDO::domain);
    }

    /** 按客户及请求号查找已成功创建的预约，供幂等重放使用。 */
    @Override
    public Optional<Details> byRequest(String user, String key) {
        return Optional.ofNullable(mapper.byRequest(user, key))
                .map(PersistenceModels.ReservationDO::domain);
    }

    /** 查询同一客户在全部门店的有效重叠预约；不把已到期PENDING视为占用。 */
    @Override
    public boolean overlaps(String user, TimeRange range, Instant now) {
        return mapper.overlaps(user, range.start(), range.end(), now) > 0;
    }

    /** 保存新记录；由调用方事务保证与相关名额和历史一起提交或回滚。 */
    @Override
    public void create(Details details, Instant now) {
        mapper.createReservation(PersistenceModels.ReservationDO.from(details, now));
    }

    /** 仅更新预约状态和更新时间，保留创建时快照。 */
    @Override
    public void saveState(Reservation r, Instant now) {
        mapper.saveState(r.id(), r.status().name(), now);
    }

    /** 追加状态历史，必须与预约和名额变更共事务。 */
    @Override
    public void history(
            String id,
            String from,
            String to,
            String actor,
            String role,
            String reason,
            Instant now) {
        mapper.insertHistory(UUID.randomUUID().toString(), id, from, to, actor, role, reason, now);
    }

    /** 有序读取预约状态历史，不返回内部操作者凭据。 */
    @Override
    public List<History> history(String id) {
        return mapper.selectHistory(id).stream().map(PersistenceModels.HistoryDO::domain).toList();
    }

    /** 在可信账户/门店范围分页读取预约，筛选按有效状态判断。 */
    @Override
    public List<Details> list(Filter f) {
        requireScope(f);
        return mapper.list(f).stream().map(PersistenceModels.ReservationDO::domain).toList();
    }

    /** 按与列表相同的数据范围、日期和有效状态统计总数。 */
    @Override
    public long count(Filter f) {
        requireScope(f);
        return mapper.count(f);
    }

    /** 拒绝缺少可信客户/门店条件的预约查询，防止无范围扫描。 */
    private void requireScope(Filter f) {
        if (f.userId() == null && f.dealerId() == null) {
            throw new IllegalArgumentException("查询必须指定可信账户或门店范围");
        }
    }

    /** 按开始时刻和ID取有界到期待确认ID，供系统补偿处理。 */
    @Override
    public List<String> due(Instant now, int limit) {
        return mapper.due(now, limit);
    }

    /** 聚合本店当天履约量与全部未来待处理量。 */
    @Override
    public Counts counts(String dealer, Instant start, Instant end, Instant now) {
        return mapper.counts(dealer, start, end, now).domain();
    }
}

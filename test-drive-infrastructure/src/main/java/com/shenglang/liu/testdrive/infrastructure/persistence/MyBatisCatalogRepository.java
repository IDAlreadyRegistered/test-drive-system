package com.shenglang.liu.testdrive.infrastructure.persistence;

import com.shenglang.liu.testdrive.domain.catalog.*;
import com.shenglang.liu.testdrive.domain.reservation.TestDriveSlot;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import java.time.Instant;
import java.util.*;

@Repository
@Profile("!skeleton")
public class MyBatisCatalogRepository implements CatalogRepository {
    /** 基础设施内部SQL映射器，不传出到应用或领域层。 */
    private final StoreMapper mapper;

    /** 注入基础设施Mapper，存储操作参加调用方事务。 */
    public MyBatisCatalogRepository(StoreMapper mapper) {
        this.mapper = mapper;
    }

    /** 按可选城市返回有界门店列表，不包含客户数据。 */
    @Override
    public List<Catalog.Dealer> dealers(String city) {
        return mapper.dealers(city).stream().map(PersistenceModels.DealerDO::domain).toList();
    }

    /** 按主键读取门店，不存在时返回空值，由应用层决定失败语义。 */
    @Override
    public Optional<Catalog.Dealer> dealer(String id) {
        return Optional.ofNullable(mapper.dealer(id)).map(PersistenceModels.DealerDO::domain);
    }

    /** 锁定本店资料行，确保审计before来自当前事务看到的最新记录。 */
    @Override
    public Optional<Catalog.Dealer> lockDealer(String id) {
        return Optional.ofNullable(mapper.lockDealer(id)).map(PersistenceModels.DealerDO::domain);
    }

    /** 查询门店可用车型；管理场景可包含未上架的全局目录。 */
    @Override
    public List<Catalog.Model> models(String dealer, boolean all) {
        return mapper.models(dealer, all).stream().map(PersistenceModels.ModelDO::domain).toList();
    }

    /** 读取门店车型关系及门店/车型快照；需要串行化时显式加锁。 */
    @Override
    public Optional<Catalog.Offering> offering(String id, boolean lock) {
        if (lock && mapper.lockOffering(id) == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(mapper.offering(id)).map(PersistenceModels.OfferingDO::domain);
    }

    /** 定位指定门店和全局车型的关系，不存在时返回空值。 */
    @Override
    public Optional<Catalog.Offering> offeringForModel(String dealer, String model) {
        String id = mapper.offeringId(dealer, model);
        return id == null ? Optional.empty() : offering(id, false);
    }

    /** 读取指定时段及门店车型快照，不修改资源或开放状态。 */
    @Override
    public Optional<Catalog.Slot> slot(String id, boolean lock) {
        if (!lock) {
            return Optional.ofNullable(mapper.slot(id)).map(PersistenceModels.SlotJoinDO::domain);
        }
        var row = mapper.lockSlot(id);
        return row == null
                ? Optional.empty()
                : Optional.of(
                        new Catalog.Slot(
                                row.domain(), mapper.offering(row.dealerModelId()).domain()));
    }

    /** 按门店、可选车型和UTC范围读取时段快照；可约原因由应用层计算。 */
    @Override
    public List<Catalog.Slot> slots(String dealer, String model, Instant start, Instant end) {
        return mapper.slots(dealer, model, start, end).stream()
                .map(PersistenceModels.SlotJoinDO::domain)
                .toList();
    }

    /** 把时段领域对象显式转换为Mapper内部行对象。 */
    private PersistenceModels.SlotDO row(TestDriveSlot s) {
        return new PersistenceModels.SlotDO(
                s.id(),
                s.offeringId(),
                s.time().start(),
                s.time().end(),
                s.capacity(),
                s.allocatedCount(),
                s.open());
    }

    /** 保存已验证的容量、分配量与开放状态，不修改资源及时间。 */
    @Override
    public void saveSlot(TestDriveSlot s) {
        mapper.saveSlot(row(s));
    }

    /** 插入已验证的时段；资源审计由应用层在同一事务组织。 */
    @Override
    public void createSlot(TestDriveSlot s) {
        mapper.createSlot(row(s));
    }

    /** 保存已验证的本店资料；本方法不单独提交事务或审计。 */
    @Override
    public void saveDealer(Catalog.Dealer d) {
        mapper.saveDealer(
                new PersistenceModels.DealerDO(
                        d.id(),
                        d.name(),
                        d.city(),
                        d.address(),
                        d.phone(),
                        d.businessOpen(),
                        d.businessClose()));
    }

    /** 保存本店车型开放状态，不负责应用层授权或资源审计。 */
    @Override
    public String enableModel(String dealer, String model, boolean enabled) {
        mapper.enableModel(UUID.randomUUID().toString(), dealer, model, enabled);
        return mapper.offeringId(dealer, model);
    }

    /** 仅在关系缺失时建立关闭状态的关系；已有开放状态不会被重置。 */
    @Override
    public String ensureOffering(String dealer, String model) {
        mapper.ensureOffering(UUID.randomUUID().toString(), dealer, model);
        return mapper.offeringId(dealer, model);
    }

    /** 追加资源变更的操作者、前后值及请求号；写入必须与业务变更共事务。 */
    @Override
    public void audit(
            String actor,
            String dealer,
            String type,
            String resource,
            String before,
            String after,
            String requestId,
            Instant now) {
        mapper.audit(
                UUID.randomUUID().toString(),
                actor,
                dealer,
                type,
                resource,
                before,
                after,
                requestId,
                now);
    }
}

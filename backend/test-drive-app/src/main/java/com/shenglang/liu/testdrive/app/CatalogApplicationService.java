package com.shenglang.liu.testdrive.app;

import com.shenglang.liu.testdrive.domain.RuleViolation;
import com.shenglang.liu.testdrive.domain.catalog.*;
import com.shenglang.liu.testdrive.domain.reservation.*;
import com.shenglang.liu.testdrive.client.dto.ApiDtos.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;

import java.time.*;
import java.util.*;
import java.util.function.Supplier;

@Service
@Profile("!skeleton")
public class CatalogApplicationService {
    /** 门店、车型及时段的目录/供给访问能力。 */
    private final CatalogRepository catalog;

    /** 短本地事务模板，保证业务写入与历史/审计原子提交。 */
    private final TransactionTemplate tx;

    /** 服务端可信时钟；测试可替换，领域方法接收显式now。 */
    private final Clock clock;

    /** 注入用例依赖；需要写入时通过短本地事务组织。 */
    public CatalogApplicationService(
            CatalogRepository catalog, PlatformTransactionManager manager, Clock clock) {
        this.catalog = catalog;
        this.clock = clock;
        tx = new TransactionTemplate(manager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    /** 按可选城市返回有界门店列表，不包含客户数据。 */
    public List<DealerResponse> dealers(String city) {
        return catalog.dealers(city).stream().map(this::dealerDto).toList();
    }

    /** 查询指定门店；缺失时返回统一资源不存在错误。 */
    public DealerResponse dealer(String id) {
        return dealerDto(catalog.dealer(id).orElseThrow(ApplicationException::missing));
    }

    /** 查询门店可用车型；管理场景可包含未上架的全局目录。 */
    public List<ModelResponse> models(String dealer, boolean all) {
        dealer(dealer);
        return catalog.models(dealer, all).stream()
                .map(m -> new ModelResponse(m.id(), m.name(), m.description(), m.enabled()))
                .toList();
    }

    /** 按门店、可选车型和本地日期查询时段及不可约原因。 */
    public List<SlotResponse> slots(String dealer, String model, LocalDate date, boolean admin) {
        dealer(dealer);
        LocalDate day = date == null ? LocalDate.now(clock.withZone(BookingPolicy.ZONE)) : date;
        Instant start = day.atStartOfDay(BookingPolicy.ZONE).toInstant();
        return catalog.slots(dealer, model, start, start.plusSeconds(86400)).stream()
                .filter(s -> admin || s.offering().enabled())
                .map(this::slotDto)
                .toList();
    }

    /** 更新本店资料并在同一事务记录资源审计。 */
    public DealerResponse saveDealer(
            ActorContext actor,
            String name,
            String address,
            String phone,
            LocalTime opening,
            LocalTime closing) {
        actor.requireAdmin();
        if (!opening.isBefore(closing)) {
            throw new ApplicationException("VALIDATION_ERROR", "营业结束时间必须晚于开始时间");
        }
        return write(
                () -> {
                    var old =
                            catalog.lockDealer(actor.dealerId())
                                    .orElseThrow(ApplicationException::missing);
                    var next =
                            new Catalog.Dealer(
                                    old.id(),
                                    name.strip(),
                                    old.city(),
                                    address.strip(),
                                    phone.strip(),
                                    opening,
                                    closing);
                    catalog.saveDealer(next);
                    catalog.audit(
                            actor.id(),
                            actor.dealerId(),
                            "DEALER",
                            old.id(),
                            old.toString(),
                            next.toString(),
                            actor.requestId(),
                            clock.instant());
                    return dealerDto(next);
                });
    }

    /** 确保本店车型关系存在，锁定后更新开放状态并保存真实前后值。 */
    public void enableModel(ActorContext actor, String model, boolean enabled) {
        actor.requireAdmin();
        write(
                () -> {
                    catalog.models(actor.dealerId(), true).stream()
                            .filter(m -> m.id().equals(model))
                            .findFirst()
                            .orElseThrow(ApplicationException::missing);
                    // 先确保关系存在并锁定，审计before值必须来自锁内最新记录。
                    String offer = catalog.ensureOffering(actor.dealerId(), model);
                    var old =
                            catalog.offering(offer, true)
                                    .orElseThrow(ApplicationException::missing);
                    String id = catalog.enableModel(actor.dealerId(), model, enabled);
                    catalog.audit(
                            actor.id(),
                            actor.dealerId(),
                            "MODEL",
                            id,
                            Boolean.toString(old.enabled()),
                            Boolean.toString(enabled),
                            actor.requestId(),
                            clock.instant());
                    return null;
                });
    }

    /** 在本店营业时间内创建整点一小时时段，并记录审计。 */
    public SlotResponse createSlot(ActorContext actor, String model, Instant start, int capacity) {
        actor.requireAdmin();
        return write(
                () -> {
                    // 上下架和排班共同在门店车型行串行化，不跨店接收客户端dealerId。
                    var existingSlots =
                            catalog.slots(actor.dealerId(), model, start, start.plusSeconds(1));
                    if (!existingSlots.isEmpty()) {
                        throw new ApplicationException("SLOT_EXISTS", "该车型此时段已存在");
                    }
                    String offer =
                            catalog.offeringForModel(actor.dealerId(), model)
                                    .orElseThrow(ApplicationException::missing)
                                    .id();
                    var locked =
                            catalog.offering(offer, true)
                                    .orElseThrow(ApplicationException::missing);
                    var range = new TimeRange(start, start.plusSeconds(3600));
                    BookingPolicy.requireSlot(range, locked.businessOpen(), locked.businessClose());
                    var slot =
                            new TestDriveSlot(
                                    UUID.randomUUID().toString(), offer, range, capacity, 0, true);
                    catalog.createSlot(slot);
                    catalog.audit(
                            actor.id(),
                            actor.dealerId(),
                            "SLOT",
                            slot.id(),
                            "",
                            slot.toString(),
                            actor.requestId(),
                            clock.instant());
                    return slotDto(new Catalog.Slot(slot, locked));
                });
    }

    /** 按门店车型→时段加锁，验证容量下限并原子保存变更和审计。 */
    public SlotResponse updateSlot(ActorContext actor, String id, int capacity, boolean open) {
        actor.requireAdmin();
        return write(
                () -> {
                    var first =
                            catalog.slot(id, false)
                                    .filter(s -> s.offering().dealerId().equals(actor.dealerId()))
                                    .orElseThrow(ApplicationException::missing);
                    catalog.offering(first.slot().offeringId(), true)
                            .orElseThrow(ApplicationException::missing);
                    var locked = catalog.slot(id, true).orElseThrow(ApplicationException::missing);
                    var next = locked.slot().change(capacity, open);
                    catalog.saveSlot(next);
                    catalog.audit(
                            actor.id(),
                            actor.dealerId(),
                            "SLOT",
                            id,
                            locked.slot().toString(),
                            next.toString(),
                            actor.requestId(),
                            clock.instant());
                    return slotDto(new Catalog.Slot(next, locked.offering()));
                });
    }

    /** 在当前应用事务中执行写操作，将领域拒绝转换成稳定应用错误。 */
    private <T> T write(Supplier<T> work) {
        try {
            return tx.execute(status -> work.get());
        } catch (RuleViolation e) {
            throw new ApplicationException(e.code(), e.getMessage());
        }
    }

    /** 将门店业务投影转换为公开响应。 */
    private DealerResponse dealerDto(Catalog.Dealer d) {
        return new DealerResponse(
                d.id(),
                d.name(),
                d.city(),
                d.address(),
                d.phone(),
                d.businessOpen(),
                d.businessClose());
    }

    /** 根据上架、开放、容量和时间窗口计算可约状态及可读原因。 */
    private SlotResponse slotDto(Catalog.Slot details) {
        var s = details.slot();
        var o = details.offering();
        String reason = "";
        if (!o.enabled()) {
            reason = "车型已下架";
        } else if (!s.open()) {
            reason = "时段已关闭";
        } else if (s.allocatedCount() >= s.capacity()) {
            reason = "时段已约满";
        } else {
            try {
                BookingPolicy.requireBookable(s.time(), clock.instant());
            } catch (RuleViolation e) {
                reason = e.getMessage();
            }
        }
        return new SlotResponse(
                s.id(),
                o.modelId(),
                o.modelName(),
                s.time().start(),
                s.time().end(),
                s.capacity(),
                s.allocatedCount(),
                s.capacity() - s.allocatedCount(),
                s.open(),
                o.enabled(),
                reason.isEmpty(),
                reason);
    }
}

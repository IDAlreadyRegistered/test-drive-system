package com.shenglang.liu.testdrive.app;

import com.shenglang.liu.testdrive.domain.RuleViolation;
import com.shenglang.liu.testdrive.domain.catalog.CatalogRepository;
import com.shenglang.liu.testdrive.domain.identity.AccountRepository;
import com.shenglang.liu.testdrive.domain.reservation.*;
import com.shenglang.liu.testdrive.client.dto.ApiDtos.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import java.time.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.function.Supplier;
import static com.shenglang.liu.testdrive.domain.reservation.Reservation.Status.*;

/** 预约用例：可信身份、固定锁序、本地事务及对外响应；领域负责时间/状态/名额规则。 */
@Service
@Profile("!skeleton")
public class ReservationApplicationService {
    /**
     * 应用层预约创建命令，身份单独来自可信ActorContext。
     *
     * @param slotId 预约时段ID；它唯一决定门店、车型和试驾时间。
     * @param contactName 联系人，必填且最多30字符。
     * @param contactPhone 联系手机号；列表响应脱敏，授权详情才返回完整值。
     * @param note 可选备注，最多200字符。
     * @param noticeVersion 提交时确认的须知版本，当前为v1。
     * @param noticeAccepted 是否已阅读确认须知。
     * @param requestKey 本客户创建意图的UUID幂等号。
     */
    public record CreateCommand(
            String slotId,
            String contactName,
            String contactPhone,
            String note,
            String noticeVersion,
            boolean noticeAccepted,
            String requestKey) {}

    /**
     * 创建用例结果，区分首次成功与幂等重放。
     *
     * @param reservation 预约领域对象。
     * @param replayed 是否为已成功请求的重放；重放不新增预约或占位。
     */
    public record Created(ReservationResponse reservation, boolean replayed) {}

    /** 账户读取/创建端口；不会把密码散列带到HTTP响应。 */
    private final AccountRepository accounts;

    /** 门店、车型及时段的目录/供给访问能力。 */
    private final CatalogRepository catalog;

    /** 预约用例或持久化端口；负责可信数据范围内的生命周期。 */
    private final ReservationRepository reservations;

    /** 短本地事务模板，保证业务写入与历史/审计原子提交。 */
    private final TransactionTemplate tx;

    /** 服务端可信时钟；测试可替换，领域方法接收显式now。 */
    private final Clock clock;

    /** 过期补偿日志，仅输出资源ID和异常类型。 */
    private static final System.Logger LOG =
            System.getLogger(ReservationApplicationService.class.getName());

    /** 注入用例依赖；需要写入时通过短本地事务组织。 */
    public ReservationApplicationService(
            AccountRepository accounts,
            CatalogRepository catalog,
            ReservationRepository reservations,
            PlatformTransactionManager manager,
            Clock clock) {
        this.accounts = accounts;
        this.catalog = catalog;
        this.reservations = reservations;
        this.clock = clock;
        tx = new TransactionTemplate(manager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    /** 同一客户请求号只绑定一次成功创建；失败整体回滚，重放返回该预约的当前状态。 */
    public Created create(ActorContext actor, CreateCommand raw) {
        actor.requireCustomer();
        CreateCommand command = normalize(raw);
        String hash = hash(command);
        return write(
                () -> {
                    accounts.lock(actor.id())
                            .filter(a -> a.enabled() && a.role().equals("CUSTOMER"))
                            .orElseThrow(
                                    () -> new ApplicationException("UNAUTHENTICATED", "请重新登录"));
                    var previous = reservations.byRequest(actor.id(), command.requestKey());
                    if (previous.isPresent()) {
                        if (!previous.get().requestHash().equals(hash)) {
                            throw new ApplicationException("IDEMPOTENCY_CONFLICT", "请求号已用于其他预约参数");
                        }
                        return new Created(view(previous.get(), clock.instant(), true), true);
                    }
                    var first =
                            catalog.slot(command.slotId(), false)
                                    .orElseThrow(ApplicationException::missing);
                    var offering =
                            catalog.offering(first.slot().offeringId(), true)
                                    .orElseThrow(ApplicationException::missing);
                    var slot =
                            catalog.slot(command.slotId(), true)
                                    .orElseThrow(ApplicationException::missing)
                                    .slot();
                    Instant now = clock.instant();
                    if (!offering.enabled()) {
                        throw new ApplicationException("SLOT_UNAVAILABLE", "车型已下架，请选择其他车型");
                    }
                    BookingPolicy.requireBookable(slot.time(), now);
                    if (reservations.overlaps(actor.id(), slot.time(), now)) {
                        throw new ApplicationException("USER_TIME_CONFLICT", "你已有时间重叠的试驾预约");
                    }
                    var next = slot.allocate();
                    String id = UUID.randomUUID().toString();
                    var reservation =
                            new Reservation(id, actor.id(), slot.id(), PENDING, slot.time());
                    var details =
                            new ReservationRepository.Details(
                                    reservation,
                                    id,
                                    offering.dealerId(),
                                    offering.modelId(),
                                    offering.dealerName(),
                                    offering.modelName(),
                                    offering.address(),
                                    command.contactName(),
                                    command.contactPhone(),
                                    command.note(),
                                    command.noticeVersion(),
                                    command.requestKey(),
                                    hash,
                                    now);
                    catalog.saveSlot(next);
                    reservations.create(details, now);
                    reservations.history(
                            id, null, "PENDING", actor.id(), actor.role(), "提交预约", now);
                    return new Created(view(details, now, true), false);
                });
    }

    /** 先验证角色和归属，再锁定处理；到期待确认优先过期并提交，HTTP层另行提示409。 */
    public ReservationResponse act(ActorContext actor, String id, String action, String reason) {
        var target =
                switch (action) {
                    case "cancel" -> CANCELLED;
                    case "confirm" -> CONFIRMED;
                    case "reject" -> REJECTED;
                    case "complete" -> COMPLETED;
                    case "no-show" -> NO_SHOW;
                    default -> throw new ApplicationException("VALIDATION_ERROR", "不支持的操作");
                };
        if (target == CANCELLED) {
            actor.requireCustomer();
        } else {
            actor.requireAdmin();
        }
        return write(
                () -> {
                    var first = authorized(actor, id);
                    accounts.lock(first.reservation().userId())
                            .orElseThrow(ApplicationException::missing);
                    var initialSlot =
                            catalog.slot(first.reservation().slotId(), false)
                                    .orElseThrow(ApplicationException::missing);
                    catalog.offering(initialSlot.slot().offeringId(), true)
                            .orElseThrow(ApplicationException::missing);
                    var slot =
                            catalog.slot(initialSlot.slot().id(), true)
                                    .orElseThrow(ApplicationException::missing)
                                    .slot();
                    var locked =
                            reservations.find(id, true).orElseThrow(ApplicationException::missing);
                    checkScope(actor, locked);
                    Instant now = clock.instant();
                    Reservation old = locked.reservation();
                    // 到期先落库；不能在同事务过期后抛异常回滚释放，因此返回最终状态，适配层提示已过期。
                    if (old.status() == PENDING && old.effectiveStatus(now) == EXPIRED) {
                        expireLocked(old, slot, now);
                        return view(
                                reservations
                                        .find(id, false)
                                        .orElseThrow(ApplicationException::missing),
                                now,
                                true);
                    }
                    Reservation next = old.transition(target, now, reason);
                    if (old.status() != next.status()) {
                        if (Reservation.releases(next.status())) {
                            catalog.saveSlot(slot.release());
                        }
                        reservations.saveState(next, now);
                        reservations.history(
                                id,
                                old.status().name(),
                                next.status().name(),
                                actor.id(),
                                actor.role(),
                                reason == null ? "" : reason.strip(),
                                now);
                    }
                    return view(
                            reservations.find(id, false).orElseThrow(ApplicationException::missing),
                            now,
                            true);
                });
    }

    /** 验证当前主体的数据范围，返回预约快照和状态历史。 */
    public ReservationResponse detail(ActorContext actor, String id, boolean admin) {
        if (admin) {
            actor.requireAdmin();
        } else {
            actor.requireCustomer();
        }
        var details = authorized(actor, id);
        if (details.reservation().status() == PENDING
                && details.reservation().effectiveStatus(clock.instant()) == EXPIRED) {
            expireOne(id);
        }
        return view(authorized(actor, id), clock.instant(), true);
    }

    /** 按可信客户或门店范围分页查询，必要时补处理当前页到期预约。 */
    public PageResponse<ReservationResponse> list(
            ActorContext actor, boolean admin, String status, LocalDate date, int page, int size) {
        if (admin) {
            actor.requireAdmin();
        } else {
            actor.requireCustomer();
        }
        if (page < 1 || page > 100000 || size < 1 || size > 100) {
            throw new ApplicationException("VALIDATION_ERROR", "分页参数无效");
        }
        if (status != null && !status.isBlank()) {
            try {
                Reservation.Status.valueOf(status);
            } catch (IllegalArgumentException e) {
                throw new ApplicationException("VALIDATION_ERROR", "预约状态无效");
            }
        } else {
            status = null;
        }
        Instant now = clock.instant();
        Instant start = date == null ? null : date.atStartOfDay(BookingPolicy.ZONE).toInstant();
        var f =
                new ReservationRepository.Filter(
                        admin ? null : actor.id(),
                        admin ? actor.dealerId() : null,
                        status,
                        start,
                        start == null ? null : start.plusSeconds(86400),
                        now,
                        (page - 1) * size,
                        size);
        var rows = reservations.list(f);
        for (var d : rows) {
            if (d.reservation().status() == PENDING
                    && d.reservation().effectiveStatus(now) == EXPIRED) {
                expireOne(d.reservation().id());
            }
        }
        return new PageResponse<>(
                reservations.list(f).stream().map(d -> view(d, now, false)).toList(),
                page,
                size,
                reservations.count(f));
    }

    /** 汇总本店指定日期履约量和所有未来待处理量。 */
    public DashboardResponse dashboard(ActorContext actor, LocalDate date) {
        actor.requireAdmin();
        Instant start =
                (date == null ? LocalDate.now(clock.withZone(BookingPolicy.ZONE)) : date)
                        .atStartOfDay(BookingPolicy.ZONE)
                        .toInstant();
        var c =
                reservations.counts(
                        actor.dealerId(), start, start.plusSeconds(86400), clock.instant());
        return new DashboardResponse(c.total(), c.pending(), c.completed(), c.noShow());
    }

    /** 每批扫描最多100条到期预约，逐条独立事务处理，单条失败留待重试。 */
    public void expireDue() {
        for (String id : reservations.due(clock.instant(), 100)) {
            try {
                expireOne(id);
            } catch (RuntimeException error) {
                LOG.log(
                        System.Logger.Level.ERROR,
                        "过期处理失败 id={0}, type={1}",
                        id,
                        error.getClass().getSimpleName());
            }
        }
    }

    /** 锁定客户、门店车型、时段和预约后复核到期状态，重复处理不会多释放。 */
    private void expireOne(String id) {
        write(
                () -> {
                    var first = reservations.find(id, false).orElse(null);
                    if (first == null) {
                        return null;
                    }
                    accounts.lock(first.reservation().userId())
                            .orElseThrow(ApplicationException::missing);
                    var slotInfo =
                            catalog.slot(first.reservation().slotId(), false)
                                    .orElseThrow(ApplicationException::missing);
                    catalog.offering(slotInfo.slot().offeringId(), true)
                            .orElseThrow(ApplicationException::missing);
                    var slot =
                            catalog.slot(slotInfo.slot().id(), true)
                                    .orElseThrow(ApplicationException::missing)
                                    .slot();
                    var old =
                            reservations
                                    .find(id, true)
                                    .orElseThrow(ApplicationException::missing)
                                    .reservation();
                    Instant now = clock.instant();
                    if (old.status() == PENDING && old.effectiveStatus(now) == EXPIRED) {
                        expireLocked(old, slot, now);
                    }
                    return null;
                });
    }

    /** 复用已经持有的锁，在同一事务保存EXPIRED、释放一次并追加SYSTEM历史。 */
    private void expireLocked(Reservation old, TestDriveSlot slot, Instant now) {
        reservations.saveState(old.transition(EXPIRED, now, ""), now);
        catalog.saveSlot(slot.release());
        reservations.history(old.id(), "PENDING", "EXPIRED", "system", "SYSTEM", "开始时间前未获确认", now);
    }

    /** 读取预约并验证当前主体归属，不向无权主体泄漏资源存在性。 */
    private ReservationRepository.Details authorized(ActorContext actor, String id) {
        var d = reservations.find(id, false).orElseThrow(ApplicationException::missing);
        checkScope(actor, d);
        return d;
    }

    /** 客户只能访问本人预约，管理员只能访问本店预约。 */
    private void checkScope(ActorContext actor, ReservationRepository.Details d) {
        boolean allowed =
                actor.role().equals("CUSTOMER")
                        ? d.reservation().userId().equals(actor.id())
                        : actor.role().equals("STORE_ADMIN")
                                && d.dealerId().equals(actor.dealerId());
        if (!allowed) {
            throw ApplicationException.missing();
        }
    }

    /** 转换预约快照；列表脱敏手机号，授权详情附完整号码和历史。 */
    private ReservationResponse view(ReservationRepository.Details d, Instant now, boolean full) {
        var r = d.reservation();
        String phone =
                full
                        ? d.contactPhone()
                        : d.contactPhone().substring(0, 3) + "****" + d.contactPhone().substring(7);
        var history =
                full
                        ? reservations.history(r.id()).stream()
                                .map(
                                        h ->
                                                new HistoryResponse(
                                                        h.fromStatus(),
                                                        h.toStatus(),
                                                        h.actorRole(),
                                                        h.reason(),
                                                        h.createdAt()))
                                .toList()
                        : List.<HistoryResponse>of();
        return new ReservationResponse(
                r.id(),
                d.reservationNo(),
                d.dealerId(),
                d.dealerName(),
                d.dealerAddress(),
                d.modelId(),
                d.modelName(),
                r.time().start(),
                r.time().end(),
                r.effectiveStatus(now).name(),
                d.contactName(),
                phone,
                d.note(),
                d.createdAt(),
                history);
    }

    /** 验证须知与UUID，并规范化联系人、手机号和备注，使幂等摘要保持稳定。 */
    private CreateCommand normalize(CreateCommand c) {
        if (!c.noticeAccepted() || !"v1".equals(c.noticeVersion())) {
            throw new ApplicationException("NOTICE_REQUIRED", "请阅读并同意当前试驾须知");
        }
        try {
            if (!UUID.fromString(c.requestKey()).toString().equalsIgnoreCase(c.requestKey())) {
                throw new IllegalArgumentException();
            }
        } catch (RuntimeException e) {
            throw new ApplicationException("VALIDATION_ERROR", "请提供有效的Idempotency-Key");
        }
        String name = c.contactName() == null ? "" : c.contactName().strip(),
                phone = c.contactPhone() == null ? "" : c.contactPhone().strip(),
                note = c.note() == null ? "" : c.note().strip();
        if (c.slotId() == null
                || name.isEmpty()
                || name.length() > 30
                || !phone.matches("1[0-9]{10}")
                || note.length() > 200) {
            throw new ApplicationException("VALIDATION_ERROR", "请检查联系人、手机号与备注");
        }
        return new CreateCommand(
                c.slotId(),
                name,
                phone,
                note,
                c.noticeVersion(),
                true,
                c.requestKey().toLowerCase(Locale.ROOT));
    }

    /** 计算长度前缀编码后的SHA-256摘要，绑定同一次创建意图的规范化参数。 */
    private String hash(CreateCommand c) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            for (String value :
                    List.of(
                            c.slotId(),
                            c.contactName(),
                            c.contactPhone(),
                            c.note(),
                            c.noticeVersion())) {
                byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
                digest.update((bytes.length + ":").getBytes(StandardCharsets.US_ASCII));
                digest.update(bytes);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 在当前应用事务中执行写操作，将领域拒绝转换成稳定应用错误。 */
    private <T> T write(Supplier<T> work) {
        try {
            return tx.execute(status -> work.get());
        } catch (RuleViolation e) {
            throw new ApplicationException(e.code(), e.getMessage());
        }
    }
}

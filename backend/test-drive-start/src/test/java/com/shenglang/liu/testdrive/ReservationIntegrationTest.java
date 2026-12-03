package com.shenglang.liu.testdrive;

import com.shenglang.liu.testdrive.app.*;
import com.shenglang.liu.testdrive.domain.identity.*;
import com.shenglang.liu.testdrive.domain.catalog.CatalogRepository;
import com.shenglang.liu.testdrive.domain.reservation.ReservationRepository;
import com.shenglang.liu.testdrive.infrastructure.bootstrap.DemoInitializer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.transaction.PlatformTransactionManager;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Import(ReservationIntegrationTest.TimeConfiguration.class)
@EnabledIfEnvironmentVariable(named = "APP_TEST_DATABASE_URL", matches = "jdbc:mysql:.*")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ReservationIntegrationTest {
    /** 固定测试试驾开始时刻，避免用例受机器时间影响。 */
    /** 固定用例当前时刻，便于覆盖未来窗口与到期边界。 */
    static final Instant NOW = Instant.parse("2026-12-03T02:00:00Z"),
            START = NOW.plusSeconds(86400);

    static class MutableClock extends Clock {
        /** 可原子调整的测试时刻，多个竞争线程读取同一时间基线。 */
        final AtomicReference<Instant> now = new AtomicReference<>(NOW);

        /** 固定测试时钟的默认时区为UTC。 */
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        /** 返回指定时区下当前测试时刻的固定视图。 */
        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant(), zone);
        }

        /** 读取可控的当前测试时刻，不依赖系统时间。 */
        @Override
        public Instant instant() {
            return now.get();
        }
    }

    @TestConfiguration
    static class TimeConfiguration {
        /** 提供可控时钟，覆盖开始/结束边界而不修改机器时间。 */
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock();
        }
    }

    /** 将隔离测试库配置注入Spring测试上下文。 */
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        DatabaseTestSupport.configure(registry);
    }

    /** 直接SQL访问，仅用于初始化或隔离数据库测试。 */
    @Autowired JdbcTemplate jdbc;

    /** 测试使用的真实数据库事务管理器。 */
    @Autowired PlatformTransactionManager manager;

    /** 隔离测试中创建虚构身份使用的密码编码端口。 */
    @Autowired PasswordHasher passwords;

    /** 当前入口依赖的应用用例，Controller不直接访问Mapper。 */
    @Autowired ReservationApplicationService service;

    /** 门店、车型及时段的目录/供给访问能力。 */
    @Autowired CatalogApplicationService catalog;

    /** 服务端可信时钟；测试可替换，领域方法接收显式now。 */
    @Autowired MutableClock clock;

    /** 真实账户端口，用于验证账户行锁和失败事务。 */
    @Autowired AccountRepository accountRepository;

    /** 真实供给端口；仅审计失败场景替换特定方法。 */
    @Autowired CatalogRepository catalogRepository;

    /** 真实预约端口；仅历史失败场景替换特定方法。 */
    @Autowired ReservationRepository reservationRepository;

    /** 当前测试集共享的虚构密码散列，不是业务幂等摘要。 */
    String hash;

    /** 当前用例独立门店ID。 */
    String dealer;

    /** 当前用例独立门店车型关系ID。 */
    String offering;

    /** 当前用例独立时段ID。 */
    String slot;

    /** 当前用例的虚构客户身份。 */
    ActorContext customer;

    /** 当前用例的本店虚构管理员身份。 */
    ActorContext admin;

    /** 补齐测试依赖的演示目录并准备虚构密码散列，不连接业务库。 */
    @BeforeAll
    void seed() {
        new DemoInitializer(jdbc, manager, UUID.randomUUID().toString())
                .run(new DefaultApplicationArguments());
        hash = passwords.hash(UUID.randomUUID().toString());
    }

    /** 为每个用例建立独立门店、时段与身份，并恢复固定测试时刻。 */
    @BeforeEach
    void fixture() {
        clock.now.set(NOW);
        dealer = id();
        offering = id();
        slot = id();
        jdbc.update(
                "INSERT INTO dealer VALUES(?,?,?,?,?,?,?)",
                dealer,
                "测试店",
                "南京",
                "虚构测试地址",
                "4000000000",
                "09:00:00",
                "18:00:00");
        jdbc.update("INSERT INTO dealer_model VALUES(?,?,?,TRUE)", offering, dealer, "model-x3");
        jdbc.update(
                "INSERT INTO test_drive_slot VALUES(?,?,?,?,1,0,TRUE)",
                slot,
                offering,
                java.sql.Timestamp.from(START),
                java.sql.Timestamp.from(START.plusSeconds(3600)));
        customer = account("CUSTOMER", null);
        admin = account("STORE_ADMIN", dealer);
    }

    /** 生成互不冲突的测试资源ID，使测试不依赖执行顺序。 */
    String id() {
        return UUID.randomUUID().toString();
    }

    /** 建立当前用例的虚构身份，不能作为生产管理员创建入口。 */
    ActorContext account(String role, String store) {
        String id = id();
        jdbc.update("INSERT INTO account VALUES(?,?,?,?,?,TRUE)", id, id, hash, role, store);
        return new ActorContext(id, id, role, store, id());
    }

    /** 构造合法预约命令并由调用者指定时段和幂等号。 */
    ReservationApplicationService.CreateCommand command(String slotId, String key) {
        return new ReservationApplicationService.CreateCommand(
                slotId, "测试客户", "13800000000", "", "v1", true, key);
    }

    /** 使用当前用例时段为虚构客户提交真实应用用例并返回预约ID。 */
    String create(ActorContext who) {
        return service.create(who, command(slot, id())).reservation().id();
    }

    /** 读取当前测试时段的真实数据库分配量。 */
    int allocated() {
        return jdbc.queryForObject(
                "SELECT allocated_count FROM test_drive_slot WHERE id=?", Integer.class, slot);
    }

    /** 验证创建重放、快照不被改名影响、正常完成及终态守卫。 */
    @Test
    void happyPathReplayHistorySnapshotsAndTerminalGuard() {
        String key = id();
        var result = service.create(customer, command(slot, key));
        String id = result.reservation().id();
        assertThat(result.replayed()).isFalse();
        assertThat(service.create(customer, command(slot, key)).reservation().id()).isEqualTo(id);
        assertThat(allocated()).isEqualTo(1);
        var different =
                new ReservationApplicationService.CreateCommand(
                        slot, "别的客户", "13800000000", "", "v1", true, key);
        assertThatThrownBy(() -> service.create(customer, different))
                .isInstanceOf(ApplicationException.class)
                .extracting("code")
                .isEqualTo("IDEMPOTENCY_CONFLICT");
        jdbc.update("UPDATE dealer SET name='已改名' WHERE id=?", dealer);
        assertThat(service.act(admin, id, "confirm", "").dealerName()).isEqualTo("测试店");
        service.act(admin, id, "confirm", "");
        clock.now.set(START);
        assertThat(service.act(admin, id, "complete", "").status()).isEqualTo("COMPLETED");
        service.act(admin, id, "complete", "");
        assertThat(service.detail(customer, id, false).history()).hasSize(3);
        assertThat(allocated()).isEqualTo(1);
        assertThatThrownBy(() -> service.act(customer, id, "cancel", ""))
                .isInstanceOf(ApplicationException.class);
    }

    /** 20个客户竞争容量1，数据库最终只能有一笔预约和一份分配。 */
    @Test
    void twentyUsersCompeteForLastPlace() throws Exception {
        List<Supplier<String>> jobs = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            var user = account("CUSTOMER", null);
            jobs.add(() -> create(user));
        }
        var results = race(jobs);
        assertThat(results.stream().filter(s -> s.equals("OK")).count()).isEqualTo(1);
        assertThat(results.stream().filter(s -> s.equals("SLOT_FULL")).count()).isEqualTo(19);
        assertThat(allocated()).isEqualTo(1);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT COUNT(*) FROM reservation WHERE slot_id=?",
                                Integer.class,
                                slot))
                .isEqualTo(1);
    }

    /** 同一客户跨店并发预约重叠时段，只能有一笔成功。 */
    @Test
    void sameUserCannotWinTwoOverlappingSlots() throws Exception {
        String otherDealer = id(), otherOffer = id(), other = id();
        jdbc.update(
                "INSERT INTO dealer VALUES(?,?,?,?,?,?,?)",
                otherDealer,
                "另一门店",
                "上海",
                "虚构测试地址",
                "4000000000",
                "09:00:00",
                "18:00:00");
        jdbc.update(
                "INSERT INTO dealer_model VALUES(?,?,?,TRUE)", otherOffer, otherDealer, "model-x3");
        jdbc.update(
                "INSERT INTO test_drive_slot VALUES(?,?,?,?,1,0,TRUE)",
                other,
                otherOffer,
                java.sql.Timestamp.from(START),
                java.sql.Timestamp.from(START.plusSeconds(3600)));
        var results =
                race(
                        List.of(
                                () ->
                                        service.create(customer, command(slot, id()))
                                                .reservation()
                                                .id(),
                                () ->
                                        service.create(customer, command(other, id()))
                                                .reservation()
                                                .id()));
        assertThat(results.stream().filter("OK"::equals).count()).isEqualTo(1);
        assertThat(results).contains("USER_TIME_CONFLICT");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT SUM(allocated_count) FROM test_drive_slot WHERE id IN (?,?)",
                                Integer.class,
                                slot,
                                other))
                .isEqualTo(1);
    }

    /** 验证同一客户可以连续预约半开区间相邻的时段。 */
    @Test
    void adjacentAppointmentsAreAllowed() {
        create(customer);
        String next = id();
        jdbc.update(
                "INSERT INTO test_drive_slot VALUES(?,?,?,?,1,0,TRUE)",
                next,
                offering,
                java.sql.Timestamp.from(START.plusSeconds(3600)),
                java.sql.Timestamp.from(START.plusSeconds(7200)));
        assertThat(service.create(customer, command(next, id())).reservation().status())
                .isEqualTo("PENDING");
    }

    /** 验证缩容与提交竞争后的分配量始终不超过容量。 */
    @Test
    void reducingCapacityRacesSafelyWithBookings() throws Exception {
        catalog.updateSlot(admin, slot, 2, true);
        var other = account("CUSTOMER", null);
        race(
                List.of(
                        () -> create(customer),
                        () -> create(other),
                        () -> catalog.updateSlot(admin, slot, 1, true).id()));
        int capacity =
                jdbc.queryForObject(
                        "SELECT capacity FROM test_drive_slot WHERE id=?", Integer.class, slot);
        int count =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM reservation WHERE slot_id=?", Integer.class, slot);
        assertThat(allocated()).isEqualTo(count).isLessThanOrEqualTo(capacity).isPositive();
    }

    /** 验证重复取消不重复释放，释放后其他客户能够预约。 */
    @Test
    void cancellationIsOnceOnlyAndFreesCapacity() {
        String id = create(customer);
        service.act(customer, id, "cancel", "");
        service.act(customer, id, "cancel", "");
        assertThat(allocated()).isZero();
        assertThat(service.detail(customer, id, false).history()).hasSize(2);
        assertThat(create(account("CUSTOMER", null))).isNotEmpty();
        assertThat(allocated()).isEqualTo(1);
    }

    /** 验证过期补偿、筛选、总数和概览采用相同有效状态。 */
    @Test
    void expiryRecoveryAndPaginationUseSameEffectiveState() {
        String id = create(customer);
        clock.now.set(START);
        var page = service.list(admin, true, "EXPIRED", null, 1, 20);
        assertThat(page.total()).isEqualTo(1);
        assertThat(page.items()).hasSize(1);
        service.expireDue();
        service.expireDue();
        assertThat(allocated()).isZero();
        assertThat(service.detail(customer, id, false).history()).hasSize(2);
        assertThat(service.dashboard(admin, LocalDate.of(2026, 12, 4)).pending()).isZero();
    }

    /** 验证跨客户/门店统一404，容量不能低于分配量。 */
    @Test
    void rejectsCrossAccountAndCrossStoreAndCapacityUnderflow() {
        String id = create(customer);
        assertThatThrownBy(() -> service.detail(account("CUSTOMER", null), id, false))
                .isInstanceOf(ApplicationException.class)
                .extracting("code")
                .isEqualTo("RESOURCE_NOT_FOUND");
        var stranger = new ActorContext("other", "other", "STORE_ADMIN", "other", id());
        assertThatThrownBy(() -> service.act(stranger, id, "confirm", ""))
                .isInstanceOf(ApplicationException.class)
                .extracting("code")
                .isEqualTo("RESOURCE_NOT_FOUND");
        assertThatThrownBy(() -> catalog.updateSlot(admin, slot, 0, true))
                .isInstanceOf(ApplicationException.class);
        assertThatThrownBy(() -> catalog.updateSlot(stranger, slot, 1, false))
                .isInstanceOf(ApplicationException.class)
                .extracting("code")
                .isEqualTo("RESOURCE_NOT_FOUND");
    }

    /** 验证关闭/下架阻止新预约，已接受预约仍可确认。 */
    @Test
    void closingAndDelistingPreventNewBookingsWithoutCancellingOldOnes() {
        String id = create(customer);
        catalog.updateSlot(admin, slot, 2, false);
        assertThatThrownBy(() -> create(account("CUSTOMER", null)))
                .isInstanceOf(ApplicationException.class)
                .extracting("code")
                .isEqualTo("SLOT_UNAVAILABLE");
        catalog.updateSlot(admin, slot, 2, true);
        catalog.enableModel(admin, "model-x3", false);
        assertThatThrownBy(() -> create(account("CUSTOMER", null)))
                .isInstanceOf(ApplicationException.class)
                .extracting("code")
                .isEqualTo("SLOT_UNAVAILABLE");
        assertThat(service.act(admin, id, "confirm", "").status()).isEqualTo("CONFIRMED");
    }

    /** 在历史端口注入失败，验证真实名额/预约/成功请求号一起回滚。 */
    @Test
    void historyFailureRollsBackSlotReservationAndIdempotency() {
        // 只在历史写入端口注入失败，名额/预约/事务均使用真实MySQL，不要求测试账户拥有SUPER权限。
        var broken =
                (ReservationRepository)
                        java.lang.reflect.Proxy.newProxyInstance(
                                getClass().getClassLoader(),
                                new Class<?>[] {ReservationRepository.class},
                                (proxy, method, args) -> {
                                    if (method.getName().equals("history")
                                            && method.getParameterCount() == 7) {
                                        throw new IllegalStateException("测试历史写入失败");
                                    }
                                    try {
                                        return method.invoke(reservationRepository, args);
                                    } catch (java.lang.reflect.InvocationTargetException e) {
                                        throw e.getCause();
                                    }
                                });
        var failing =
                new ReservationApplicationService(
                        accountRepository, catalogRepository, broken, manager, clock);
        String key = id();
        assertThatThrownBy(() -> failing.create(customer, command(slot, key)))
                .isInstanceOf(RuntimeException.class);
        assertThat(allocated()).isZero();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT COUNT(*) FROM reservation WHERE user_id=?",
                                Integer.class,
                                customer.id()))
                .isZero();
        assertThat(service.create(customer, command(slot, key)).replayed()).isFalse();
    }

    /** 验证门店确认与客户取消竞争后状态、历史和容量一致。 */
    @Test
    void confirmAndCancelRaceKeepsCapacityAndHistoryConsistent() throws Exception {
        String id = create(customer);
        race(
                List.of(
                        () -> service.act(admin, id, "confirm", "").id(),
                        () -> service.act(customer, id, "cancel", "").id()));
        assertThat(service.detail(customer, id, false).status()).isEqualTo("CANCELLED");
        assertThat(allocated()).isZero();
    }

    /** 验证完成与未到店并发时只允许一个终态成功且不释放历史名额。 */
    @Test
    void completedAndNoShowRaceHasOneWinner() throws Exception {
        String id = create(customer);
        service.act(admin, id, "confirm", "");
        clock.now.set(START.plusSeconds(4500));
        var results =
                race(
                        List.of(
                                () -> service.act(admin, id, "complete", "").id(),
                                () -> service.act(admin, id, "no-show", "").id()));
        assertThat(results.stream().filter("OK"::equals).count()).isEqualTo(1);
        assertThat(service.detail(customer, id, false).history()).hasSize(3);
        assertThat(allocated()).isEqualTo(1);
    }

    /** 验证相同客户/请求号并发重放只创建一笔并分配一次。 */
    @Test
    void concurrentIdenticalRequestsShareOneReservationAndOneAllocation() throws Exception {
        String key = id();
        var results =
                race(
                        List.of(
                                () ->
                                        service.create(customer, command(slot, key))
                                                .reservation()
                                                .id(),
                                () ->
                                        service.create(customer, command(slot, key))
                                                .reservation()
                                                .id()));
        assertThat(results).containsOnly("OK");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT COUNT(*) FROM reservation WHERE user_id=?",
                                Integer.class,
                                customer.id()))
                .isEqualTo(1);
        assertThat(allocated()).isEqualTo(1);
    }

    /** 验证关闭/下架与创建竞争符合事务顺序，已接受预约不被撤销。 */
    @Test
    void closingOrDelistingRacesWithCreationWithoutCancellingAcceptedBookings() throws Exception {
        for (boolean delist : List.of(false, true)) {
            catalog.enableModel(admin, "model-x3", true);
            catalog.updateSlot(admin, slot, 1, true);
            race(
                    List.of(
                            () -> create(customer),
                            () -> {
                                if (delist) {
                                    catalog.enableModel(admin, "model-x3", false);
                                } else {
                                    catalog.updateSlot(admin, slot, 1, false);
                                }
                                return slot;
                            }));
            var page = service.list(customer, false, null, null, 1, 20);
            var pending = page.items().stream().filter(r -> r.status().equals("PENDING")).toList();
            assertThat(allocated()).isEqualTo(pending.size());
            assertThat(pending).hasSizeLessThanOrEqualTo(1);
            assertThatThrownBy(() -> create(account("CUSTOMER", null)))
                    .isInstanceOf(ApplicationException.class)
                    .extracting("code")
                    .isEqualTo("SLOT_UNAVAILABLE");
            for (var row : pending) {
                service.act(customer, row.id(), "cancel", "");
            }
        }
    }

    /** 验证到期操作与扫描竞争只释放一次，并留下SYSTEM过期历史。 */
    @Test
    void expiredActionsCommitReleaseEvenWhenConfirmationIsNoLongerAllowed() throws Exception {
        String id = create(customer);
        clock.now.set(START);
        race(
                List.of(
                        () -> service.act(admin, id, "confirm", "").id(),
                        () -> {
                            service.expireDue();
                            return id;
                        }));
        assertThat(service.detail(customer, id, false).status()).isEqualTo("EXPIRED");
        assertThat(allocated()).isZero();
        assertThat(service.detail(customer, id, false).history())
                .extracting(h -> h.toStatus())
                .containsExactly("PENDING", "EXPIRED");
        assertThat(service.detail(customer, id, false).history().get(1).actorRole())
                .isEqualTo("SYSTEM");
    }

    /** 验证拒绝原因、重复释放保护及相同时间戳下的历史顺序。 */
    @Test
    void rejectRequiresReasonAndReleasesOnlyOnceWithStableHistoryOrdering() {
        String id = create(customer);
        assertThatThrownBy(() -> service.act(admin, id, "reject", ""))
                .isInstanceOf(ApplicationException.class)
                .extracting("code")
                .isEqualTo("VALIDATION_ERROR");
        assertThat(allocated()).isEqualTo(1);
        service.act(admin, id, "reject", "门店临时调整");
        service.act(admin, id, "reject", "门店临时调整");
        assertThat(allocated()).isZero();
        assertThat(service.detail(customer, id, false).history())
                .extracting(h -> h.toStatus())
                .containsExactly("PENDING", "REJECTED");
        String another = create(customer);
        service.act(admin, another, "confirm", "");
        service.act(customer, another, "cancel", "");
        assertThat(service.detail(customer, another, false).history())
                .extracting(h -> h.toStatus())
                .containsExactly("PENDING", "CONFIRMED", "CANCELLED");
    }

    /** 在审计端口注入失败，验证容量和开放状态一起回滚。 */
    @Test
    void resourceAuditFailureRollsBackCapacityAndOpenState() {
        var broken =
                (CatalogRepository)
                        java.lang.reflect.Proxy.newProxyInstance(
                                getClass().getClassLoader(),
                                new Class<?>[] {CatalogRepository.class},
                                (proxy, method, args) -> {
                                    if (method.getName().equals("audit")) {
                                        throw new IllegalStateException("测试资源审计写入失败");
                                    }
                                    try {
                                        return method.invoke(catalogRepository, args);
                                    } catch (java.lang.reflect.InvocationTargetException e) {
                                        throw e.getCause();
                                    }
                                });
        var failing = new CatalogApplicationService(broken, manager, clock);
        assertThatThrownBy(() -> failing.updateSlot(admin, slot, 2, false))
                .isInstanceOf(IllegalStateException.class);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT capacity FROM test_drive_slot WHERE id=?",
                                Integer.class,
                                slot))
                .isEqualTo(1);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT open FROM test_drive_slot WHERE id=?", Boolean.class, slot))
                .isTrue();
    }

    /** 验证新车型关系建立及并发上下架审计记录真实before值。 */
    @Test
    void newModelRelationAndConcurrentTogglesAuditTheActualPriorState() throws Exception {
        String model = id();
        jdbc.update("INSERT INTO vehicle_model VALUES(?,?,?,NULL)", model, "新测试车型", "虚构车型");
        catalog.enableModel(admin, model, true);
        assertThat(catalogRepository.offeringForModel(dealer, model).orElseThrow().enabled())
                .isTrue();
        race(
                List.of(
                        () -> {
                            catalog.enableModel(admin, model, false);
                            return model;
                        },
                        () -> {
                            catalog.enableModel(admin, model, false);
                            return model;
                        }));
        String resource = catalogRepository.offeringForModel(dealer, model).orElseThrow().id();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT COUNT(*) FROM operation_audit WHERE resource_id=? AND before_value='true' AND after_value='false'",
                                Integer.class,
                                resource))
                .isEqualTo(1);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT COUNT(*) FROM operation_audit WHERE resource_id=? AND before_value='false' AND after_value='false'",
                                Integer.class,
                                resource))
                .isEqualTo(1);
    }

    /** 让独立线程在同一起跑屏障后执行真实事务，收集结果并限制等待时间。 */
    List<String> race(List<Supplier<String>> work) throws Exception {
        CountDownLatch ready = new CountDownLatch(work.size()), go = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(work.size())) {
            var futures =
                    work.stream()
                            .map(
                                    task ->
                                            pool.submit(
                                                    () -> {
                                                        ready.countDown();
                                                        if (!go.await(10, TimeUnit.SECONDS)) {
                                                            throw new IllegalStateException("起跑超时");
                                                        }
                                                        try {
                                                            task.get();
                                                            return "OK";
                                                        } catch (ApplicationException e) {
                                                            return e.code();
                                                        }
                                                    }))
                            .toList();
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            List<String> results = new ArrayList<>();
            for (var future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        }
    }
}

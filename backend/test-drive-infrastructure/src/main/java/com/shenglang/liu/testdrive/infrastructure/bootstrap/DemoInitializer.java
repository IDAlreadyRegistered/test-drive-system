package com.shenglang.liu.testdrive.infrastructure.bootstrap;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.*;
import java.util.UUID;

/** 只初始化缺失的dev资源，不重置账户密码、预约或已有时段名额。 */
@Component
@Profile("dev & !prod & !test & !skeleton")
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoInitializer implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final String password;

    public DemoInitializer(JdbcTemplate jdbc, org.springframework.transaction.PlatformTransactionManager manager,
                           @Value("${app.demo.password}") String password) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(manager);
        if (password.length() < 12) throw new IllegalArgumentException("演示密码至少12位");
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        tx.executeWithoutResult(status -> initialize());
    }

    private void initialize() {
        String hash = new BCryptPasswordEncoder(12).encode(password);
        for (String city : new String[]{"nanjing", "shanghai"}) {
            String dealer = "dealer-" + city;
            insertIfMissing("dealer", dealer, "INSERT INTO dealer VALUES (?,?,?,?,?,?,?)", dealer,
                    city.equals("nanjing") ? "南京悦行体验中心" : "上海悦行体验中心",
                    city.equals("nanjing") ? "南京" : "上海", "演示路88号（虚构地址）", "400-000-0000", "09:00:00", "18:00:00");
            insertIfMissing("account", "admin-" + city, "INSERT INTO account VALUES (?,?,?,?,?,TRUE)",
                    "admin-" + city, "admin-" + city, hash, "STORE_ADMIN", dealer);
            for (String model : new String[]{"x3", "i3"}) {
                insertIfMissing("vehicle_model", "model-" + model, "INSERT INTO vehicle_model VALUES (?,?,?,NULL)",
                        "model-" + model, model.toUpperCase(), model.equals("x3") ? "探索城市与远方的驾驶体验" : "感受纯电出行的安静与从容");
                String offer = city + "-" + model;
                insertIfMissing("dealer_model", offer, "INSERT INTO dealer_model VALUES (?,?,?,TRUE)", offer, dealer, "model-" + model);
                LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
                var hours = jdbc.queryForMap("SELECT business_open,business_close FROM dealer WHERE id=?", dealer);
                LocalTime opening = LocalTime.parse(hours.get("business_open").toString());
                LocalTime closing = LocalTime.parse(hours.get("business_close").toString());
                for (int day = 0; day < 14; day++) {
                    for (int hour : new int[]{9,10,11,13,14,15,16,17}) {
                        if (LocalTime.of(hour, 0).isBefore(opening) || LocalTime.of(hour + 1, 0).isAfter(closing)) continue;
                        Instant start = today.plusDays(day).atTime(hour, 0).atZone(ZoneId.of("Asia/Shanghai")).toInstant();
                        String slot = UUID.nameUUIDFromBytes((offer + start).getBytes(StandardCharsets.UTF_8)).toString();
                        insertIfMissing("test_drive_slot", slot, "INSERT INTO test_drive_slot VALUES (?,?,?,?,2,0,TRUE)",
                                slot, offer, Timestamp.from(start), Timestamp.from(start.plusSeconds(3600)));
                    }
                }
            }
        }
        insertIfMissing("account", "customer-demo", "INSERT INTO account VALUES (?,?,?,?,NULL,TRUE)",
                "customer-demo", "customer-demo", hash, "CUSTOMER");
    }

    private void insertIfMissing(String table, String id, String sql, Object... args) {
        // table来自本类固定常量，不接收HTTP或外部配置输入；避免INSERT IGNORE掩盖其他约束错误。
        if (jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE id=?", Integer.class, id) == 0) {
            jdbc.update(sql, args);
        }
    }
}

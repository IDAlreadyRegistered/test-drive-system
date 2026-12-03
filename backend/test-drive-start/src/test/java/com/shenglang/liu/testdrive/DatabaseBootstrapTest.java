package com.shenglang.liu.testdrive;

import com.shenglang.liu.testdrive.infrastructure.bootstrap.DemoInitializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.transaction.PlatformTransactionManager;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "APP_TEST_DATABASE_URL", matches = "jdbc:mysql:.*")
class DatabaseBootstrapTest {
    /** 将隔离测试库配置注入Spring测试上下文。 */
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        DatabaseTestSupport.configure(properties);
    }

    /** 直接SQL访问，仅用于初始化或隔离数据库测试。 */
    @Autowired JdbcTemplate jdbc;

    /** 测试使用的真实数据库事务管理器。 */
    @Autowired PlatformTransactionManager manager;

    /** 验证真实MySQL迁移及重复初始化保留已有密码、容量、关闭状态和营业时间。 */
    @Test
    void migrationsAndRepeatedSeedPreserveExistingResources() {
        var args = new DefaultApplicationArguments();
        var initializer = new DemoInitializer(jdbc, manager, UUID.randomUUID().toString());
        initializer.run(args);
        int count = jdbc.queryForObject("SELECT COUNT(*) FROM test_drive_slot", Integer.class);
        String hash =
                jdbc.queryForObject(
                        "SELECT password_hash FROM account WHERE id='customer-demo'", String.class);
        String slot =
                jdbc.queryForObject(
                        "SELECT id FROM test_drive_slot ORDER BY start_at,id LIMIT 1",
                        String.class);
        jdbc.update("UPDATE test_drive_slot SET capacity=3,open=FALSE WHERE id=?", slot);
        initializer.run(args);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT COUNT(*) FROM dealer WHERE id IN ('dealer-nanjing','dealer-shanghai')",
                                Integer.class))
                .isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM test_drive_slot", Integer.class))
                .isEqualTo(count);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT password_hash FROM account WHERE id='customer-demo'",
                                String.class))
                .isEqualTo(hash);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT capacity FROM test_drive_slot WHERE id=?",
                                Integer.class,
                                slot))
                .isEqualTo(3);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT open FROM test_drive_slot WHERE id=?", Boolean.class, slot))
                .isFalse();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT COUNT(*) FROM flyway_schema_history WHERE success=1",
                                Integer.class))
                .isEqualTo(1);
        assertThatThrownBy(
                        () ->
                                jdbc.update(
                                        "UPDATE test_drive_slot SET allocated_count=capacity+1 WHERE id=?",
                                        slot))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
    }
}

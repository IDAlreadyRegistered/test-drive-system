package com.shenglang.liu.testdrive;

import org.springframework.test.context.DynamicPropertyRegistry;
import java.net.URI;

/** 只接受显式隔离的MySQL测试库；从不清理业务数据。 */
final class DatabaseTestSupport {
    /** 工具类不允许实例化。 */
    private DatabaseTestSupport() {}

    /** 校验显式MySQL测试库以_test结尾且不同于业务库，再绑定测试数据源。 */
    static void configure(DynamicPropertyRegistry registry) {
        String url = System.getenv("APP_TEST_DATABASE_URL");
        if (url == null || !url.startsWith("jdbc:mysql://")) {
            throw new IllegalStateException("需要独立MySQL测试库");
        }
        String database = URI.create(url.substring(5)).getPath();
        if (!database.matches("/[a-zA-Z0-9_]+_test")) {
            throw new IllegalStateException("测试库名称必须以_test结尾");
        }
        String business = System.getenv("APP_DATABASE_URL");
        if (business != null && business.split("\\?", 2)[0].equals(url.split("\\?", 2)[0])) {
            throw new IllegalStateException("测试库与业务库不能相同");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add(
                "spring.datasource.username", () -> System.getenv("APP_TEST_DATABASE_USERNAME"));
        registry.add(
                "spring.datasource.password", () -> System.getenv("APP_TEST_DATABASE_PASSWORD"));
    }
}

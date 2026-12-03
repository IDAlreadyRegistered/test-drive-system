package com.shenglang.liu.testdrive;

import com.fasterxml.jackson.databind.*;
import com.shenglang.liu.testdrive.app.AccountApplicationService;
import com.shenglang.liu.testdrive.domain.identity.PasswordHasher;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.time.*;
import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "APP_TEST_DATABASE_URL", matches = "jdbc:mysql:.*")
class HttpSecurityIntegrationTest {
    /** 将隔离测试库配置注入Spring测试上下文。 */
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        DatabaseTestSupport.configure(registry);
    }

    /** Spring HTTP测试入口，实际经过Controller和安全过滤链。 */
    @Autowired MockMvc mvc;

    /** JSON序列化器，使用应用统一配置。 */
    @Autowired ObjectMapper json;

    /** 直接SQL访问，仅用于初始化或隔离数据库测试。 */
    @Autowired JdbcTemplate jdbc;

    /** 密码编码端口，复用框架BCrypt能力。 */
    @Autowired PasswordHasher hasher;

    /** 账户读取/创建端口；不会把密码散列带到HTTP响应。 */
    @Autowired AccountApplicationService accounts;

    /** 仅隔离测试库使用的虚构密码，不作为演示或生产凭据。 */
    static final String PASSWORD = "Only-for-isolated-test-123";

    /** 生成互不冲突的测试资源ID，使测试不依赖执行顺序。 */
    String id() {
        return UUID.randomUUID().toString();
    }

    /** 使用真实JDBC Session Cookie与GET /csrf返回的令牌，不通过测试后处理器绕过认证/CSRF。 */
    class Browser {
        /** 当前虚拟浏览器保存的真实JDBC Session Cookie。 */
        final Map<String, Cookie> cookies = new HashMap<>();

        /** 最近一次从实际CSRF端点取得的令牌。 */
        String token;

        /** 当前CSRF令牌对应的框架请求头名称。 */
        String header;

        /** 使用真实JDBC Session Cookie发出HTTP请求并保存响应中的会话变化。 */
        ResultActions send(MockHttpServletRequestBuilder request) throws Exception {
            if (!cookies.isEmpty()) {
                request.cookie(cookies.values().toArray(Cookie[]::new));
            }
            ResultActions result = mvc.perform(request);
            for (Cookie cookie : result.andReturn().getResponse().getCookies()) {
                if (cookie.getMaxAge() == 0) {
                    cookies.remove(cookie.getName());
                } else {
                    cookies.put(cookie.getName(), cookie);
                }
            }
            return result;
        }

        /** 从真实端点刷新令牌及Cookie，不通过测试工具绕过CSRF。 */
        void csrf() throws Exception {
            JsonNode body =
                    json.readTree(
                            send(get("/api/v1/auth/csrf"))
                                    .andExpect(status().isOk())
                                    .andReturn()
                                    .getResponse()
                                    .getContentAsString());
            token = body.get("token").asText();
            header = body.get("headerName").asText();
        }

        /** 先取得真实CSRF令牌，再通过表单登录，不使用测试身份后门。 */
        ResultActions login(String username, String password) throws Exception {
            csrf();
            return send(
                    post("/api/v1/auth/login")
                            .header(header, token)
                            .param("username", username)
                            .param("password", password));
        }
    }

    /** 验证真实CSRF注册/登录、强制客户角色、会话轮换、JDBC持久化与退出。 */
    @Test
    void registrationLoginSessionRotationAndLogoutUseRealCsrfAndJdbcSession() throws Exception {
        var browser = new Browser();
        String username = "u" + id();
        browser.send(post("/api/v1/auth/register").contentType("application/json").content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        browser.csrf();
        String before = browser.cookies.get("SESSION").getValue();
        browser.send(
                        post("/api/v1/auth/register")
                                .header(browser.header, browser.token)
                                .contentType("application/json")
                                .content(
                                        json.writeValueAsString(
                                                Map.of(
                                                        "username",
                                                        username,
                                                        "password",
                                                        PASSWORD,
                                                        "role",
                                                        "STORE_ADMIN",
                                                        "dealerId",
                                                        "dealer-nanjing"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.dealerId").isEmpty());
        browser.login(username, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username));
        assertThat(browser.cookies.get("SESSION").getValue()).isNotEqualTo(before);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT COUNT(*) FROM SPRING_SESSION WHERE PRINCIPAL_NAME=?",
                                Integer.class,
                                username))
                .isPositive();
        browser.send(get("/api/v1/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
        browser.csrf();
        browser.send(post("/api/v1/auth/logout").header(browser.header, browser.token))
                .andExpect(status().isNoContent());
        browser.send(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.requestId").isNotEmpty());
    }

    /** 验证错误凭据一致提示，以及BCrypt输入的UTF-8字节上限。 */
    @Test
    void wrongCredentialsAndUtf8PasswordLimitHaveStableErrors() throws Exception {
        var browser = new Browser();
        browser.login("does-not-exist", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        browser.csrf();
        browser.send(
                        post("/api/v1/auth/register")
                                .header(browser.header, browser.token)
                                .contentType("application/json")
                                .content(
                                        json.writeValueAsString(
                                                Map.of(
                                                        "username",
                                                        "u" + id(),
                                                        "password",
                                                        "测".repeat(25)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    /** 通过真实HTTP验证创建/确认/取消及跨客户、跨门店与角色隔离。 */
    @Test
    void realHttpBookingAndCrossAccountCrossDealerIsolation() throws Exception {
        String dealer = id(), model = id(), offer = id(), slot = id(), adminName = "a" + id();
        jdbc.update(
                "INSERT INTO dealer VALUES(?,?,?,?,?,?,?)",
                dealer,
                "HTTP测试门店",
                "南京",
                "虚构地址",
                "4000000000",
                "09:00:00",
                "18:00:00");
        jdbc.update("INSERT INTO vehicle_model VALUES(?,?,?,NULL)", model, "测试车型", "测试车型");
        jdbc.update("INSERT INTO dealer_model VALUES(?,?,?,TRUE)", offer, dealer, model);
        Instant start =
                LocalDate.now(ZoneId.of("Asia/Shanghai"))
                        .plusDays(2)
                        .atTime(10, 0)
                        .atZone(ZoneId.of("Asia/Shanghai"))
                        .toInstant();
        jdbc.update(
                "INSERT INTO test_drive_slot VALUES(?,?,?,?,1,0,TRUE)",
                slot,
                offer,
                java.sql.Timestamp.from(start),
                java.sql.Timestamp.from(start.plusSeconds(3600)));
        String user = "u" + id(), other = "u" + id();
        accounts.register(user, PASSWORD);
        accounts.register(other, PASSWORD);
        jdbc.update(
                "INSERT INTO account VALUES(?,?,?,?,?,TRUE)",
                id(),
                adminName,
                hasher.hash(PASSWORD),
                "STORE_ADMIN",
                dealer);
        var customer = new Browser();
        customer.login(user, PASSWORD).andExpect(status().isOk());
        customer.csrf();
        var body =
                Map.of(
                        "slotId",
                        slot,
                        "contactName",
                        "HTTP测试客户",
                        "contactPhone",
                        "13800000000",
                        "note",
                        "",
                        "noticeVersion",
                        "v1",
                        "noticeAccepted",
                        true);
        String reservation =
                json.readTree(
                                customer.send(
                                                post("/api/v1/reservations")
                                                        .header(customer.header, customer.token)
                                                        .header("Idempotency-Key", id())
                                                        .contentType("application/json")
                                                        .content(json.writeValueAsString(body)))
                                        .andExpect(status().isCreated())
                                        .andReturn()
                                        .getResponse()
                                        .getContentAsString())
                        .get("id")
                        .asText();
        var stranger = new Browser();
        stranger.login(other, PASSWORD).andExpect(status().isOk());
        stranger.send(get("/api/v1/reservations/" + reservation)).andExpect(status().isNotFound());
        customer.send(get("/api/v1/admin/reservations")).andExpect(status().isForbidden());
        var admin = new Browser();
        admin.login(adminName, PASSWORD).andExpect(status().isOk());
        admin.csrf();
        admin.send(
                        post("/api/v1/admin/reservations/" + reservation + "/confirm")
                                .header(admin.header, admin.token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        customer.csrf();
        customer.send(
                        post("/api/v1/reservations/" + reservation + "/cancel")
                                .header(customer.header, customer.token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(
                        jdbc.queryForObject(
                                "SELECT allocated_count FROM test_drive_slot WHERE id=?",
                                Integer.class,
                                slot))
                .isZero();
        String foreignAdmin = "a" + id();
        jdbc.update(
                "INSERT INTO account VALUES(?,?,?,?,?,TRUE)",
                id(),
                foreignAdmin,
                hasher.hash(PASSWORD),
                "STORE_ADMIN",
                "dealer-nanjing");
        var foreign = new Browser();
        foreign.login(foreignAdmin, PASSWORD).andExpect(status().isOk());
        foreign.send(get("/api/v1/admin/reservations/" + reservation))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }
}

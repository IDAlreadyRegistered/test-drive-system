package com.shenglang.liu.testdrive.app;

import com.shenglang.liu.testdrive.domain.identity.*;
import com.shenglang.liu.testdrive.client.dto.ApiDtos.AccountResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.Locale;
import java.nio.charset.StandardCharsets;

@Service
@Profile("!skeleton")
public class AccountApplicationService {
    /** 账户读取/创建端口；不会把密码散列带到HTTP响应。 */
    private final AccountRepository accounts;

    /** 密码编码端口，复用框架BCrypt能力。 */
    private final PasswordHasher hasher;

    /** 注入账户和密码编码端口，保持注册流程不依赖其他业务模块。 */
    public AccountApplicationService(AccountRepository accounts, PasswordHasher hasher) {
        this.accounts = accounts;
        this.hasher = hasher;
    }

    /** 注册客户账户；用户名规范化，密码编码，角色固定为CUSTOMER。 */
    public AccountResponse register(String username, String password) {
        String normalized = normalize(username);
        if (!normalized.matches("[a-z0-9_-]{3,40}")
                || password == null
                || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApplicationException(
                    "VALIDATION_ERROR", "用户名须为3至40位字母数字_-；密码至少12字符且UTF-8不超过72字节");
        }
        var account =
                new Account(
                        UUID.randomUUID().toString(),
                        normalized,
                        hasher.hash(password),
                        "CUSTOMER",
                        null,
                        true);
        if (!accounts.create(account)) {
            throw new ApplicationException("USERNAME_EXISTS", "用户名已存在");
        }
        return response(account);
    }

    /** 按规范化用户名重新读取有效身份，停用账户不能继续使用业务接口。 */
    public ActorContext current(String username, String requestId) {
        Account a =
                accounts.byUsername(normalize(username))
                        .filter(Account::enabled)
                        .orElseThrow(() -> new ApplicationException("UNAUTHENTICATED", "请先登录"));
        return new ActorContext(a.id(), a.username(), a.role(), a.dealerId(), requestId);
    }

    /** 返回已认证主体的安全身份信息，不包含密码散列。 */
    public AccountResponse me(ActorContext actor) {
        return new AccountResponse(actor.id(), actor.username(), actor.role(), actor.dealerId());
    }

    /** 将账户转换为仅含安全身份字段的对外契约。 */
    private AccountResponse response(Account a) {
        return new AccountResponse(a.id(), a.username(), a.role(), a.dealerId());
    }

    /** 规范化用户名，保持注册和登录使用同一大小写规则。 */
    public static String normalize(String name) {
        return name == null ? "" : name.strip().toLowerCase(Locale.ROOT);
    }
}

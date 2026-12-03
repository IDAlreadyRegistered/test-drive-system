package com.shenglang.liu.testdrive.adapter.web;

import com.shenglang.liu.testdrive.app.AccountApplicationService;
import com.shenglang.liu.testdrive.client.dto.ApiDtos.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/v1/auth")
@Profile("!skeleton")
public class AuthController {
    /**
     * 对外CSRF契约，不暴露Session ID。
     *
     * @param headerName 写请求需要携带的CSRF请求头名称。
     * @param token 框架生成的CSRF令牌。
     */
    public record CsrfResponse(String headerName, String token) {}

    /** 账户读取/创建端口；不会把密码散列带到HTTP响应。 */
    private final AccountApplicationService accounts;

    /** 从当前会话重新读取可信身份的入口。 */
    private final CurrentActor actor;

    /** 通过构造器注入本入口依赖，避免隐藏的全局业务状态。 */
    public AuthController(AccountApplicationService accounts, CurrentActor actor) {
        this.accounts = accounts;
        this.actor = actor;
    }

    /** 取得框架CSRF令牌，供登录、注册和后续写请求使用。 */
    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    /** 注册客户账户；用户名规范化，密码编码，角色固定为CUSTOMER。 */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse register(@Valid @RequestBody RegisterRequest request) {
        return accounts.register(request.username(), request.password());
    }

    /** 返回已认证主体的安全身份信息，不包含密码散列。 */
    @GetMapping("/me")
    public AccountResponse me(Authentication auth, HttpServletRequest request) {
        return accounts.me(actor.get(auth, request));
    }
}

package com.shenglang.liu.testdrive.adapter.web;

import com.shenglang.liu.testdrive.app.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
@Profile("!skeleton")
public class CurrentActor {
    /** 账户读取/创建端口；不会把密码散列带到HTTP响应。 */
    private final AccountApplicationService accounts;

    /** 通过构造器注入本入口依赖，避免隐藏的全局业务状态。 */
    public CurrentActor(AccountApplicationService accounts) {
        this.accounts = accounts;
    }

    /** 从认证名称重新读取有效账户，建立不能由请求体伪造的操作主体。 */
    public ActorContext get(Authentication auth, HttpServletRequest request) {
        if (auth == null) {
            throw new ApplicationException("UNAUTHENTICATED", "请先登录");
        }
        return accounts.current(auth.getName(), (String) request.getAttribute("requestId"));
    }
}

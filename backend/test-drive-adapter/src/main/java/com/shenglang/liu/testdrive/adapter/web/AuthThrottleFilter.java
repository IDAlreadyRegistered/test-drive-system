package com.shenglang.liu.testdrive.adapter.web;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.*;

/** 单实例有界认证节流，只使用直连IP，不信任转发头。 */
@Component
@Profile("!skeleton")
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class AuthThrottleFilter extends OncePerRequestFilter {
    /**
     * 单IP认证节流窗口，使用单调时钟计时。
     *
     * @param start 单调时钟计数窗口起点，不是业务UTC时间。
     * @param attempts 此IP在当前窗口内的认证请求计数。
     */
    private record Window(long start, int attempts) {}

    /** 直连IP的有界认证计数窗口；访问由allow方法同步保护。 */
    private final Map<String, Window> windows = new HashMap<>();

    /** 统一认证错误输出器，避免过滤器泄漏内部异常。 */
    private final ErrorWriter errors;

    /** 通过构造器注入本入口依赖，避免隐藏的全局业务状态。 */
    public AuthThrottleFilter(ErrorWriter errors) {
        this.errors = errors;
    }

    /** 仅对注册/登录POST按直连IP节流，超限输出429，其余请求继续过滤链。 */
    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (request.getMethod().equals("POST")
                && (path.equals("/api/v1/auth/login") || path.equals("/api/v1/auth/register"))
                && !allow(request.getRemoteAddr())) {
            errors.write(request, response, 429, "RATE_LIMITED", "认证请求过于频繁，请稍后再试");
            return;
        }
        chain.doFilter(request, response);
    }

    /** 按直连IP统计有界时间窗口内的认证请求数，超限时拒绝。 */
    private synchronized boolean allow(String address) {
        long now = System.nanoTime(), duration = 900_000_000_000L;
        if (windows.size() >= 10000) {
            windows.entrySet().removeIf(e -> now - e.getValue().start() > duration);
        }
        Window old = windows.get(address);
        if (old == null && windows.size() >= 10000) {
            return false;
        }
        if (old == null || now - old.start() > duration) {
            old = new Window(now, 0);
        }
        windows.put(address, new Window(old.start(), old.attempts() + 1));
        return old.attempts() < 60;
    }
}

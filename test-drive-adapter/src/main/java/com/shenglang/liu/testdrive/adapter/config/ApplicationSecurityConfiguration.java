package com.shenglang.liu.testdrive.adapter.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shenglang.liu.testdrive.adapter.web.ErrorWriter;
import com.shenglang.liu.testdrive.app.AccountApplicationService;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
@Profile("!skeleton")
public class ApplicationSecurityConfiguration {
    /** 配置业务端点的角色、会话登录、退出和统一认证失败响应；保留CSRF保护。 */
    @Bean
    SecurityFilterChain applicationSecurity(
            HttpSecurity http,
            ErrorWriter errors,
            ObjectMapper json,
            AccountApplicationService accounts)
            throws Exception {
        return http.authorizeHttpRequests(
                        auth ->
                                auth.requestMatchers(
                                                "/actuator/health",
                                                "/api/v1/system/info",
                                                "/api/v1/auth/csrf",
                                                "/api/v1/auth/login",
                                                "/api/v1/auth/register")
                                        .permitAll()
                                        .requestMatchers(
                                                org.springframework.http.HttpMethod.GET,
                                                "/api/v1/dealers",
                                                "/api/v1/dealers/**")
                                        .permitAll()
                                        .requestMatchers("/api/v1/admin/**")
                                        .hasRole("STORE_ADMIN")
                                        .requestMatchers(
                                                "/api/v1/reservations/**", "/api/v1/reservations")
                                        .hasRole("CUSTOMER")
                                        .anyRequest()
                                        .authenticated())
                .requestCache(cache -> cache.disable())
                .formLogin(
                        login ->
                                login.loginProcessingUrl("/api/v1/auth/login")
                                        .successHandler(
                                                (request, response, auth) -> {
                                                    response.setContentType(
                                                            "application/json;charset=UTF-8");
                                                    var actor =
                                                            accounts.current(
                                                                    auth.getName(),
                                                                    (String)
                                                                            request.getAttribute(
                                                                                    "requestId"));
                                                    json.writeValue(
                                                            response.getOutputStream(),
                                                            accounts.me(actor));
                                                })
                                        .failureHandler(
                                                (request, response, error) ->
                                                        errors.write(
                                                                request,
                                                                response,
                                                                401,
                                                                "INVALID_CREDENTIALS",
                                                                "用户名或密码错误")))
                .logout(
                        logout ->
                                logout.logoutUrl("/api/v1/auth/logout")
                                        .deleteCookies("SESSION")
                                        .logoutSuccessHandler(
                                                (request, response, auth) ->
                                                        response.setStatus(204)))
                .exceptionHandling(
                        ex ->
                                ex.authenticationEntryPoint(
                                                (r, s, e) ->
                                                        errors.write(
                                                                r,
                                                                s,
                                                                401,
                                                                "UNAUTHENTICATED",
                                                                "请先登录"))
                                        .accessDeniedHandler(
                                                (r, s, e) ->
                                                        errors.write(
                                                                r,
                                                                s,
                                                                403,
                                                                e
                                                                                instanceof
                                                                                org.springframework
                                                                                        .security
                                                                                        .web.csrf
                                                                                        .CsrfException
                                                                        ? "CSRF_INVALID"
                                                                        : "FORBIDDEN",
                                                                e
                                                                                instanceof
                                                                                org.springframework
                                                                                        .security
                                                                                        .web.csrf
                                                                                        .CsrfException
                                                                        ? "安全令牌已失效，请刷新后重试"
                                                                        : "当前账户无此操作权限")))
                .build();
    }
}

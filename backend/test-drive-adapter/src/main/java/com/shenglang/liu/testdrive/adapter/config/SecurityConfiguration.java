package com.shenglang.liu.testdrive.adapter.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** 骨架仅开放连通性入口；身份用例完成前拒绝其他请求，不开放临时管理员后门。 */
@Configuration(proxyBeanMethods = false)
@Profile("skeleton")
public class SecurityConfiguration {
    /** 骨架模式仅放行健康与连通性接口，其余入口默认拒绝。 */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(
                        auth ->
                                auth.requestMatchers("/api/v1/system/info", "/actuator/health")
                                        .permitAll()
                                        .anyRequest()
                                        .denyAll())
                .exceptionHandling(
                        errors ->
                                errors.authenticationEntryPoint(
                                        (request, response, exception) -> response.sendError(401)))
                .build();
    }
}

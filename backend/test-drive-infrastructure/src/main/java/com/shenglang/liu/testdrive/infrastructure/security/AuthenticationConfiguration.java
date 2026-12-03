package com.shenglang.liu.testdrive.infrastructure.security;

import com.shenglang.liu.testdrive.domain.identity.*;
import org.springframework.context.annotation.*;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;

@Configuration(proxyBeanMethods = false)
@Profile("!skeleton")
public class AuthenticationConfiguration {
    /** 提供BCrypt成本12的框架编码器，避免自行实现密码协议。 */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    /** 将框架密码编码能力适配为领域端口。 */
    @Bean
    PasswordHasher passwordHasher(PasswordEncoder encoder) {
        return encoder::encode;
    }

    /** 提供可序列化的框架认证身份；停用和不存在账户使用一致失败语义。 */
    @Bean
    UserDetailsService accountUserDetails(AccountRepository accounts) {
        return username -> {
            var a =
                    accounts.byUsername(username.strip().toLowerCase(Locale.ROOT))
                            .filter(Account::enabled)
                            .orElseThrow(() -> new UsernameNotFoundException("账户不可用"));
            // 使用框架可序列化User；不把带密码散列的领域对象暴露给HTTP响应。
            return User.withUsername(a.username())
                    .password(a.passwordHash())
                    .roles(a.role())
                    .disabled(!a.enabled())
                    .build();
        };
    }
}

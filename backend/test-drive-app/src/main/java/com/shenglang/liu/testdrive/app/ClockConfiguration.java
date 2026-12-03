package com.shenglang.liu.testdrive.app;

import org.springframework.context.annotation.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import java.time.Clock;

@Configuration(proxyBeanMethods = false)
public class ClockConfiguration {
    /** 提供默认UTC时钟；测试可替换Clock以覆盖确定的时间边界。 */
    @Bean
    @ConditionalOnMissingBean
    Clock applicationClock() {
        return Clock.systemUTC();
    }
}

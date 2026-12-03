package com.shenglang.liu.testdrive.adapter.scheduling;

import com.shenglang.liu.testdrive.app.ReservationApplicationService;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
@Profile("!skeleton & !test")
public class ExpiryScheduler {
    /** 当前入口依赖的应用用例，Controller不直接访问Mapper。 */
    private final ReservationApplicationService service;

    /** 通过构造器注入本入口依赖，避免隐藏的全局业务状态。 */
    public ExpiryScheduler(ReservationApplicationService service) {
        this.service = service;
    }

    /** 服务就绪后补处理停机期间到期的待确认预约。 */
    @EventListener(ApplicationReadyEvent.class)
    public void startup() {
        service.expireDue();
    }

    /** 每分钟触发有界过期扫描；重复执行由事务和状态守卫保证安全。 */
    @Scheduled(initialDelay = 60000, fixedDelay = 60000)
    public void scan() {
        service.expireDue();
    }
}

package com.shenglang.liu.testdrive;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 验证汇总模块真实装配及默认拒绝策略，不将其视为MySQL或预约业务测试。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("skeleton")
class SkeletonApplicationTest {
    /** Spring HTTP测试入口，实际经过Controller和安全过滤链。 */
    @Autowired private MockMvc mvc;

    /** 验证Controller与应用服务真实装配并返回骨架阶段。 */
    @Test
    void systemInfoConnectsControllerAndApplicationService() throws Exception {
        mvc.perform(get("/api/v1/system/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.application").value("test-drive-system"))
                .andExpect(jsonPath("$.stage").value("skeleton"));
    }

    /** 验证骨架模式没有临时放行管理端点。 */
    @Test
    void unfinishedAdminEndpointsAreNotPublic() throws Exception {
        mvc.perform(get("/api/v1/admin/reservations")).andExpect(status().isUnauthorized());
    }

    /** 验证公开健康响应仅有状态，不包含内部配置详情。 */
    @Test
    void healthDoesNotExposeDetails() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }
}

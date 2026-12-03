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
    @Autowired
    private MockMvc mvc;

    @Test
    void systemInfoConnectsControllerAndApplicationService() throws Exception {
        mvc.perform(get("/api/v1/system/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.application").value("test-drive-system"))
                .andExpect(jsonPath("$.stage").value("skeleton"));
    }

    @Test
    void unfinishedAdminEndpointsAreNotPublic() throws Exception {
        mvc.perform(get("/api/v1/admin/reservations"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthDoesNotExposeDetails() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }
}

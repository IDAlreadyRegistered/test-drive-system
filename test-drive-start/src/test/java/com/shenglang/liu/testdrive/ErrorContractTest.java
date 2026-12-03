package com.shenglang.liu.testdrive;

import com.shenglang.liu.testdrive.adapter.web.GlobalExceptionHandler;
import com.shenglang.liu.testdrive.adapter.web.RequestIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;

class ErrorContractTest {
    @RestController
    static class FaultProbe {
        /** 仅在HTTP边界测试中抛出锁异常，验证503脱敏响应。 */
        @GetMapping("/probe/lock")
        String lock() {
            throw new CannotAcquireLockException("private database details");
        }

        /** 仅在HTTP边界测试中抛出内部异常，验证500脱敏响应。 */
        @GetMapping("/probe/internal")
        String internal() {
            throw new IllegalStateException("private database details");
        }
    }

    /** 验证锁/内部异常的HTTP边界不泄漏数据库详情，且请求号可追踪。 */
    @Test
    void infrastructureFailuresReturnSanitizedJsonAndTraceableRequestId() throws Exception {
        // 仅验证HTTP异常边界；真实行锁与回滚由MySQL集成测试证明。
        var mvc =
                MockMvcBuilders.standaloneSetup(new FaultProbe())
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .addFilters(new RequestIdFilter())
                        .build();
        var busy =
                mvc.perform(get("/probe/lock"))
                        .andExpect(status().isServiceUnavailable())
                        .andExpect(jsonPath("$.code").value("SERVICE_BUSY"))
                        .andReturn()
                        .getResponse();
        var failed =
                mvc.perform(get("/probe/internal"))
                        .andExpect(status().isInternalServerError())
                        .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                        .andReturn()
                        .getResponse();
        for (var response : java.util.List.of(busy, failed)) {
            assertThat(response.getContentAsString())
                    .doesNotContain("private database details", "stackTrace");
            assertThat(response.getContentAsString()).contains(response.getHeader("X-Request-Id"));
        }
    }
}

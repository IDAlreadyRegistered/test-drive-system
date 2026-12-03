package com.shenglang.liu.testdrive.adapter.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shenglang.liu.testdrive.client.dto.ApiDtos.ErrorResponse;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.util.Map;

@Component
public class ErrorWriter {
    /** JSON序列化器，使用应用统一配置。 */
    private final ObjectMapper json;

    /** 通过构造器注入本入口依赖，避免隐藏的全局业务状态。 */
    public ErrorWriter(ObjectMapper json) {
        this.json = json;
    }

    /** 输出带requestId的统一JSON错误体，供认证过滤器复用。 */
    public void write(
            HttpServletRequest request,
            HttpServletResponse response,
            int status,
            String code,
            String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        json.writeValue(
                response.getOutputStream(),
                new ErrorResponse(
                        code, message, (String) request.getAttribute("requestId"), Map.of()));
    }
}

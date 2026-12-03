package com.shenglang.liu.testdrive.adapter.web;

import com.shenglang.liu.testdrive.app.SystemApplicationService;
import com.shenglang.liu.testdrive.client.dto.SystemInfoResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/system")
public class SystemController {
    /** 当前入口依赖的应用用例，Controller不直接访问Mapper。 */
    private final SystemApplicationService service;

    /** 通过构造器注入本入口依赖，避免隐藏的全局业务状态。 */
    public SystemController(SystemApplicationService service) {
        this.service = service;
    }

    /** 返回应用提供的连通性响应，Controller只做协议转换。 */
    @GetMapping("/info")
    public SystemInfoResponse info() {
        var info = service.info();
        return new SystemInfoResponse(info.application(), info.stage());
    }
}

package com.shenglang.liu.testdrive.adapter.web;

import com.shenglang.liu.testdrive.app.SystemApplicationService;
import com.shenglang.liu.testdrive.client.dto.SystemInfoResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/system")
public class SystemController {
    private final SystemApplicationService service;

    public SystemController(SystemApplicationService service) {
        this.service = service;
    }

    @GetMapping("/info")
    public SystemInfoResponse info() {
        var info = service.info();
        return new SystemInfoResponse(info.application(), info.stage());
    }
}

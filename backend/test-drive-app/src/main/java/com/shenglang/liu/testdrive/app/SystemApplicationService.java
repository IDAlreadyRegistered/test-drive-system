package com.shenglang.liu.testdrive.app;

import org.springframework.stereotype.Service;

/** 提供当前工程阶段，供骨架连通性验证使用。 */
@Service
public class SystemApplicationService {
    public record SystemInfo(String application, String stage) {
    }

    public SystemInfo info() {
        return new SystemInfo("test-drive-system", "skeleton");
    }
}

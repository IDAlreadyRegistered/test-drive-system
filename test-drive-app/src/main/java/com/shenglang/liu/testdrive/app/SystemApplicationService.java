package com.shenglang.liu.testdrive.app;

import org.springframework.stereotype.Service;

/** 提供当前工程阶段，供骨架连通性验证使用。 */
@Service
public class SystemApplicationService {
    /** 当前能力阶段，骨架显式为skeleton。 */
    private final String stage;

    /** 注入用例依赖；需要写入时通过短本地事务组织。 */
    public SystemApplicationService(
            @org.springframework.beans.factory.annotation.Value("${app.stage:development}")
                    String stage) {
        this.stage = stage;
    }

    /**
     * 应用能力阶段投影。
     *
     * @param application 服务标识。
     * @param stage 当前能力阶段。
     */
    public record SystemInfo(String application, String stage) {}

    /** 返回服务标识和当前能力阶段，用于连通性检查。 */
    public SystemInfo info() {
        return new SystemInfo("test-drive-system", stage);
    }
}

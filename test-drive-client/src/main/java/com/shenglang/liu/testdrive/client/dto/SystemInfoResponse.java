package com.shenglang.liu.testdrive.client.dto;

/**
 * 连通性HTTP响应。
 *
 * @param application 服务标识。
 * @param stage 当前能力阶段。
 */
public record SystemInfoResponse(String application, String stage) {}

package com.shenglang.liu.testdrive.app;

/** 应用失败契约，适配层映射为HTTP；不携带存储实现细节。 */
public class ApplicationException extends RuntimeException {
    /** 跨层稳定业务错误码，不包含SQL、堆栈或用户敏感输入。 */
    private final String code;

    /** 创建带稳定业务码的异常，不绑定HTTP或持久化实现。 */
    public ApplicationException(String code, String message) {
        super(message);
        this.code = code;
    }

    /** 返回跨层稳定业务码，不携带HTTP或存储实现类型。 */
    public String code() {
        return code;
    }

    /** 统一资源不存在响应，避免泄漏资源所属账户或门店。 */
    public static ApplicationException missing() {
        return new ApplicationException("RESOURCE_NOT_FOUND", "资源不存在或无权访问");
    }
}

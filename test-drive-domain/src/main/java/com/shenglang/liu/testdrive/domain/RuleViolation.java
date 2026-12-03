package com.shenglang.liu.testdrive.domain;

/** 可预期的业务拒绝，不包含HTTP或数据库类型。 */
public class RuleViolation extends RuntimeException {
    /** 跨层稳定业务错误码，不包含SQL、堆栈或用户敏感输入。 */
    private final String code;

    /** 创建带稳定业务码的异常，不绑定HTTP或持久化实现。 */
    public RuleViolation(String code, String message) {
        super(message);
        this.code = code;
    }

    /** 返回跨层稳定业务码，不携带HTTP或存储实现类型。 */
    public String code() {
        return code;
    }
}

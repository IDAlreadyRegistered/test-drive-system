package com.shenglang.liu.testdrive.app;

/**
 * 已从可信会话账户重新解析的操作主体。
 *
 * @param id 账户唯一标识。
 * @param username 规范化账户名；注册/登录忽略大小写。
 * @param role 可信角色CUSTOMER或STORE_ADMIN。
 * @param dealerId 门店唯一标识；客户账户的所属门店为空。
 * @param requestId 服务端生成的关联请求号。
 */
public record ActorContext(
        String id, String username, String role, String dealerId, String requestId) {
    /** 要求当前主体为客户，否则拒绝用例。 */
    public void requireCustomer() {
        require("CUSTOMER");
    }

    /** 要求当前主体为门店管理员，否则拒绝用例。 */
    public void requireAdmin() {
        require("STORE_ADMIN");
    }

    /** 核对可信主体角色，不以浏览器路由或请求字段作为授权依据。 */
    private void require(String expected) {
        if (!expected.equals(role)) {
            throw new ApplicationException("FORBIDDEN", "当前账户无此操作权限");
        }
    }
}

package com.shenglang.liu.testdrive.domain.identity;

/**
 * 内部账户身份，不直接用作HTTP响应。
 *
 * @param id 账户唯一标识。
 * @param username 规范化账户名；注册/登录忽略大小写。
 * @param passwordHash BCrypt密码散列，仅限内部认证使用。
 * @param role 可信角色CUSTOMER或STORE_ADMIN。
 * @param dealerId 门店唯一标识；客户账户的所属门店为空。
 * @param enabled 账户是否启用，停用账户不能继续访问业务。
 */
public record Account(
        String id,
        String username,
        String passwordHash,
        String role,
        String dealerId,
        boolean enabled) {}

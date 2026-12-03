package com.shenglang.liu.testdrive.domain.identity;

public interface PasswordHasher {
    /** 编码明文密码，返回可安全存储的散列；实现由框架提供。 */
    String hash(String password);
}

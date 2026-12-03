package com.shenglang.liu.testdrive.domain.identity;

import java.util.Optional;

public interface AccountRepository {
    /** 按规范化用户名查询账户，不存在时返回空值。 */
    Optional<Account> byUsername(String username);

    /** 锁定指定账户行；锁只在调用方当前事务内有效。 */
    Optional<Account> lock(String id);

    /** 用户名已存在时返回false，其他存储失败不能被吞掉。 */
    boolean create(Account account);
}

package com.shenglang.liu.testdrive.infrastructure.persistence;

import com.shenglang.liu.testdrive.domain.identity.*;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import java.util.*;

@Repository
@Profile("!skeleton")
public class MyBatisAccountRepository implements AccountRepository {
    /** 基础设施内部SQL映射器，不传出到应用或领域层。 */
    private final StoreMapper mapper;

    /** 注入基础设施Mapper，存储操作参加调用方事务。 */
    public MyBatisAccountRepository(StoreMapper mapper) {
        this.mapper = mapper;
    }

    /** 按规范化用户名查询账户，不存在时返回空值。 */
    @Override
    public Optional<Account> byUsername(String username) {
        return Optional.ofNullable(mapper.account(username))
                .map(PersistenceModels.AccountDO::domain);
    }

    /** 锁定指定账户行；锁只在调用方当前事务内有效。 */
    @Override
    public Optional<Account> lock(String id) {
        return Optional.ofNullable(mapper.lockAccount(id)).map(PersistenceModels.AccountDO::domain);
    }

    /** 插入账户；用户名已存在返回false，其他存储失败继续抛出。 */
    @Override
    public boolean create(Account a) {
        try {
            mapper.createAccount(
                    new PersistenceModels.AccountDO(
                            a.id(),
                            a.username(),
                            a.passwordHash(),
                            a.role(),
                            a.dealerId(),
                            a.enabled()));
            return true;
        } catch (DuplicateKeyException e) {
            if (mapper.account(a.username()) != null) {
                return false;
            }
            throw e;
        }
    }
}

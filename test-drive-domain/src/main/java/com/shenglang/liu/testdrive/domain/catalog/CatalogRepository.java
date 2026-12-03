package com.shenglang.liu.testdrive.domain.catalog;

import com.shenglang.liu.testdrive.domain.reservation.TestDriveSlot;
import java.time.Instant;
import java.util.*;

/**
 * 目录/供给持久化端口。锁方法须在应用事务内按dealer_model→slot调用；门店资料独立锁dealer。
 * 返回不可变业务投影，不泄露Mapper/DO；授权由应用层负责，审计与写入必须共事务。
 */
public interface CatalogRepository {
    /** 按可选城市返回有界门店列表，不包含客户数据。 */
    List<Catalog.Dealer> dealers(String city);

    /** 按主键读取门店，不存在时返回空值，由应用层决定失败语义。 */
    Optional<Catalog.Dealer> dealer(String id);

    /** 锁定本店资料行，确保审计before来自当前事务看到的最新记录。 */
    Optional<Catalog.Dealer> lockDealer(String id);

    /** 查询门店可用车型；管理场景可包含未上架的全局目录。 */
    List<Catalog.Model> models(String dealerId, boolean includeDisabled);

    /** 读取门店车型关系及门店/车型快照；需要串行化时显式加锁。 */
    Optional<Catalog.Offering> offering(String id, boolean lock);

    /** 定位指定门店和全局车型的关系，不存在时返回空值。 */
    Optional<Catalog.Offering> offeringForModel(String dealerId, String modelId);

    /** 读取指定时段及门店车型快照，不修改资源或开放状态。 */
    Optional<Catalog.Slot> slot(String id, boolean lock);

    /** 按门店、可选车型和UTC范围读取时段快照；可约原因由应用层计算。 */
    List<Catalog.Slot> slots(String dealerId, String modelId, Instant start, Instant end);

    /** 保存已验证的容量、分配量与开放状态，不修改资源及时间。 */
    void saveSlot(TestDriveSlot slot);

    /** 插入已验证的时段；资源审计由应用层在同一事务组织。 */
    void createSlot(TestDriveSlot slot);

    /** 保存已验证的本店资料；本方法不单独提交事务或审计。 */
    void saveDealer(Catalog.Dealer dealer);

    /** 保存本店车型开放状态，不负责应用层授权或资源审计。 */
    String enableModel(String dealerId, String modelId, boolean enabled);

    /** 仅在关系缺失时建立关闭状态的关系；已有开放状态不会被重置。 */
    String ensureOffering(String dealerId, String modelId);

    /** 追加资源变更的操作者、前后值及请求号；写入必须与业务变更共事务。 */
    void audit(
            String actorId,
            String dealerId,
            String resourceType,
            String resourceId,
            String before,
            String after,
            String requestId,
            Instant now);
}

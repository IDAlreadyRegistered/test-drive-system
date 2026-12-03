package com.shenglang.liu.testdrive.infrastructure.persistence;

import org.apache.ibatis.annotations.*;
import com.shenglang.liu.testdrive.infrastructure.persistence.PersistenceModels.*;
import com.shenglang.liu.testdrive.domain.reservation.ReservationRepository;

import java.time.*;
import java.util.List;

/** 所有动态值使用参数绑定；行锁由应用层统一顺序调用。 */
@Mapper
public interface StoreMapper {
    /** 按规范化用户名查询认证账户行，不存在时返回null。 */
    @Select("SELECT * FROM account WHERE username=#{username}")
    AccountDO account(String username);

    /** 通过主键锁定目标客户账户，串行化该客户的预约写入。 */
    @Select("SELECT * FROM account WHERE id=#{id} FOR UPDATE")
    AccountDO lockAccount(String id);

    /** 插入规范化账户行，用户名唯一约束作为并发注册兜底。 */
    @Insert(
            "INSERT INTO account VALUES(#{id},#{username},#{passwordHash},#{role},#{dealerId},#{enabled})")
    void createAccount(AccountDO account);

    /** 按可选城市返回有界门店列表，不包含客户数据。 */
    @Select(
            "<script>SELECT * FROM dealer <if test='city != null and city != &quot;&quot;'>WHERE city=#{city}</if> ORDER BY city,id LIMIT 100</script>")
    List<DealerDO> dealers(@Param("city") String city);

    /** 按主键读取门店，不存在时返回null，由应用层决定失败语义。 */
    @Select("SELECT * FROM dealer WHERE id=#{id}")
    DealerDO dealer(String id);

    /** 锁定本店资料行，确保审计before来自当前事务看到的最新记录。 */
    @Select("SELECT * FROM dealer WHERE id=#{id} FOR UPDATE")
    DealerDO lockDealer(String id);

    /** 查询门店可用车型；管理场景可包含未上架的全局目录。 */
    @Select(
            "SELECT vm.id,vm.name,vm.description,COALESCE(dm.enabled,FALSE) AS enabled FROM vehicle_model vm LEFT JOIN dealer_model dm ON dm.model_id=vm.id AND dm.dealer_id=#{dealerId} WHERE (#{all}=TRUE OR dm.enabled=TRUE) ORDER BY vm.id LIMIT 100")
    List<ModelDO> models(@Param("dealerId") String dealerId, @Param("all") boolean all);

    /** 门店车型及门店/车型快照的共用查询片段。 */
    String OFFERING =
            "SELECT dm.id,dm.dealer_id,dm.model_id,dm.enabled,d.name AS dealer_name,vm.name AS model_name,d.address,d.business_open,d.business_close FROM dealer_model dm JOIN dealer d ON d.id=dm.dealer_id JOIN vehicle_model vm ON vm.id=dm.model_id WHERE dm.id=#{id}";

    /** 读取门店车型关系及门店/车型快照；需要串行化时显式加锁。 */
    @Select(OFFERING)
    OfferingDO offering(String id);

    /** 锁门店车型关系，排序上下架与预约/排班竞争。 */
    @Select("SELECT id FROM dealer_model WHERE id=#{id} FOR UPDATE")
    String lockOffering(String id);

    /** 根据本店及全局车型定位关系主键。 */
    @Select("SELECT id FROM dealer_model WHERE dealer_id=#{dealerId} AND model_id=#{modelId}")
    String offeringId(@Param("dealerId") String dealerId, @Param("modelId") String modelId);

    /** 时段与门店车型快照的共用关联查询片段。 */
    String SLOT_JOIN =
            "SELECT s.*,dm.dealer_id,dm.model_id,dm.enabled,d.name AS dealer_name,vm.name AS model_name,d.address,d.business_open,d.business_close FROM test_drive_slot s JOIN dealer_model dm ON dm.id=s.dealer_model_id JOIN dealer d ON d.id=dm.dealer_id JOIN vehicle_model vm ON vm.id=dm.model_id";

    /** 读取指定时段及门店车型快照，不修改资源或开放状态。 */
    @Select(SLOT_JOIN + " WHERE s.id=#{id}")
    SlotJoinDO slot(String id);

    /** 锁定时段容量行；调用者须先取得所需账户和门店车型锁。 */
    @Select("SELECT * FROM test_drive_slot WHERE id=#{id} FOR UPDATE")
    SlotDO lockSlot(String id);

    /** 按门店、可选车型和UTC范围读取时段快照；可约原因由应用层计算。 */
    @Select(
            "<script>"
                    + SLOT_JOIN
                    + " WHERE dm.dealer_id=#{dealerId} AND s.start_at &gt;= #{start} AND s.start_at &lt; #{end} <if test='modelId != null'>AND dm.model_id=#{modelId}</if> ORDER BY s.start_at,s.id LIMIT 1000</script>")
    List<SlotJoinDO> slots(
            @Param("dealerId") String dealerId,
            @Param("modelId") String modelId,
            @Param("start") Instant start,
            @Param("end") Instant end);

    /** 保存已验证的容量、分配量与开放状态，不修改资源及时间。 */
    @Update(
            "UPDATE test_drive_slot SET capacity=#{capacity},allocated_count=#{allocatedCount},open=#{open} WHERE id=#{id}")
    void saveSlot(SlotDO row);

    /** 插入已验证的时段；资源审计由应用层在同一事务组织。 */
    @Insert(
            "INSERT INTO test_drive_slot VALUES(#{id},#{dealerModelId},#{startAt},#{endAt},#{capacity},#{allocatedCount},#{open})")
    void createSlot(SlotDO row);

    /** 保存已验证的本店资料；本方法不单独提交事务或审计。 */
    @Update(
            "UPDATE dealer SET name=#{name},address=#{address},phone=#{phone},business_open=#{businessOpen},business_close=#{businessClose} WHERE id=#{id}")
    void saveDealer(DealerDO row);

    /** 保存本店车型开放状态，不负责应用层授权或资源审计。 */
    @Insert(
            "INSERT INTO dealer_model VALUES(#{id},#{dealerId},#{modelId},#{enabled}) ON DUPLICATE KEY UPDATE enabled=VALUES(enabled)")
    void enableModel(
            @Param("id") String id,
            @Param("dealerId") String dealerId,
            @Param("modelId") String modelId,
            @Param("enabled") boolean enabled);

    /** 仅在关系缺失时建立关闭状态的关系；已有开放状态不会被重置。 */
    @Insert(
            "INSERT INTO dealer_model VALUES(#{id},#{dealerId},#{modelId},FALSE) ON DUPLICATE KEY UPDATE id=id")
    void ensureOffering(
            @Param("id") String id,
            @Param("dealerId") String dealerId,
            @Param("modelId") String modelId);

    /** 追加资源变更的操作者、前后值及请求号；写入必须与业务变更共事务。 */
    @Insert(
            "INSERT INTO operation_audit VALUES(#{id},#{actor},#{dealer},#{type},#{resource},#{before},#{after},#{requestId},#{now})")
    void audit(
            @Param("id") String id,
            @Param("actor") String actor,
            @Param("dealer") String dealer,
            @Param("type") String type,
            @Param("resource") String resource,
            @Param("before") String before,
            @Param("after") String after,
            @Param("requestId") String requestId,
            @Param("now") Instant now);

    /** 读取完整预约行，不在Mapper层决定HTTP授权。 */
    @Select("SELECT * FROM reservation WHERE id=#{id}")
    ReservationDO reservation(String id);

    /** 在固定锁序末尾锁定预约，复核当前状态。 */
    @Select("SELECT * FROM reservation WHERE id=#{id} FOR UPDATE")
    ReservationDO lockReservation(String id);

    /** 按客户及请求号查找已成功创建的预约，供幂等重放使用。 */
    @Select("SELECT * FROM reservation WHERE user_id=#{userId} AND request_key=#{key}")
    ReservationDO byRequest(@Param("userId") String userId, @Param("key") String key);

    /** 查询同一客户在全部门店的有效重叠预约；不把已到期PENDING视为占用。 */
    @Select(
            "SELECT COUNT(*) FROM reservation WHERE user_id=#{userId} AND start_at < #{end} AND end_at > #{start} AND (status='CONFIRMED' OR (status='PENDING' AND start_at>#{now}))")
    int overlaps(
            @Param("userId") String userId,
            @Param("start") Instant start,
            @Param("end") Instant end,
            @Param("now") Instant now);

    /** 插入预约快照及成功请求号绑定，唯一键保障同客户请求号不重复。 */
    @Insert(
            "INSERT INTO reservation VALUES(#{id},#{reservationNo},#{userId},#{slotId},#{dealerId},#{modelId},#{dealerName},#{modelName},#{dealerAddress},#{startAt},#{endAt},#{status},#{contactName},#{contactPhone},#{note},#{noticeVersion},#{requestKey},#{requestHash},#{createdAt},#{updatedAt})")
    void createReservation(ReservationDO row);

    /** 仅更新预约状态和更新时间，保留创建时快照。 */
    @Update("UPDATE reservation SET status=#{status},updated_at=#{now} WHERE id=#{id}")
    void saveState(
            @Param("id") String id, @Param("status") String status, @Param("now") Instant now);

    /** 追加一次已发生的状态变更，必须与名额和预约共事务。 */
    @Insert(
            "INSERT INTO reservation_history VALUES(#{id},#{reservation},#{from},#{to},#{actor},#{role},#{reason},#{now})")
    void insertHistory(
            @Param("id") String id,
            @Param("reservation") String reservation,
            @Param("from") String from,
            @Param("to") String to,
            @Param("actor") String actor,
            @Param("role") String role,
            @Param("reason") String reason,
            @Param("now") Instant now);

    // P0历史最多为提交→确认→终态；微秒时间相同时仍按合法转换顺序展示。

    /** 按发生时间与P0合法转换顺序返回历史，消除相同微秒时间的平局。 */
    @Select(
            "SELECT from_status,to_status,actor_role,reason,created_at FROM reservation_history WHERE reservation_id=#{id} ORDER BY created_at,CASE to_status WHEN 'PENDING' THEN 0 WHEN 'CONFIRMED' THEN 1 ELSE 2 END,id")
    List<HistoryDO> selectHistory(String id);

    /** 可信账户/门店、日期及有效状态的统一筛选片段，列表与总数共用。 */
    String FILTER =
            """
            <where>
              <if test='f.userId != null'>AND user_id=#{f.userId}</if>
              <if test='f.dealerId != null'>AND dealer_id=#{f.dealerId}</if>
              <if test='f.status != null'>AND (CASE WHEN status='PENDING' AND start_at &lt;= #{f.now} THEN 'EXPIRED' ELSE status END)=#{f.status}</if>
              <if test='f.start != null'>AND start_at &gt;= #{f.start}</if>
              <if test='f.end != null'>AND start_at &lt; #{f.end}</if>
            </where>
            """;

    /** 在可信账户/门店范围分页读取预约，筛选按有效状态判断。 */
    @Select(
            "<script>SELECT * FROM reservation"
                    + FILTER
                    + " ORDER BY start_at,id LIMIT #{f.size} OFFSET #{f.offset}</script>")
    List<ReservationDO> list(@Param("f") ReservationRepository.Filter filter);

    /** 按与列表相同的数据范围、日期和有效状态统计总数。 */
    @Select("<script>SELECT COUNT(*) FROM reservation" + FILTER + "</script>")
    long count(@Param("f") ReservationRepository.Filter filter);

    /** 按开始时刻和ID取有界到期待确认ID，供系统补偿处理。 */
    @Select(
            "SELECT id FROM reservation WHERE status='PENDING' AND start_at<=#{now} ORDER BY start_at,id LIMIT #{limit}")
    List<String> due(@Param("now") Instant now, @Param("limit") int limit);

    /** 聚合本店当天履约量与全部未来待处理量。 */
    @Select(
            "SELECT COUNT(*) AS total,(SELECT COUNT(*) FROM reservation WHERE dealer_id=#{dealer} AND status='PENDING' AND start_at>#{now}) AS pending,COALESCE(SUM(status='COMPLETED'),0) AS completed,COALESCE(SUM(status='NO_SHOW'),0) AS no_show FROM reservation WHERE dealer_id=#{dealer} AND start_at>=#{start} AND start_at<#{end}")
    CountsDO counts(
            @Param("dealer") String dealer,
            @Param("start") Instant start,
            @Param("end") Instant end,
            @Param("now") Instant now);
}

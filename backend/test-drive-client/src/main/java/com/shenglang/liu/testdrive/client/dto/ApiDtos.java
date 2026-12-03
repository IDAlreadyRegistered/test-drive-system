package com.shenglang.liu.testdrive.client.dto;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;

/** 对外协议契约；应用层可实现并返回此契约，领域与DO不跨出内层。 */
public final class ApiDtos {
    /** 工具类不允许实例化。 */
    private ApiDtos() {}

    /**
     * 分页响应。
     *
     * @param items 当前页记录。
     * @param page 页码，从1开始。
     * @param size 每页条数，应用入口限制为1至100。
     * @param total 满足当前范围/筛选的记录总数。
     */
    public record PageResponse<T>(List<T> items, int page, int size, long total) {}

    /**
     * 稳定错误响应。
     *
     * @param code 稳定错误码。
     * @param message 可读错误提示，不包含内部堆栈。
     * @param requestId 服务端生成的关联请求号。
     * @param fieldErrors 字段名与校验提示，非参数错误时为空。
     */
    public record ErrorResponse(
            String code, String message, String requestId, Map<String, String> fieldErrors) {}

    /**
     * 不含密码的账户响应。
     *
     * @param id 账户唯一标识。
     * @param username 规范化账户名；注册/登录忽略大小写。
     * @param role 可信角色CUSTOMER或STORE_ADMIN。
     * @param dealerId 门店唯一标识；客户账户的所属门店为空。
     */
    public record AccountResponse(String id, String username, String role, String dealerId) {}

    /**
     * 客户注册输入，不接受角色和门店授权。
     *
     * @param username 规范化账户名；注册/登录忽略大小写。
     * @param password 待编码密码；不得记录日志或作为响应返回。
     */
    public record RegisterRequest(
            @NotBlank @Pattern(regexp = "[a-zA-Z0-9_-]{3,40}") String username,
            @NotBlank @Size(min = 12, max = 72) String password) {}

    /**
     * 公开门店响应。
     *
     * @param id 门店唯一标识。
     * @param name 门店展示名称。
     * @param city 门店所在城市。
     * @param address 门店展示地址。
     * @param phone 门店联系电话。
     * @param businessOpen Shanghai本地营业开始时间。
     * @param businessClose Shanghai本地营业结束时间。
     */
    public record DealerResponse(
            String id,
            String name,
            String city,
            String address,
            String phone,
            LocalTime businessOpen,
            LocalTime businessClose) {}

    /**
     * 车型展示及本店启用状态。
     *
     * @param id 全局车型唯一标识。
     * @param name 车型展示名称。
     * @param description 车型展示说明。
     * @param enabled 本店车型是否上架；下架只阻止新预约。
     */
    public record ModelResponse(String id, String name, String description, boolean enabled) {}

    /**
     * 时段可约信息，不包含客户数据。
     *
     * @param id 时段唯一标识。
     * @param modelId 全局车型唯一标识。
     * @param modelName 车型展示名称；预约中为创建时快照。
     * @param startAt 试驾开始UTC时刻。
     * @param endAt 试驾结束UTC时刻。
     * @param capacity 时段容量，1至20，不能低于已分配量。
     * @param allocatedCount 占用及保留历史的分配数量，必须在0与capacity之间。
     * @param remaining capacity减allocatedCount后的剩余名额。
     * @param open 时段是否对新预约开放。
     * @param enabled 本店车型是否上架；下架只阻止新预约。
     * @param bookable 综合上架、开放、容量与时间窗口后的可约结果。
     * @param unavailableReason 不可约原因；可约时为空字符串。
     */
    public record SlotResponse(
            String id,
            String modelId,
            String modelName,
            Instant startAt,
            Instant endAt,
            int capacity,
            int allocatedCount,
            int remaining,
            boolean open,
            boolean enabled,
            boolean bookable,
            String unavailableReason) {}

    /**
     * 预约创建输入，资源由slotId唯一确定。
     *
     * @param slotId 预约时段ID；它唯一决定门店、车型和试驾时间。
     * @param contactName 联系人，必填且最多30字符。
     * @param contactPhone 11位联系手机号，以1开头；仅作联系用途，不验证归属。
     * @param note 可选备注，最多200字符。
     * @param noticeVersion 提交时确认的须知版本，当前为v1。
     * @param noticeAccepted 是否已阅读确认须知。
     */
    public record CreateReservationRequest(
            @NotBlank String slotId,
            @NotBlank @Size(max = 30) String contactName,
            @NotBlank @Pattern(regexp = "1[0-9]{10}") String contactPhone,
            @Size(max = 200) String note,
            @NotBlank String noticeVersion,
            boolean noticeAccepted) {}

    /**
     * 可向已授权用户展示的状态历史。
     *
     * @param fromStatus 变更前状态；首次提交为空。
     * @param toStatus 变更后的状态。
     * @param actorRole 实际操作者角色，自动过期使用SYSTEM。
     * @param reason 状态变更原因，拒绝时必填。
     * @param createdAt 记录创建UTC时刻。
     */
    public record HistoryResponse(
            String fromStatus,
            String toStatus,
            String actorRole,
            String reason,
            Instant createdAt) {}

    /**
     * 授权范围内的预约快照响应。
     *
     * @param id 预约唯一标识。
     * @param reservationNo 完整UUID预约编号，不是访问凭证。
     * @param dealerId 预约或资源所属门店ID。
     * @param dealerName 门店展示名称；预约中为创建时快照。
     * @param dealerAddress 创建预约时保存的门店地址快照。
     * @param modelId 全局车型唯一标识。
     * @param modelName 车型展示名称；预约中为创建时快照。
     * @param startAt 试驾开始UTC时刻。
     * @param endAt 试驾结束UTC时刻。
     * @param status 预约状态；筛选条件中可为空。
     * @param contactName 联系人，必填且最多30字符。
     * @param contactPhone 联系手机号；列表响应脱敏，授权详情才返回完整值。
     * @param note 可选备注，最多200字符。
     * @param createdAt 记录创建UTC时刻。
     * @param history 按业务发生顺序排列的状态历史，列表中为空集合。
     */
    public record ReservationResponse(
            String id,
            String reservationNo,
            String dealerId,
            String dealerName,
            String dealerAddress,
            String modelId,
            String modelName,
            Instant startAt,
            Instant endAt,
            String status,
            String contactName,
            String contactPhone,
            String note,
            Instant createdAt,
            List<HistoryResponse> history) {}

    /**
     * 门店拒绝原因输入。
     *
     * @param reason 状态变更原因，拒绝时必填。
     */
    public record ReasonRequest(@NotBlank @Size(max = 200) String reason) {}

    /**
     * 创建本店整点一小时时段的输入。
     *
     * @param modelId 全局车型唯一标识。
     * @param startAt 试驾开始UTC时刻。
     * @param capacity 时段容量，1至20，不能低于已分配量。
     */
    public record SlotRequest(
            @NotBlank String modelId, @NotNull Instant startAt, @Min(1) @Max(20) int capacity) {}

    /**
     * 仅允许调整容量与开放状态。
     *
     * @param capacity 时段容量，1至20，不能低于已分配量。
     * @param open 时段是否对新预约开放。
     */
    public record SlotUpdateRequest(@Min(1) @Max(20) int capacity, boolean open) {}

    /**
     * 本店车型开放状态输入。
     *
     * @param enabled 本店车型是否上架；下架只阻止新预约。
     */
    public record ModelUpdateRequest(boolean enabled) {}

    /**
     * 本店可编辑资料输入，不允许修改所属门店或城市。
     *
     * @param name 门店展示名称。
     * @param address 门店展示地址。
     * @param phone 门店联系电话。
     * @param businessOpen Shanghai本地营业开始时间。
     * @param businessClose Shanghai本地营业结束时间。
     */
    public record DealerUpdateRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 200) String address,
            @NotBlank @Size(max = 30) String phone,
            @NotNull LocalTime businessOpen,
            @NotNull LocalTime businessClose) {}

    /**
     * 门店指定日期履约量与全部未来待处理量。
     *
     * @param total 满足当前范围/筛选的记录总数。
     * @param pending 本店所有未来尚未到开始时间的待确认数量。
     * @param completed 指定日期内已完成数量。
     * @param noShow 指定日期内未到店数量。
     */
    public record DashboardResponse(long total, long pending, long completed, long noShow) {}
}

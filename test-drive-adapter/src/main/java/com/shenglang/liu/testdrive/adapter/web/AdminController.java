package com.shenglang.liu.testdrive.adapter.web;

import com.shenglang.liu.testdrive.app.*;
import com.shenglang.liu.testdrive.client.dto.ApiDtos.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@Profile("!skeleton")
public class AdminController {
    /** 从当前会话重新读取可信身份的入口。 */
    private final CurrentActor actor;

    /** 门店、车型及时段的目录/供给访问能力。 */
    private final CatalogApplicationService catalog;

    /** 预约用例或持久化端口；负责可信数据范围内的生命周期。 */
    private final ReservationApplicationService reservations;

    /** 通过构造器注入本入口依赖，避免隐藏的全局业务状态。 */
    public AdminController(
            CurrentActor actor,
            CatalogApplicationService catalog,
            ReservationApplicationService reservations) {
        this.actor = actor;
        this.catalog = catalog;
        this.reservations = reservations;
    }

    /** 查询指定门店；缺失时返回统一资源不存在错误。 */
    @GetMapping("/dealer")
    public DealerResponse dealer(Authentication a, HttpServletRequest r) {
        return catalog.dealer(actor.get(a, r).dealerId());
    }

    /** 更新本店资料并在同一事务记录资源审计。 */
    @PutMapping("/dealer")
    public DealerResponse saveDealer(
            Authentication a, HttpServletRequest r, @Valid @RequestBody DealerUpdateRequest body) {
        return catalog.saveDealer(
                actor.get(a, r),
                body.name(),
                body.address(),
                body.phone(),
                body.businessOpen(),
                body.businessClose());
    }

    /** 查询门店可用车型；管理场景可包含未上架的全局目录。 */
    @GetMapping("/models")
    public List<ModelResponse> models(Authentication a, HttpServletRequest r) {
        return catalog.models(actor.get(a, r).dealerId(), true);
    }

    /** 改变当前管理员所属门店的车型开放状态。 */
    @PutMapping("/models/{id}")
    public void model(
            Authentication a,
            HttpServletRequest r,
            @PathVariable String id,
            @RequestBody ModelUpdateRequest body) {
        catalog.enableModel(actor.get(a, r), id, body.enabled());
    }

    /** 按门店、可选车型和本地日期查询时段及不可约原因。 */
    @GetMapping("/slots")
    public List<SlotResponse> slots(
            Authentication a,
            HttpServletRequest r,
            @RequestParam(required = false) String modelId,
            @RequestParam(required = false) LocalDate date) {
        return catalog.slots(actor.get(a, r).dealerId(), modelId, date, true);
    }

    /** 在本店营业时间内创建整点一小时时段，并记录审计。 */
    @PostMapping("/slots")
    public SlotResponse createSlot(
            Authentication a, HttpServletRequest r, @Valid @RequestBody SlotRequest body) {
        return catalog.createSlot(actor.get(a, r), body.modelId(), body.startAt(), body.capacity());
    }

    /** 修改本店时段容量与开放状态，不改时间和归属。 */
    @PatchMapping("/slots/{id}")
    public SlotResponse slot(
            Authentication a,
            HttpServletRequest r,
            @PathVariable String id,
            @Valid @RequestBody SlotUpdateRequest body) {
        return catalog.updateSlot(actor.get(a, r), id, body.capacity(), body.open());
    }

    /** 返回本店有界预约列表，筛选与总数使用同一有效状态口径。 */
    @GetMapping("/reservations")
    public PageResponse<ReservationResponse> reservations(
            Authentication a,
            HttpServletRequest r,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) LocalDate date,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return reservations.list(actor.get(a, r), true, status, date, page, size);
    }

    /** 验证当前主体的数据范围，返回预约快照和状态历史。 */
    @GetMapping("/reservations/{id}")
    public ReservationResponse detail(
            Authentication a, HttpServletRequest r, @PathVariable String id) {
        return reservations.detail(actor.get(a, r), id, true);
    }

    /** 处理门店预约动作；缺少拒绝原因或时间/状态不合法时明确拒绝。 */
    @PostMapping("/reservations/{id}/{action:confirm|reject|complete|no-show}")
    public ReservationResponse action(
            Authentication a,
            HttpServletRequest r,
            @PathVariable String id,
            @PathVariable String action,
            @Valid @RequestBody(required = false) ReasonRequest body) {
        return ReservationController.requireActionResult(
                reservations.act(actor.get(a, r), id, action, body == null ? "" : body.reason()));
    }

    /** 汇总本店指定日期履约量和所有未来待处理量。 */
    @GetMapping("/dashboard")
    public DashboardResponse dashboard(
            Authentication a,
            HttpServletRequest r,
            @RequestParam(required = false) LocalDate date) {
        return reservations.dashboard(actor.get(a, r), date);
    }
}

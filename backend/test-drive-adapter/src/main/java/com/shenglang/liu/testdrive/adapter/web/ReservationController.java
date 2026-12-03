package com.shenglang.liu.testdrive.adapter.web;

import com.shenglang.liu.testdrive.app.*;
import com.shenglang.liu.testdrive.client.dto.ApiDtos.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.net.URI;

@RestController
@RequestMapping("/api/v1/reservations")
@Profile("!skeleton")
public class ReservationController {
    /** 当前入口依赖的应用用例，Controller不直接访问Mapper。 */
    private final ReservationApplicationService service;

    /** 从当前会话重新读取可信身份的入口。 */
    private final CurrentActor actor;

    /** 通过构造器注入本入口依赖，避免隐藏的全局业务状态。 */
    public ReservationController(ReservationApplicationService service, CurrentActor actor) {
        this.service = service;
        this.actor = actor;
    }

    /** 保存新记录；由调用方事务保证与相关名额和历史一起提交或回滚。 */
    @PostMapping
    public ResponseEntity<ReservationResponse> create(
            Authentication auth,
            HttpServletRequest servlet,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody CreateReservationRequest request) {
        var result =
                service.create(
                        actor.get(auth, servlet),
                        new ReservationApplicationService.CreateCommand(
                                request.slotId(),
                                request.contactName(),
                                request.contactPhone(),
                                request.note(),
                                request.noticeVersion(),
                                request.noticeAccepted(),
                                key));
        return ResponseEntity.status(result.replayed() ? 200 : 201)
                .location(URI.create("/api/v1/reservations/" + result.reservation().id()))
                .body(result.reservation());
    }

    /** 按可信客户或门店范围分页查询，必要时补处理当前页到期预约。 */
    @GetMapping
    public PageResponse<ReservationResponse> list(
            Authentication auth,
            HttpServletRequest request,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(actor.get(auth, request), false, status, null, page, size);
    }

    /** 验证当前主体的数据范围，返回预约快照和状态历史。 */
    @GetMapping("/{id}")
    public ReservationResponse detail(
            Authentication auth, HttpServletRequest request, @PathVariable String id) {
        return service.detail(actor.get(auth, request), id, false);
    }

    /** 取消本人尚未开始的预约；释放与历史在同一事务内完成。 */
    @PostMapping("/{id}/cancel")
    public ReservationResponse cancel(
            Authentication auth, HttpServletRequest request, @PathVariable String id) {
        return requireActionResult(service.act(actor.get(auth, request), id, "cancel", "客户取消"));
    }

    /** 事务提交后再提示预约已过期，避免409异常回滚名额释放。 */
    static ReservationResponse requireActionResult(ReservationResponse response) {
        if (response.status().equals("EXPIRED")) {
            throw new ApplicationException("INVALID_STATUS", "预约已过期，请刷新后查看");
        }
        return response;
    }
}

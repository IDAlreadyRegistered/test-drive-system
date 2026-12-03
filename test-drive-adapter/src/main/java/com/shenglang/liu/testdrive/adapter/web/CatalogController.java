package com.shenglang.liu.testdrive.adapter.web;

import com.shenglang.liu.testdrive.app.CatalogApplicationService;
import com.shenglang.liu.testdrive.client.dto.ApiDtos.*;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/dealers")
@Profile("!skeleton")
public class CatalogController {
    /** 当前入口依赖的应用用例，Controller不直接访问Mapper。 */
    private final CatalogApplicationService service;

    /** 通过构造器注入本入口依赖，避免隐藏的全局业务状态。 */
    public CatalogController(CatalogApplicationService service) {
        this.service = service;
    }

    /** 按可选城市返回有界门店列表，不包含客户数据。 */
    @GetMapping
    public List<DealerResponse> dealers(@RequestParam(required = false) String city) {
        return service.dealers(city);
    }

    /** 查询指定门店；缺失时返回统一资源不存在错误。 */
    @GetMapping("/{id}")
    public DealerResponse dealer(@PathVariable String id) {
        return service.dealer(id);
    }

    /** 查询门店可用车型；管理场景可包含未上架的全局目录。 */
    @GetMapping("/{id}/models")
    public List<ModelResponse> models(@PathVariable String id) {
        return service.models(id, false);
    }

    /** 按门店、可选车型和本地日期查询时段及不可约原因。 */
    @GetMapping("/{id}/slots")
    public List<SlotResponse> slots(
            @PathVariable String id,
            @RequestParam(required = false) String modelId,
            @RequestParam(required = false) LocalDate date) {
        return service.slots(id, modelId, date, false);
    }
}

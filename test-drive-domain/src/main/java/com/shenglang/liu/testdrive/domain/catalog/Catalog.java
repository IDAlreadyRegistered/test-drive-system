package com.shenglang.liu.testdrive.domain.catalog;

import java.time.LocalTime;
import com.shenglang.liu.testdrive.domain.reservation.TestDriveSlot;

/** 目录业务投影，不包含ORM类型或HTTP契约。 */
public final class Catalog {
    /** 工具类不允许实例化。 */
    private Catalog() {}

    /**
     * 门店业务投影。
     *
     * @param id 门店唯一标识。
     * @param name 门店展示名称。
     * @param city 门店所在城市。
     * @param address 门店展示地址。
     * @param phone 门店联系电话。
     * @param businessOpen Shanghai本地营业开始时间。
     * @param businessClose Shanghai本地营业结束时间。
     */
    public record Dealer(
            String id,
            String name,
            String city,
            String address,
            String phone,
            LocalTime businessOpen,
            LocalTime businessClose) {}

    /**
     * 车型与本店启用状态投影。
     *
     * @param id 全局车型唯一标识。
     * @param name 车型展示名称。
     * @param description 车型展示说明。
     * @param enabled 本店车型是否上架；下架只阻止新预约。
     */
    public record Model(String id, String name, String description, boolean enabled) {}

    /**
     * 门店车型关系及预约创建所需快照。
     *
     * @param id 门店车型关系唯一标识。
     * @param dealerId 预约或资源所属门店ID。
     * @param modelId 全局车型唯一标识。
     * @param enabled 本店车型是否上架；下架只阻止新预约。
     * @param dealerName 门店展示名称；预约中为创建时快照。
     * @param modelName 车型展示名称；预约中为创建时快照。
     * @param address 门店展示地址。
     * @param businessOpen Shanghai本地营业开始时间。
     * @param businessClose Shanghai本地营业结束时间。
     */
    public record Offering(
            String id,
            String dealerId,
            String modelId,
            boolean enabled,
            String dealerName,
            String modelName,
            String address,
            LocalTime businessOpen,
            LocalTime businessClose) {}

    /**
     * 时段及其门店车型业务投影。
     *
     * @param slot 时段领域对象。
     * @param offering 对应门店车型业务投影。
     */
    public record Slot(TestDriveSlot slot, Offering offering) {}
}

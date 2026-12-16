package com.example.javacustom.support;

import java.util.List;
import java.util.Set;

/**
 * 预定物品状态常量。
 */
public final class PropertyReservationStatus {

    private PropertyReservationStatus() {
    }

    /** 未发布 */
    public static final String UNPUBLISHED = "UNPUBLISHED";

    /** 预定中 */
    public static final String RESERVING = "RESERVING";

    /** 制作中 */
    public static final String PRODUCING = "PRODUCING";

    /** 结尾款 */
    public static final String FINAL_PAYMENT = "FINAL_PAYMENT";

    /** 完结 */
    public static final String COMPLETED = "COMPLETED";

    /** 按流转顺序排列的全部状态 */
    public static final List<String> ORDERED = List.of(
            UNPUBLISHED, RESERVING, PRODUCING, FINAL_PAYMENT, COMPLETED);

    /** 所有合法状态 */
    public static final Set<String> ALL = Set.of(
            UNPUBLISHED, RESERVING, PRODUCING, FINAL_PAYMENT, COMPLETED);
}

package com.example.javacustom.support;

import java.util.Map;
import java.util.Set;

/**
 * NFC 设备状态常量与状态机。
 * <p>
 * 状态流转关系见 {@link #TRANSITIONS}：只有白名单内的流转才被允许，避免通过通用更新接口
 * 把已回收/已禁用的设备直接改回"已发放"，绕过校验。
 */
public final class NfcDeviceStatus {

    private NfcDeviceStatus() {
    }

    /** 未发放 */
    public static final String UNISSUED = "unissued";

    /** 已发放给员工 */
    public static final String ISSUED_TO_STAFF = "issued_to_staff";

    /** 已发放给访客 */
    public static final String ISSUED_TO_VISITOR = "issued_to_visitor";

    /** 已回收 */
    public static final String RECYCLED = "recycled";

    /** 已禁用 */
    public static final String DISABLED = "disabled";

    /** 所有有效状态集合 */
    public static final Set<String> ALL = Set.of(
            UNISSUED, ISSUED_TO_STAFF, ISSUED_TO_VISITOR, RECYCLED, DISABLED);

    /**
     * 状态流转白名单：key = 当前状态，value = 允许流转到的目标状态集合。
     * <p>
     * 说明：
     * <ul>
     *     <li>未发放：可发给员工/访客，也可直接回收、禁用；</li>
     *     <li>已发放给员工：可转发给访客（员工代访客借卡）、回收、禁用；</li>
     *     <li>已发放给访客：可收回给员工、回收、禁用；</li>
     *     <li>已回收：可再次发放（同一张卡复用），也可禁用；</li>
     *     <li>已禁用：仅可恢复为未发放，或转为回收（报废入库）。</li>
     * </ul>
     */
    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            UNISSUED, Set.of(ISSUED_TO_STAFF, ISSUED_TO_VISITOR, RECYCLED, DISABLED),
            ISSUED_TO_STAFF, Set.of(ISSUED_TO_VISITOR, RECYCLED, DISABLED),
            ISSUED_TO_VISITOR, Set.of(ISSUED_TO_STAFF, RECYCLED, DISABLED),
            RECYCLED, Set.of(ISSUED_TO_STAFF, ISSUED_TO_VISITOR, DISABLED),
            DISABLED, Set.of(UNISSUED, RECYCLED)
    );

    /**
     * 判断状态值是否为合法状态。
     *
     * @param status 状态值
     * @return true 表示合法
     */
    public static boolean isValid(String status) {
        return status != null && ALL.contains(status);
    }

    /**
     * 判断状态流转是否被允许。
     * <p>
     * 目标状态与当前状态相同时视为幂等操作（例如同一员工续期重新发放），直接允许。
     *
     * @param from 当前状态
     * @param to   目标状态
     * @return true 表示允许流转
     */
    public static boolean canTransit(String from, String to) {
        if (!isValid(to) || !isValid(from)) {
            return false;
        }
        if (from.equals(to)) {
            return true;
        }
        return TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }
}

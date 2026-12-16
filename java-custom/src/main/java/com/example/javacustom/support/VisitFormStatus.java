package com.example.javacustom.support;

import java.util.Set;

/**
 * 访客申请单状态常量。
 */
public final class VisitFormStatus {

    private VisitFormStatus() {
    }

    /** 待审批 */
    public static final String PENDING = "待审批";

    /** 已通过 */
    public static final String APPROVED = "已通过";

    /** 已拒绝 */
    public static final String REJECTED = "已拒绝";

    /** 所有合法状态 */
    public static final Set<String> ALL = Set.of(PENDING, APPROVED, REJECTED);

    /**
     * 合法的审批结果集合。
     * <p>
     * 注意：审批结果不包含"待审批"，避免通过审批接口把已通过的申请单改回待审批。
     */
    public static final Set<String> AUDITABLE = Set.of(APPROVED, REJECTED);
}

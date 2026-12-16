package com.example.javacustom.support;

import java.util.Set;

/**
 * 员工记录审批状态常量（请假 / 报销共用）。
 */
public final class EmployeeAuditStatus {

    private EmployeeAuditStatus() {
    }

    /** 待审批 */
    public static final String PENDING = "PENDING";

    /** 已通过 */
    public static final String APPROVED = "APPROVED";

    /** 已驳回 */
    public static final String REJECTED = "REJECTED";

    /** 所有状态集合 */
    public static final Set<String> ALL = Set.of(PENDING, APPROVED, REJECTED);

    /**
     * 判断状态值是否为合法审批状态。
     *
     * @param status 状态值
     * @return true 表示合法
     */
    public static boolean isValid(String status) {
        return status != null && ALL.contains(status);
    }
}

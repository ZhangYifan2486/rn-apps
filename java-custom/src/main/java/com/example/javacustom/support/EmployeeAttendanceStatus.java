package com.example.javacustom.support;

import java.time.LocalTime;
import java.util.Set;

/**
 * 员工考勤状态常量（员工状态菜单展示值）。
 * <p>
 * 状态含义（上下班时间优先取字典 work_start_time / work_end_time 配置，此处为兜底默认值）：
 * <ul>
 *     <li>请假：最新已批准请假覆盖当前时间（或所选日期）；</li>
 *     <li>准点：已按时打卡上班（不晚于上班时间），且尚未打下班卡、当前未超过下班时间；</li>
 *     <li>迟到：无有效打卡记录（NFC 尚未接入时默认迟到）或上班打卡晚于上班时间；</li>
 *     <li>早退：已打下班卡但早于下班时间；</li>
 *     <li>下班：已打下班卡且不早于下班时间；</li>
 *     <li>未退：已打上班卡、当前已过下班时间但仍未打下班卡。</li>
 * </ul>
 */
public final class EmployeeAttendanceStatus {

    private EmployeeAttendanceStatus() {
    }

    /** 准点 */
    public static final String ON_TIME = "准点";

    /** 迟到 */
    public static final String LATE = "迟到";

    /** 请假 */
    public static final String LEAVE = "请假";

    /** 早退 */
    public static final String EARLY_LEAVE = "早退";

    /** 下班 */
    public static final String OFF_WORK = "下班";

    /** 未退 */
    public static final String NOT_LEFT = "未退";

    /** 所有状态集合 */
    public static final Set<String> ALL = Set.of(
            ON_TIME, LATE, LEAVE, EARLY_LEAVE, OFF_WORK, NOT_LEFT);

    /** 默认上班时间（字典 work_start_time 未配置时的兜底值）：晚于此时刻打卡视为迟到 */
    public static final LocalTime WORK_START = LocalTime.of(8, 0);

    /** 默认下班时间（字典 work_end_time 未配置时的兜底值）：早于此时刻打下班卡视为早退 */
    public static final LocalTime WORK_END = LocalTime.of(17, 0);
}

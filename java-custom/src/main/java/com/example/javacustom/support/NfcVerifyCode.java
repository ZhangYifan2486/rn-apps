package com.example.javacustom.support;

/**
 * NFC 校验结果码，供读取终端判断是否执行门禁。
 */
public final class NfcVerifyCode {

    private NfcVerifyCode() {
    }

    /** 校验通过，允许通行 */
    public static final String PASS = "PASS";

    /** SN 未注册 / 设备不存在 */
    public static final String DEVICE_NOT_FOUND = "DEVICE_NOT_FOUND";

    /** 设备未发放 */
    public static final String DEVICE_NOT_ISSUED = "DEVICE_NOT_ISSUED";

    /** 设备已回收 */
    public static final String DEVICE_RECYCLED = "DEVICE_RECYCLED";

    /** 设备已禁用 */
    public static final String DEVICE_DISABLED = "DEVICE_DISABLED";

    /** 未到生效时间 */
    public static final String NOT_STARTED = "NOT_STARTED";

    /** 已过有效期 */
    public static final String EXPIRED = "EXPIRED";

    /** 状态异常，禁止通行 */
    public static final String STATUS_INVALID = "STATUS_INVALID";

    /** 持卡员工不存在或已离职（设备绑定的人已失效） */
    public static final String STAFF_NOT_FOUND = "STAFF_NOT_FOUND";

    /** 设备绑定的访客不存在 */
    public static final String VISITOR_NOT_FOUND = "VISITOR_NOT_FOUND";

    /** 访客没有已通过的来访申请单，禁止通行 */
    public static final String VISIT_NOT_APPROVED = "VISIT_NOT_APPROVED";

    /** 访客不在已审批的来访时段内（申请单已过期或尚未开始） */
    public static final String VISIT_EXPIRED = "VISIT_EXPIRED";
}

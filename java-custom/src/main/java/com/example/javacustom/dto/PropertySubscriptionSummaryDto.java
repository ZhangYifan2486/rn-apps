package com.example.javacustom.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 订阅管理统计汇总。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PropertySubscriptionSummaryDto {

    /** 订阅总数 */
    private long totalCount;

    /** 生效中数量 */
    private long activeCount;

    /** 即将到期数量（7 天内） */
    private long expiringSoonCount;

    /** 已过期数量 */
    private long expiredCount;

    /** 尚未开始数量 */
    private long notStartedCount;

    /** 价格合计 */
    private BigDecimal totalPrice;

    /** 用量合计 */
    private BigDecimal totalUsage;

    /** 总量合计 */
    private BigDecimal totalQuota;
}

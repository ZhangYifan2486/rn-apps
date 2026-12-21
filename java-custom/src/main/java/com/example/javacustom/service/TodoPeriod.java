package com.example.javacustom.service;

import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

public enum TodoPeriod {
    ONCE, WEEKLY, MONTHLY;

    public static TodoPeriod resolve(String requested, String existing) {
        String value = requested == null ? existing : requested;
        if (value == null) return ONCE;
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "重复周期仅支持一次性、每周或每月");
        }
    }

    public record Range(LocalDate start, LocalDate end) {}

    public Range range(LocalDate today, LocalDate start, LocalDate end) {
        return switch (this) {
            case ONCE -> {
                if (start != null && end != null && end.isBefore(start)) {
                    throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "结束日期不能早于开始日期");
                }
                yield new Range(start, end);
            }
            case WEEKLY -> {
                LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                yield new Range(monday, monday.plusDays(6));
            }
            case MONTHLY -> new Range(today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth()));
        };
    }
}

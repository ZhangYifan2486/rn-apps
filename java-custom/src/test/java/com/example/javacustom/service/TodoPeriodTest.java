package com.example.javacustom.service;

import com.example.javacustom.support.BusinessException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static com.example.javacustom.service.TodoPeriod.*;
import static org.assertj.core.api.Assertions.*;

class TodoPeriodTest {
    @Test
    void oldClientsDefaultToOnceAndPreserveExistingPeriod() {
        assertThat(resolve(null, null)).isEqualTo(ONCE);
        assertThat(resolve(null, "WEEKLY")).isEqualTo(WEEKLY);
        assertThat(resolve("ONCE", "MONTHLY")).isEqualTo(ONCE);
        assertThatThrownBy(() -> resolve("DAILY", null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void onceAllowsOptionalDatesAndValidatesOrder() {
        LocalDate today = LocalDate.of(2026, 12, 20);
        assertThat(ONCE.range(today, null, null)).isEqualTo(new Range(null, null));
        assertThat(ONCE.range(today, today, null)).isEqualTo(new Range(today, null));
        assertThatThrownBy(() -> ONCE.range(today, today, today.minusDays(1)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void mondayToSundaySpansYearBoundaryAndIgnoresManualDates() {
        LocalDate monday = LocalDate.of(2026, 12, 28);
        LocalDate sunday = LocalDate.of(2027, 1, 3);
        assertThat(WEEKLY.range(monday, sunday, monday)).isEqualTo(new Range(monday, sunday));
        assertThat(WEEKLY.range(sunday, null, null)).isEqualTo(new Range(monday, sunday));
        assertThat(WEEKLY.range(sunday.plusDays(1), null, null).start()).isEqualTo(sunday.plusDays(1));
    }

    @Test
    void monthUsesActualLastDay() {
        LocalDate leap = LocalDate.of(2028, 2, 29);
        assertThat(MONTHLY.range(leap, null, null)).isEqualTo(new Range(leap.withDayOfMonth(1), leap));
        assertThat(MONTHLY.range(leap.minusYears(1), null, null).end().getDayOfMonth()).isEqualTo(28);
        assertThat(MONTHLY.range(leap.plusDays(1), null, null).end().getDayOfMonth()).isEqualTo(31);
    }
}

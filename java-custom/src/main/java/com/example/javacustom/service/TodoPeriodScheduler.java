package com.example.javacustom.service;

import com.example.javacustom.mapper.BizTodoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
public class TodoPeriodScheduler implements ApplicationRunner {
    private final BizTodoMapper mapper;

    @Override
    public void run(ApplicationArguments args) {
        // 停机跨过多个周期时直接推进到当前周期。
        refresh();
    }

    @Scheduled(cron = "0 0 0 * * *")
    public void refresh() {
        LocalDate today = LocalDate.now();
        for (TodoPeriod period : List.of(TodoPeriod.WEEKLY, TodoPeriod.MONTHLY)) {
            TodoPeriod.Range range = period.range(today, null, null);
            mapper.advancePeriod(period.name(), range.start(), range.end());
        }
    }
}

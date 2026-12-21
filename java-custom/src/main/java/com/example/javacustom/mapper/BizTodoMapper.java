package com.example.javacustom.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.javacustom.entity.BizTodo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;

/**
 * 待办 Mapper。
 */
@Mapper
public interface BizTodoMapper extends BaseMapper<BizTodo> {
    // 条件与重置在同一条 SQL 中执行，多个实例同时刷新也不会覆盖本期完成状态。
    @Update("""
            UPDATE biz_todo
               SET start_date = #{start}, end_date = #{end}, status = 'CREATED',
                   updated_at = CURRENT_TIMESTAMP
             WHERE repeat_type = #{type} AND (end_date IS NULL OR end_date < #{start})
            """)
    int advancePeriod(@Param("type") String type, @Param("start") LocalDate start,
                      @Param("end") LocalDate end);
}

package com.example.javacustom.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.javacustom.entity.BizTodo;
import org.apache.ibatis.annotations.Mapper;

/**
 * 待办 Mapper。
 */
@Mapper
public interface BizTodoMapper extends BaseMapper<BizTodo> {
}

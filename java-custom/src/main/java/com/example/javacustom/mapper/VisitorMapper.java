package com.example.javacustom.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.javacustom.entity.Visitor;
import org.apache.ibatis.annotations.Mapper;

/**
 * 访客 Mapper。
 */
@Mapper
public interface VisitorMapper extends BaseMapper<Visitor> {
}

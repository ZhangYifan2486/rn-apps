package com.example.javacustom.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.javacustom.entity.SysDepartment;
import org.apache.ibatis.annotations.Mapper;

/**
 * 部门 Mapper。
 */
@Mapper
public interface SysDepartmentMapper extends BaseMapper<SysDepartment> {
}

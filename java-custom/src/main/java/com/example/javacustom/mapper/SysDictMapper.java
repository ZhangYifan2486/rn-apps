package com.example.javacustom.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.javacustom.entity.SysDict;
import org.apache.ibatis.annotations.Mapper;

/**
 * 系统字典 Mapper。
 */
@Mapper
public interface SysDictMapper extends BaseMapper<SysDict> {
}

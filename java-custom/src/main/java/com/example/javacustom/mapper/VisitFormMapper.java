package com.example.javacustom.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.javacustom.entity.VisitForm;
import org.apache.ibatis.annotations.Mapper;

/**
 * 访客申请单 Mapper，对应表 visit_form。
 */
@Mapper
public interface VisitFormMapper extends BaseMapper<VisitForm> {
}

package com.example.javacustom.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.javacustom.entity.BusinessTrip;
import org.apache.ibatis.annotations.Mapper;

/**
 * 出差记录 Mapper。
 */
@Mapper
public interface BusinessTripMapper extends BaseMapper<BusinessTrip> {
}

package com.example.javacustom.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.javacustom.entity.OvertimeRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 加班记录 Mapper。
 */
@Mapper
public interface OvertimeRecordMapper extends BaseMapper<OvertimeRecord> {
}

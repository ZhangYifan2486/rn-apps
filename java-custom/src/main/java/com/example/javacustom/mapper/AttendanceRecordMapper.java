package com.example.javacustom.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.javacustom.entity.AttendanceRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 考勤记录 Mapper。
 */
@Mapper
public interface AttendanceRecordMapper extends BaseMapper<AttendanceRecord> {
}

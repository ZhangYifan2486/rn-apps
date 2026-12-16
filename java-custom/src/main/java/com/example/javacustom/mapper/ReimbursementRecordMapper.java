package com.example.javacustom.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.javacustom.entity.ReimbursementRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 报销记录 Mapper。
 */
@Mapper
public interface ReimbursementRecordMapper extends BaseMapper<ReimbursementRecord> {
}

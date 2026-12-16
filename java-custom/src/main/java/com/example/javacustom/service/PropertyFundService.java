package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.PropertyFundDto;
import com.example.javacustom.dto.PropertyFundOptionDto;
import com.example.javacustom.dto.PropertyFundTransactionDto;
import com.example.javacustom.entity.PropertyFund;
import com.example.javacustom.entity.PropertyFundLog;

import java.time.LocalDateTime;
import java.util.List;

public interface PropertyFundService {

    IPage<PropertyFund> queryPage(long current, long size, String keyword, String status);

    List<PropertyFundOptionDto> listOptions();

    PropertyFund findById(Long id);

    PropertyFund create(PropertyFundDto dto, String operatorUsername);

    PropertyFund update(Long id, PropertyFundDto dto, String operatorUsername);

    PropertyFund transact(Long id, PropertyFundTransactionDto dto, String operatorUsername);

    void archive(Long id, String operatorUsername, String remark);

    IPage<PropertyFundLog> queryLogs(Long fundId, long current, long size);

    IPage<PropertyFundLog> queryLogPage(long current, long size, Long fundId, String action,
                                        Long categoryId, String category, Long responsibleStaffId, String location,
                                        String recipient, String keyword, LocalDateTime startAt,
                                        LocalDateTime endAt);
}

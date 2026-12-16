package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.PropertyAssetDto;
import com.example.javacustom.entity.PropertyAsset;
import com.example.javacustom.entity.PropertyAssetLog;

import java.time.LocalDateTime;
import java.util.List;

public interface PropertyAssetService {

    List<PropertyAsset> listTree();

    PropertyAsset findById(Long id);

    PropertyAsset create(PropertyAssetDto dto, String operatorUsername);

    PropertyAsset update(Long id, PropertyAssetDto dto, String operatorUsername);

    void consume(Long id, String operatorUsername, String remark);

    void archive(Long id, String operatorUsername, String remark);

    IPage<PropertyAssetLog> queryLogs(Long assetId, long current, long size);

    IPage<PropertyAssetLog> queryLogPage(long current, long size, Long assetId, String category,
                                         String action, LocalDateTime startAt, LocalDateTime endAt);
}

package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.PropertySubscriptionDto;
import com.example.javacustom.dto.PropertySubscriptionSummaryDto;
import com.example.javacustom.entity.PropertySubscription;

public interface PropertySubscriptionService {

    IPage<PropertySubscription> queryPage(long current, long size, String keyword);

    PropertySubscription findById(Long id);

    PropertySubscription create(PropertySubscriptionDto dto, String operatorUsername);

    PropertySubscription update(Long id, PropertySubscriptionDto dto, String operatorUsername);

    void delete(Long id);

    PropertySubscriptionSummaryDto summary();
}

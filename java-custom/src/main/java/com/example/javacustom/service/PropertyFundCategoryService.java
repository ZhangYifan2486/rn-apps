package com.example.javacustom.service;

import com.example.javacustom.dto.PropertyFundCategoryDto;
import com.example.javacustom.entity.PropertyFundCategory;

import java.util.List;

public interface PropertyFundCategoryService {

    List<PropertyFundCategory> listAll(String status);

    List<PropertyFundCategory> listActive();

    PropertyFundCategory findById(Long id);

    PropertyFundCategory findActiveById(Long id);

    PropertyFundCategory findActiveByName(String name);

    PropertyFundCategory create(PropertyFundCategoryDto dto);

    PropertyFundCategory update(Long id, PropertyFundCategoryDto dto);

    void deactivate(Long id);
}

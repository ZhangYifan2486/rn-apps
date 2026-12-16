package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.PropertyReservationDto;
import com.example.javacustom.dto.PropertyReservationStatusDto;
import com.example.javacustom.entity.PropertyReservation;
import com.example.javacustom.entity.PropertyReservationLog;

import java.util.List;

public interface PropertyReservationService {

    List<PropertyReservation> listAll();

    PropertyReservation findById(Long id);

    PropertyReservation create(PropertyReservationDto dto, String operatorUsername);

    PropertyReservation update(Long id, PropertyReservationDto dto, String operatorUsername);

    PropertyReservation updateStatus(Long id, PropertyReservationStatusDto dto, String operatorUsername);

    void delete(Long id);

    IPage<PropertyReservationLog> queryLogs(Long id, long current, long size);
}

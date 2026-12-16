package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.javacustom.dto.PropertyReservationDto;
import com.example.javacustom.dto.PropertyReservationStatusDto;
import com.example.javacustom.entity.PropertyReservation;
import com.example.javacustom.entity.PropertyReservationLog;
import com.example.javacustom.mapper.PropertyReservationLogMapper;
import com.example.javacustom.mapper.PropertyReservationMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.support.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PropertyReservationServiceImplTest {

    @Mock
    private PropertyReservationMapper reservationMapper;

    @Mock
    private PropertyReservationLogMapper logMapper;

    @Mock
    private SysStaffMapper staffMapper;

    private PropertyReservationServiceImpl reservationService;

    @BeforeEach
    void setUp() {
        reservationService = new PropertyReservationServiceImpl(logMapper, staffMapper);
        ReflectionTestUtils.setField(reservationService, "baseMapper", reservationMapper);
    }

    @Test
    void recordsStatusChangeLog() {
        PropertyReservation current = reservation(1L, "RESERVING");
        when(reservationMapper.selectOne(ArgumentMatchers.<Wrapper<PropertyReservation>>any()))
                .thenReturn(current);
        when(reservationMapper.updateById(ArgumentMatchers.any(PropertyReservation.class))).thenReturn(1);
        when(reservationMapper.selectById(1L)).thenReturn(reservation(1L, "PRODUCING"));
        when(logMapper.insert(ArgumentMatchers.any(PropertyReservationLog.class))).thenReturn(1);

        PropertyReservationStatusDto dto = new PropertyReservationStatusDto();
        dto.setStatus("PRODUCING");
        dto.setRemark("开始制作");

        reservationService.updateStatus(1L, dto, "admin");

        ArgumentCaptor<PropertyReservationLog> captor = ArgumentCaptor.forClass(PropertyReservationLog.class);
        verify(logMapper).insert(captor.capture());
        assertEquals("STATUS", captor.getValue().getAction());
        assertEquals("RESERVING", captor.getValue().getStatusBefore());
        assertEquals("PRODUCING", captor.getValue().getStatusAfter());
        assertEquals("开始制作", captor.getValue().getRemark());
    }

    @Test
    void rejectsChangingStatusOfCompletedReservation() {
        when(reservationMapper.selectOne(ArgumentMatchers.<Wrapper<PropertyReservation>>any()))
                .thenReturn(reservation(1L, "COMPLETED"));

        PropertyReservationStatusDto dto = new PropertyReservationStatusDto();
        dto.setStatus("PRODUCING");

        assertThrows(BusinessException.class, () -> reservationService.updateStatus(1L, dto, "admin"));

        verify(reservationMapper, never()).updateById(ArgumentMatchers.any(PropertyReservation.class));
        verify(logMapper, never()).insert(ArgumentMatchers.any(PropertyReservationLog.class));
    }

    @Test
    void createRecordsInitialStatusLog() {
        PropertyReservation[] stored = new PropertyReservation[1];
        when(reservationMapper.insert(ArgumentMatchers.any(PropertyReservation.class))).thenAnswer(invocation -> {
            stored[0] = invocation.getArgument(0);
            stored[0].setId(9L);
            return 1;
        });
        when(reservationMapper.selectById(9L)).thenAnswer(invocation -> stored[0]);
        when(logMapper.insert(ArgumentMatchers.any(PropertyReservationLog.class))).thenReturn(1);

        PropertyReservationDto dto = new PropertyReservationDto();
        dto.setName("定制礼盒");
        dto.setImageUrl("/public/images/demo.png");
        dto.setStatus("RESERVING");
        dto.setTotalAmount(new BigDecimal("200.00"));

        reservationService.create(dto, "admin");

        assertEquals("/public/images/demo.png", stored[0].getImageUrl());
        ArgumentCaptor<PropertyReservationLog> captor = ArgumentCaptor.forClass(PropertyReservationLog.class);
        verify(logMapper).insert(captor.capture());
        assertEquals("CREATE", captor.getValue().getAction());
        assertEquals("RESERVING", captor.getValue().getStatusAfter());
    }

    @Test
    void deleteRemovesLogsAndReservation() {
        when(reservationMapper.selectOne(ArgumentMatchers.<Wrapper<PropertyReservation>>any()))
                .thenReturn(reservation(1L, "RESERVING"));
        when(reservationMapper.deleteById(1L)).thenReturn(1);

        reservationService.delete(1L);

        verify(logMapper).delete(ArgumentMatchers.<Wrapper<PropertyReservationLog>>any());
        verify(reservationMapper).deleteById(1L);
    }

    private PropertyReservation reservation(Long id, String status) {
        PropertyReservation reservation = new PropertyReservation();
        reservation.setId(id);
        reservation.setName("预定项");
        reservation.setStatus(status);
        reservation.setTotalAmount(new BigDecimal("100.00"));
        return reservation;
    }
}

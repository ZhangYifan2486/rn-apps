package com.example.javacustom.service;

import com.example.javacustom.entity.AttendanceRecord;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.mapper.AttendanceRecordMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.service.impl.EmployeeManagementServiceImpl;
import com.example.javacustom.support.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AmapAddressServiceTest {
    @Mock HttpClient client;
    @Mock HttpResponse<String> response;
    @Mock AttendanceRecordMapper attendance;
    @Mock SysStaffMapper staff;
    @Mock AmapAddressService amap;
    @InjectMocks EmployeeManagementServiceImpl employees;

    @Test
    void convertsBeforeLookingUpAddress() throws Exception {
        when(client.send(any(), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(response);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn(
                "{\"status\":\"1\",\"locations\":\"116.1234567,39.1234567\"}",
                "{\"status\":\"1\",\"regeocode\":{\"formatted_address\":\"北京市示例路1号\"}}");
        String result = new AmapAddressService("fake", client).lookup(new BigDecimal("116"), new BigDecimal("39"));
        assertEquals("北京市示例路1号", result);
        var requests = ArgumentCaptor.forClass(HttpRequest.class);
        verify(client, times(2)).send(requests.capture(), any());
        assertTrue(requests.getAllValues().getFirst().uri().getQuery().contains("coordsys=gps&locations=116.000000,39.000000"));
        assertTrue(requests.getValue().uri().getQuery().contains("location=116.123457,39.123457"));
    }

    @Test
    void missingKeyAndInvalidCoordinatesDoNotCallProvider() {
        assertThrows(BusinessException.class, () -> new AmapAddressService("", client).lookup(BigDecimal.ONE, BigDecimal.ONE));
        assertThrows(BusinessException.class, () -> new AmapAddressService("fake", client).lookup(null, BigDecimal.ONE));
        verifyNoInteractions(client);
    }

    @Test
    void rejectsOtherEmployeesBeforeLookup() {
        var record = new AttendanceRecord();
        record.setStaffId(2L);
        var user = new SysStaff();
        user.setId(1L);
        when(attendance.selectById(10L)).thenReturn(record);
        when(staff.selectOne(any())).thenReturn(user);
        var error = assertThrows(BusinessException.class,
                () -> employees.attendanceAddress("alice", "STAFF", 10L, "checkIn"));
        assertEquals(403, error.getCode());
        verifyNoInteractions(amap);
    }

    @Test
    void usesRequestedPunchCoordinates() {
        var record = new AttendanceRecord();
        record.setCheckInLongitude(BigDecimal.ONE);
        record.setCheckInLatitude(BigDecimal.TEN);
        record.setCheckOutLongitude(BigDecimal.TEN);
        record.setCheckOutLatitude(BigDecimal.ZERO);
        when(attendance.selectById(10L)).thenReturn(record);
        employees.attendanceAddress("admin", "ADMIN", 10L, "checkIn");
        employees.attendanceAddress("admin", "ADMIN", 10L, "checkOut");
        verify(amap).lookup(BigDecimal.ONE, BigDecimal.TEN);
        verify(amap).lookup(BigDecimal.TEN, BigDecimal.ZERO);
    }
}

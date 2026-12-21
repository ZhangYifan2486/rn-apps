package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.javacustom.dto.PropertyAssetDto;
import com.example.javacustom.entity.PropertyAsset;
import com.example.javacustom.entity.PropertyAssetLog;
import com.example.javacustom.mapper.PropertyAssetLogMapper;
import com.example.javacustom.mapper.PropertyAssetMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.support.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PropertyAssetServiceImplTest {

    @Mock
    private PropertyAssetMapper assetMapper;

    @Mock
    private PropertyAssetLogMapper logMapper;

    @Mock
    private SysStaffMapper staffMapper;

    private PropertyAssetServiceImpl assetService;

    @org.junit.jupiter.api.AfterEach
    void clearScope() {
        org.springframework.web.context.request.RequestContextHolder.resetRequestAttributes();
    }

    @BeforeEach
    void setUp() {
        var request = new org.springframework.mock.web.MockHttpServletRequest();
        request.setAttribute("loginUserType", "ADMIN");
        org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
            new org.springframework.web.context.request.ServletRequestAttributes(request));
        assetService = new PropertyAssetServiceImpl(logMapper, staffMapper);
        ReflectionTestUtils.setField(assetService, "baseMapper", assetMapper);
    }

    @Test
    void preventsArchivingParentWithActiveChildren() {
        when(assetMapper.selectOne(ArgumentMatchers.<Wrapper<PropertyAsset>>any()))
                .thenReturn(asset(1L, null));
        when(assetMapper.selectCount(ArgumentMatchers.<Wrapper<PropertyAsset>>any())).thenReturn(1L);

        assertThrows(BusinessException.class, () -> assetService.archive(1L, "admin", null));

        verify(assetMapper, never()).updateById(ArgumentMatchers.any(PropertyAsset.class));
        verify(logMapper, never()).insert(ArgumentMatchers.any(PropertyAssetLog.class));
    }

    @Test
    void rejectsParentAssignmentThatWouldCreateACycle() {
        PropertyAsset current = asset(1L, null);
        PropertyAsset proposedParent = asset(2L, 1L);
        when(assetMapper.selectOne(ArgumentMatchers.<Wrapper<PropertyAsset>>any())).thenReturn(current);
        when(assetMapper.selectById(2L)).thenReturn(proposedParent);

        PropertyAssetDto dto = new PropertyAssetDto();
        dto.setParentId(2L);
        dto.setName("子资产");
        dto.setEstimatedValue(BigDecimal.ZERO);

        assertThrows(BusinessException.class, () -> assetService.update(1L, dto, "admin"));

        verify(assetMapper, never()).updateById(ArgumentMatchers.any(PropertyAsset.class));
        verify(logMapper, never()).insert(ArgumentMatchers.any(PropertyAssetLog.class));
    }

    @Test
    void recordsPurchaseWhenNewAssetHasPurchasePrice() {
        PropertyAsset[] storedAsset = new PropertyAsset[1];
        when(assetMapper.insert(ArgumentMatchers.any(PropertyAsset.class))).thenAnswer(invocation -> {
            storedAsset[0] = invocation.getArgument(0);
            storedAsset[0].setId(7L);
            return 1;
        });
        when(assetMapper.selectById(7L)).thenAnswer(invocation -> storedAsset[0]);
        when(logMapper.insert(ArgumentMatchers.any(PropertyAssetLog.class))).thenReturn(1);

        PropertyAssetDto dto = new PropertyAssetDto();
        dto.setName("笔记本电脑");
        dto.setEstimatedValue(new BigDecimal("8000.00"));
        dto.setPurchasePrice(new BigDecimal("7800.00"));

        assetService.create(dto, "admin");

        ArgumentCaptor<PropertyAssetLog> logCaptor = ArgumentCaptor.forClass(PropertyAssetLog.class);
        verify(logMapper).insert(logCaptor.capture());
        assertEquals("PURCHASE", logCaptor.getValue().getAction());
        assertEquals(new BigDecimal("7800.00"), logCaptor.getValue().getAmount());
    }

    @Test
    void calculatesParentValueFromChildrenRecursively() {
        PropertyAsset parent = asset(1L, null);
        parent.setEstimatedValue(new BigDecimal("999.00"));
        PropertyAsset child = asset(2L, 1L);
        child.setEstimatedValue(new BigDecimal("100.00"));
        PropertyAsset grandChild = asset(3L, 2L);
        grandChild.setEstimatedValue(new BigDecimal("30.00"));
        PropertyAsset sibling = asset(4L, 1L);
        sibling.setEstimatedValue(new BigDecimal("50.00"));
        when(assetMapper.selectList(ArgumentMatchers.<Wrapper<PropertyAsset>>any()))
                .thenReturn(new ArrayList<>(List.of(parent, child, grandChild, sibling)));

        List<PropertyAsset> roots = assetService.listTree();

        assertEquals(1, roots.size());
        assertEquals(new BigDecimal("80.00"), roots.get(0).getEstimatedValue());
        assertEquals(new BigDecimal("30.00"), roots.get(0).getChildren().get(0).getEstimatedValue());
    }

    @Test
    void recalculatesParentValueWhenChildIsCreated() {
        PropertyAsset parent = asset(1L, null);
        parent.setEstimatedValue(new BigDecimal("100.00"));
        PropertyAsset existingChild = asset(2L, 1L);
        existingChild.setEstimatedValue(new BigDecimal("40.00"));
        PropertyAsset[] created = new PropertyAsset[1];

        when(assetMapper.selectById(1L)).thenReturn(parent);
        when(assetMapper.selectById(3L)).thenAnswer(invocation -> created[0]);
        when(assetMapper.insert(ArgumentMatchers.any(PropertyAsset.class))).thenAnswer(invocation -> {
            created[0] = invocation.getArgument(0);
            created[0].setId(3L);
            return 1;
        });
        when(logMapper.insert(ArgumentMatchers.any(PropertyAssetLog.class))).thenReturn(1);
        when(assetMapper.updateById(ArgumentMatchers.any(PropertyAsset.class))).thenReturn(1);
        when(assetMapper.selectList(ArgumentMatchers.<Wrapper<PropertyAsset>>any()))
                .thenAnswer(invocation -> new ArrayList<>(List.of(parent, existingChild, created[0])));

        PropertyAssetDto dto = new PropertyAssetDto();
        dto.setParentId(1L);
        dto.setName("子资产");
        dto.setEstimatedValue(new BigDecimal("25.00"));

        PropertyAsset result = assetService.create(dto, "admin");

        assertEquals(new BigDecimal("65.00"), parent.getEstimatedValue());
        assertEquals(new BigDecimal("25.00"), result.getEstimatedValue());
        verify(assetMapper).updateById(parent);
    }

    @Test
    void ignoresManualValueWhenUpdatingAssetWithChildren() {
        PropertyAsset parent = asset(1L, null);
        parent.setEstimatedValue(new BigDecimal("999.00"));
        PropertyAsset child = asset(2L, 1L);
        child.setEstimatedValue(new BigDecimal("120.00"));
        when(assetMapper.selectOne(ArgumentMatchers.<Wrapper<PropertyAsset>>any())).thenReturn(parent);
        when(assetMapper.selectById(1L)).thenReturn(parent);
        when(assetMapper.updateById(ArgumentMatchers.any(PropertyAsset.class))).thenReturn(1);
        when(logMapper.insert(ArgumentMatchers.any(PropertyAssetLog.class))).thenReturn(1);
        when(assetMapper.selectList(ArgumentMatchers.<Wrapper<PropertyAsset>>any()))
                .thenReturn(new ArrayList<>(List.of(parent, child)));

        PropertyAssetDto dto = new PropertyAssetDto();
        dto.setName("父资产");
        dto.setEstimatedValue(new BigDecimal("1.00"));

        PropertyAsset result = assetService.update(1L, dto, "admin");

        assertEquals(new BigDecimal("120.00"), result.getEstimatedValue());
        ArgumentCaptor<PropertyAssetLog> logCaptor = ArgumentCaptor.forClass(PropertyAssetLog.class);
        verify(logMapper).insert(logCaptor.capture());
        assertEquals(new BigDecimal("120.00"), logCaptor.getValue().getValueAfter());
    }

    private PropertyAsset asset(Long id, Long parentId) {
        PropertyAsset asset = new PropertyAsset();
        asset.setId(id);
        asset.setParentId(parentId);
        asset.setName("资产");
        asset.setEstimatedValue(new BigDecimal("100.00"));
        asset.setStatus("ACTIVE");
        asset.setCreatorType("ADMIN");
        return asset;
    }
}

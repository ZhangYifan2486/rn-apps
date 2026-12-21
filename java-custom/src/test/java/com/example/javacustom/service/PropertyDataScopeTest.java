package com.example.javacustom.service;

import com.example.javacustom.entity.PropertyFund;
import com.example.javacustom.entity.PropertyAsset;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.mapper.*;
import com.example.javacustom.service.impl.*;
import com.example.javacustom.support.BusinessException;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.*;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class PropertyDataScopeTest {
    SysStaffMapper staff = mock(SysStaffMapper.class);
    PropertyFundMapper funds = mock(PropertyFundMapper.class);
    PropertyAssetMapper assets = mock(PropertyAssetMapper.class);
    PropertyFundServiceImpl fundService = new PropertyFundServiceImpl(null, null, staff);
    PropertyAssetServiceImpl assetService = new PropertyAssetServiceImpl(null, staff);

    @BeforeEach void setup() {
        ReflectionTestUtils.setField(fundService, "baseMapper", funds);
        ReflectionTestUtils.setField(assetService, "baseMapper", assets);
        var person = new SysStaff();
        person.setId(12L);
        when(staff.selectOne(any())).thenReturn(person);
        login("STAFF");
    }

    void login(String type) {
        var request = new MockHttpServletRequest();
        request.setAttribute("loginUserType", type);
        request.setAttribute("loginUsername", "same-name");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @AfterEach void clear() { RequestContextHolder.resetRequestAttributes(); }

    @Test void ownerComesFromVerifiedStaffIdentity() {
        assertEquals(12L, PropertyDataScope.owner(staff, 99L));
        assertThrows(BusinessException.class, () -> PropertyDataScope.check(staff, 99L));
        assertThrows(BusinessException.class, () -> PropertyDataScope.check(staff, null));
        PropertyDataScope.check(staff, 12L);
        login("ADMIN");
        assertEquals(99L, PropertyDataScope.owner(staff, 99L));
        PropertyDataScope.check(staff, 99L);
        PropertyDataScope.check(staff, null);
    }

    @Test void otherAccountsCannotReadOrMutateFunds() {
        var fund = new PropertyFund();
        fund.setOwnerStaffId(99L);
        when(funds.selectById(7L)).thenReturn(fund);
        when(funds.selectOne(any())).thenReturn(fund);
        assertThrows(BusinessException.class, () -> fundService.findById(7L));
        assertThrows(BusinessException.class, () -> fundService.transact(7L, null, "same-name"));
        assertThrows(BusinessException.class, () -> fundService.archive(7L, "same-name", ""));
        assertThrows(BusinessException.class, () -> fundService.update(7L, null, "same-name"));
        login("ADMIN");
        assertSame(fund, fundService.findById(7L));
    }

    @Test void otherAccountsCannotReadOrMutateAssets() {
        var asset = new PropertyAsset();
        asset.setOwnerStaffId(99L);
        when(assets.selectById(7L)).thenReturn(asset);
        when(assets.selectOne(any())).thenReturn(asset);
        assertThrows(BusinessException.class, () -> assetService.findById(7L));
        assertThrows(BusinessException.class, () -> assetService.consume(7L, "same-name", ""));
        assertThrows(BusinessException.class, () -> assetService.archive(7L, "same-name", ""));
        assertThrows(BusinessException.class, () -> assetService.update(7L, null, "same-name"));
    }

    @Test void missingIdentityNeverFallsBackToAdmin() {
        RequestContextHolder.resetRequestAttributes();
        assertThrows(BusinessException.class, () -> PropertyDataScope.staffId(staff));
    }

    @Test void administratorCreatedFundsAreReadableButNotWritableByUnassignedStaff() {
        var fund = new PropertyFund();
        fund.setCreatorType("ADMIN");
        when(funds.selectById(7L)).thenReturn(fund);
        when(funds.selectOne(any())).thenReturn(fund);
        assertSame(fund, fundService.findById(7L));
        assertThrows(BusinessException.class, () -> fundService.archive(7L, "same-name", ""));
        fund.setCreatorType("STAFF");
        fund.setCreatorStaffId(99L);
        fund.setOwnerStaffId(12L);
        assertThrows(BusinessException.class, () -> fundService.findById(7L));
        fund.setCreatorStaffId(12L);
        assertSame(fund, fundService.findById(7L));
    }
}

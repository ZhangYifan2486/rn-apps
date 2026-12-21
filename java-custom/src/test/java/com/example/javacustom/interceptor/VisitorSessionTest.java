package com.example.javacustom.interceptor;

import com.example.javacustom.config.SecurityProperties;
import com.example.javacustom.controller.VisitorController;
import com.example.javacustom.entity.VisitForm;
import com.example.javacustom.entity.Visitor;
import com.example.javacustom.dto.VisitorCodeLoginDto;
import com.example.javacustom.dto.WechatSessionResponse;
import com.example.javacustom.service.WechatAuthService;
import com.example.javacustom.service.impl.VisitorServiceImpl;
import com.example.javacustom.service.impl.VisitFormServiceImpl;
import com.example.javacustom.support.BusinessException;
import com.example.javacustom.utils.JwtUtil;
import com.example.javacustom.utils.TokenStore;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.method.HandlerMethod;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VisitorSessionTest {
    private final JwtUtil jwt = new JwtUtil(new SecurityProperties());
    private final TokenStore store = mock(TokenStore.class);
    private final JwtInterceptor auth = new JwtInterceptor(store, jwt, null, null);
    private final VisitorController controller = new VisitorController(null, jwt, store);

    @Test
    void loginOnlyRequiresWechatCodeAndReusesProfile() {
        var wechat = mock(WechatAuthService.class);
        var service = spy(new VisitorServiceImpl(wechat));
        var login = new VisitorController(service, jwt, store);
        var identity = new WechatSessionResponse();
        identity.setOpenid("visitor-A");
        var input = new VisitorCodeLoginDto();
        input.setCode("temporary");
        when(wechat.code2Session("temporary")).thenReturn(identity);
        doReturn(null).when(service).findByOpenid("visitor-A");
        doAnswer(call -> {
            Visitor created = call.getArgument(0);
            assertEquals("visitor-A", created.getOpenid());
            assertNull(created.getPhone());
            created.setId(9L);
            return true;
        }).when(service).save(any(Visitor.class));
        var session = login.wxLoginByCode(input).getData();
        verify(store).saveVisitor(session.token(), 9L);
        var saved = new Visitor();
        saved.setId(9L);
        saved.setName("访客甲");
        doReturn(saved).when(service).findByOpenid("visitor-A");
        assertEquals("访客甲", login.wxLoginByCode(input).getData().name());
        verify(service, times(1)).save(any(Visitor.class));
        verify(wechat, times(2)).code2Session("temporary");
        verifyNoMoreInteractions(wechat);
    }

    @Test
    void sessionIsVisitorOnlyAndRevocable() throws Exception {
        String token = jwt.generateVisitorToken(7L);
        var claims = jwt.parseToken(token);
        assertEquals(JwtUtil.VISITOR_TTL.toMillis(), claims.getExpiration().getTime() - claims.getIssuedAt().getTime());
        assertNotEquals(token, jwt.generateVisitorToken(7L));
        var me = new HandlerMethod(controller, "me", HttpServletRequest.class);
        var admin = new HandlerMethod(controller, "getById", Long.class);
        var request = new MockHttpServletRequest("GET", "/api/visitor/me");
        request.addHeader("Authorization", "Bearer " + token);
        when(store.getVisitorId(token)).thenReturn("7", null);
        assertTrue(auth.preHandle(request, null, me));
        assertEquals(7L, JwtInterceptor.getVisitorId(request));
        assertThrows(BusinessException.class, () -> auth.preHandle(request, null, admin));
        controller.logout(request);
        verify(store).removeVisitor(token);
        assertThrows(BusinessException.class, () -> auth.preHandle(request, null, me));
        verify(store, never()).getUsername(anyString());
        request.removeHeader("Authorization");
        request.addHeader("Authorization", jwt.generateToken("staff", "STAFF"));
        assertThrows(BusinessException.class, () -> auth.preHandle(request, null, me));
    }

    @Test
    void anotherVisitorCannotReadOrChangeApplication() {
        var service = spy(new VisitFormServiceImpl(null, null, null));
        var form = new VisitForm();
        form.setVisitorId(7L);
        doReturn(form).when(service).findById(3L);
        assertSame(form, service.myDetail(7L, 3L));
        assertThrows(BusinessException.class, () -> service.myDetail(8L, 3L));
        assertThrows(BusinessException.class, () -> service.update(8L, 3L, null));
    }
}

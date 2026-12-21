package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** 财产所属人权限，以已验证的登录身份为准。 */
public final class PropertyDataScope {
    private PropertyDataScope() {}

    public static Long staffId(SysStaffMapper mapper) {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "缺少登录身份");
        }
        var request = attributes.getRequest();
        String type = JwtInterceptor.getLoginUserType(request);
        if ("ADMIN".equals(type)) return null;
        String username = JwtInterceptor.getLoginUsername(request);
        if (!"STAFF".equals(type) || username == null) {
            throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "请先登录");
        }
        SysStaff staff = mapper.selectOne(new LambdaQueryWrapper<SysStaff>().eq(SysStaff::getUsername, username));
        if (staff == null) throw new BusinessException(ApiResponse.CODE_UNAUTHORIZED, "职员不存在");
        return staff.getId();
    }

    public static <T> LambdaQueryWrapper<T> filter(SysStaffMapper mapper, LambdaQueryWrapper<T> query,
                                                   SFunction<T, ?> creator, SFunction<T, ?> creatorType) {
        Long id = staffId(mapper);
        if (id != null) query.and(q -> q.eq(creatorType, "ADMIN").or().eq(creator, id));
        return query;
    }

    public static void checkRead(SysStaffMapper mapper, Long creator, String creatorType) {
        Long id = staffId(mapper);
        if (id != null && !"ADMIN".equals(creatorType) && !id.equals(creator)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "数据不存在或无权访问");
        }
    }

    public static void checkWrite(SysStaffMapper mapper, Long creator, Long owner, String creatorType) {
        Long id = staffId(mapper);
        if (id != null && !(id.equals(creator) || ("ADMIN".equals(creatorType) && id.equals(owner)))) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "仅本人或管理员可操作");
        }
    }

    public static void check(SysStaffMapper mapper, Long owner) {
        Long id = staffId(mapper);
        if (id != null && !id.equals(owner)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "数据不存在或无权访问");
        }
    }

    public static Long owner(SysStaffMapper mapper, Long requested) {
        Long id = staffId(mapper);
        return id == null ? requested : id;
    }
}

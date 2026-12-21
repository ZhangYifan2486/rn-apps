package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.dto.VisitorCodeLoginDto;
import com.example.javacustom.dto.VisitorDto;
import com.example.javacustom.dto.VisitorWxLoginDto;
import com.example.javacustom.dto.WechatSessionResponse;
import com.example.javacustom.entity.Visitor;
import com.example.javacustom.mapper.VisitorMapper;
import com.example.javacustom.service.VisitorService;
import com.example.javacustom.service.WechatAuthService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 访客 Service 实现。
 */
@Service
@RequiredArgsConstructor
public class VisitorServiceImpl extends ServiceImpl<VisitorMapper, Visitor> implements VisitorService {

    private final WechatAuthService wechatAuthService;

    @Override
    public IPage<Visitor> queryPage(long current, long size, String name, String phone, String openid) {
        LambdaQueryWrapper<Visitor> wrapper = new LambdaQueryWrapper<Visitor>()
                .like(StringUtils.hasText(name), Visitor::getName, name)
                .like(StringUtils.hasText(phone), Visitor::getPhone, phone)
                .eq(StringUtils.hasText(openid), Visitor::getOpenid, openid)
                .orderByDesc(Visitor::getId);
        return page(new Page<>(current, size), wrapper);
    }

    @Override
    public Visitor findById(Long id) {
        Visitor visitor = getById(id);
        if (visitor == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "访客不存在");
        }
        return visitor;
    }

    @Override
    public Visitor findByOpenid(String openid) {
        if (!StringUtils.hasText(openid)) {
            return null;
        }
        return lambdaQuery()
                .apply("BINARY openid = {0}", openid)
                .one();
    }

    @Override
    public synchronized Visitor wxLogin(VisitorWxLoginDto dto) {
        Visitor visitor = findByOpenid(dto.getOpenid());
        if (visitor != null) {
            if (!StringUtils.hasText(dto.getPhone()) && !StringUtils.hasText(dto.getName())) {
                return visitor;
            }
            // 已存在则更新可获取的信息，保留原有完善数据
            copyIfPresent(dto.getPhone(), visitor::setPhone);
            copyIfPresent(dto.getName(), visitor::setName);
            if (!updateById(visitor)) {
                throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "访客不存在");
            }
            return visitor;
        }
        // 首次登录，自动创建记录
        Visitor newVisitor = new Visitor();
        newVisitor.setOpenid(dto.getOpenid());
        newVisitor.setPhone(dto.getPhone());
        newVisitor.setName(dto.getName());
        if (!save(newVisitor)) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "创建访客失败");
        }
        return newVisitor;
    }

    @Override
    public Visitor wxLoginByCode(VisitorCodeLoginDto dto) {
        // 使用 code 向微信换取真实 openid，避免前端伪造 openid
        WechatSessionResponse session = wechatAuthService.code2Session(dto.getCode());
        if (session == null || !StringUtils.hasText(session.getOpenid())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "微信登录失败");
        }
        VisitorWxLoginDto loginDto = new VisitorWxLoginDto();
        loginDto.setOpenid(session.getOpenid());
        return wxLogin(loginDto);
    }

    @Override
    public Visitor completeInfo(VisitorDto dto) {
        Visitor visitor = findByOpenid(dto.getOpenid());
        if (visitor == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "访客不存在，请先登录");
        }
        copyNonNull(dto, visitor);
        if (!updateById(visitor)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "访客不存在");
        }
        return visitor;
    }

    @Override
    public Visitor updateById(Long id, VisitorDto dto) {
        Visitor visitor = findById(id);
        copyNonNull(dto, visitor);
        if (!updateById(visitor)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "访客不存在");
        }
        return visitor;
    }

    @Override
    public Visitor clearCar(Long id) {
        Visitor visitor = findById(id);
        visitor.setCar(null);
        // 车牌只允许"被审批通过的访客单覆盖"或"删除"：updateById 会跳过 null 字段，
        // 所以清空必须用 lambdaUpdate 显式 set
        lambdaUpdate()
                .eq(Visitor::getId, id)
                .set(Visitor::getCar, null)
                .update();
        return visitor;
    }

    @Override
    public Visitor clearMyCar(String openid) {
        Visitor visitor = findByOpenid(openid);
        if (visitor == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "访客不存在，请先登录");
        }
        return clearCar(visitor.getId());
    }

    @Override
    public void deleteById(Long id) {
        if (!removeById(id)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "访客不存在");
        }
    }

    /**
     * 将 DTO 中非空字段复制到实体（openid 不覆盖）。
     */
    private void copyNonNull(VisitorDto dto, Visitor visitor) {
        copyIfPresent(dto.getName(), visitor::setName);
        copyIfPresent(dto.getPhone(), visitor::setPhone);
        copyIfPresent(dto.getIdNumber(), visitor::setIdNumber);
        copyIfPresent(dto.getCompany(), visitor::setCompany);
        // 车牌不在 DTO 中：访客的车牌只能由"审批通过的访客单"同步写入，见 VisitFormServiceImpl#syncVisitorCar
        copyIfPresent(dto.getDoor(), visitor::setDoor);
        if (dto.getStartTime() != null) {
            visitor.setStartTime(dto.getStartTime());
        }
        if (dto.getEndTime() != null) {
            visitor.setEndTime(dto.getEndTime());
        }
        copyIfPresent(dto.getRemark(), visitor::setRemark);
    }

    /**
     * 字符串非空时执行 setter。
     */
    private void copyIfPresent(String value, java.util.function.Consumer<String> setter) {
        if (StringUtils.hasText(value)) {
            setter.accept(value);
        }
    }
}

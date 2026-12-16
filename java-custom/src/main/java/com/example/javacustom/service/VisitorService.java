package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.VisitorCodeLoginDto;
import com.example.javacustom.dto.VisitorDto;
import com.example.javacustom.dto.VisitorWxLoginDto;
import com.example.javacustom.entity.Visitor;

/**
 * 访客 Service 接口。
 */
public interface VisitorService {

    /**
     * 分页查询访客。
     *
     * @param current 页码，从 1 开始
     * @param size    每页条数
     * @param name    姓名（可选，模糊匹配）
     * @param phone   手机号（可选，模糊匹配）
     * @param openid  openid（可选，精确匹配）
     * @return 分页结果
     */
    IPage<Visitor> queryPage(long current, long size, String name, String phone, String openid);

    /**
     * 根据 ID 查询访客。
     *
     * @param id 访客 ID
     * @return 访客信息
     */
    Visitor findById(Long id);

    /**
     * 根据 openid 查询访客。
     *
     * @param openid 微信小程序 openid
     * @return 访客信息，不存在时返回 null
     */
    Visitor findByOpenid(String openid);

    /**
     * 微信小程序登录后自动创建或更新访客记录。
     *
     * @param dto openid 及可选的手机号、姓名
     * @return 创建或更新后的访客
     */
    Visitor wxLogin(VisitorWxLoginDto dto);

    /**
     * 微信小程序 code 登录：先用 code 向微信换取真实 openid，再自动创建或更新访客记录。
     *
     * @param dto code 及可选的手机号、姓名
     * @return 创建或更新后的访客
     */
    Visitor wxLoginByCode(VisitorCodeLoginDto dto);

    /**
     * 小程序端完善访客信息（根据 openid 更新）。
     *
     * @param dto 访客信息（openid 必填，其余非空字段才会更新）
     * @return 更新后的访客
     */
    Visitor completeInfo(VisitorDto dto);

    /**
     * 根据 ID 更新访客信息（后台管理使用）。
     *
     * @param id  访客 ID
     * @param dto 更新参数
     * @return 更新后的访客
     */
    Visitor updateById(Long id, VisitorDto dto);

    /**
     * 删除访客当前生效的车牌号（后台管理使用）。
     * <p>
     * 访客档案上的车牌由"审批通过的访客单"自动覆盖写入，不允许手工修改，但允许删除。
     *
     * @param id 访客 ID
     * @return 删除车牌后的访客
     */
    Visitor clearCar(Long id);

    /**
     * 小程序端：访客删除自己当前生效的车牌号。
     *
     * @param openid 微信小程序 openid
     * @return 删除车牌后的访客
     */
    Visitor clearMyCar(String openid);

    /**
     * 根据 ID 删除访客。
     *
     * @param id 访客 ID
     */
    void deleteById(Long id);
}

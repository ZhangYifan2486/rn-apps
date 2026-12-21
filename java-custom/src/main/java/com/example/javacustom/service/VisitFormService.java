package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.VisitFormAuditDto;
import com.example.javacustom.dto.VisitFormCreateDto;
import com.example.javacustom.dto.VisitFormUpdateDto;
import com.example.javacustom.entity.VisitForm;

/**
 * 访客申请单 Service 接口。
 */
public interface VisitFormService {

    /**
     * 访客填写并提交申请单。
     *
     * @param dto 申请单内容
     * @return 创建后的申请单
     */
    VisitForm create(Long visitorId, VisitFormCreateDto dto);

    /**
     * 访客修改自己的申请单（仅限待审批状态）。
     *
     * @param id  申请单 ID
     * @param dto 修改内容
     * @return 更新后的申请单
     */
    VisitForm update(Long visitorId, Long id, VisitFormUpdateDto dto);

    /**
     * 员工/管理员审批申请单。
     * <p>
     * 权限：被访员工本人或管理员可审批；仅"待审批"状态的申请单可审批。
     *
     * @param operatorUsername 当前登录员工用户名
     * @param id               申请单 ID
     * @param dto              审批结果
     * @return 更新后的申请单
     */
    VisitForm audit(String operatorUsername, Long id, VisitFormAuditDto dto);

    /**
     * 分页查询申请单（后台管理）。
     *
     * @param current       页码
     * @param size          每页条数
     * @param status        状态（可选）
     * @param visitorId     访客 ID（可选）
     * @param visitEmployer 被访员工 ID（可选，精确匹配）
     * @return 分页结果
     */
    IPage<VisitForm> queryPage(long current, long size, String status, Long visitorId, String visitEmployer);

    record Contact(String id, String name, String dept) {}

    java.util.List<Contact> contacts(String name);

    IPage<VisitForm> myList(long current, long size, Long visitorId, String status);

    VisitForm myDetail(Long visitorId, Long id);

    /**
     * 根据 ID 查询申请单。
     *
     * @param id 申请单 ID
     * @return 申请单
     */
    VisitForm findById(Long id);
}

package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.NfcDeviceDto;
import com.example.javacustom.dto.NfcDeviceIssueToStaffDto;
import com.example.javacustom.dto.NfcDeviceIssueToVisitorDto;
import com.example.javacustom.dto.NfcVerifyDto;
import com.example.javacustom.dto.NfcVerifyResultDto;
import com.example.javacustom.entity.NfcDevice;

/**
 * NFC 设备 Service 接口。
 */
public interface NfcDeviceService {

    /**
     * 分页查询 NFC 设备（后台管理）。
     *
     * @param current      页码，从 1 开始
     * @param size         每页条数
     * @param sn           设备序列号（可选，模糊匹配）
     * @param status       设备状态（可选，精确匹配）
     * @param visitorId    访客 ID（可选，精确匹配）
     * @param fromEmployer 员工 ID（可选，精确匹配）
     * @return 分页结果
     */
    IPage<NfcDevice> queryPage(long current, long size, String sn, String status, Long visitorId, Long fromEmployer);

    /**
     * 根据 ID 查询 NFC 设备。
     *
     * @param id 设备 ID
     * @return 设备信息
     */
    NfcDevice findById(Long id);

    /**
     * 新增 NFC 设备。
     *
     * @param dto 设备信息
     * @return 新增后的设备
     */
    NfcDevice create(NfcDeviceDto dto);

    /**
     * 更新 NFC 设备。
     *
     * @param id  设备 ID
     * @param dto 设备信息
     * @return 更新后的设备
     */
    NfcDevice update(Long id, NfcDeviceDto dto);

    /**
     * 删除 NFC 设备。
     *
     * @param id 设备 ID
     */
    void delete(Long id);

    /**
     * 保安给员工发放 NFC 设备。
     *
     * @param operatorUsername 当前登录员工用户名
     * @param dto              发放参数
     * @return 发放后的设备
     */
    NfcDevice issueToStaff(String operatorUsername, NfcDeviceIssueToStaffDto dto);

    /**
     * 员工给访客发放 NFC 设备。
     *
     * @param operatorUsername 当前登录员工用户名
     * @param dto              发放参数
     * @return 发放后的设备
     */
    NfcDevice issueToVisitor(String operatorUsername, NfcDeviceIssueToVisitorDto dto);

    /**
     * 查询当前登录员工名下的 NFC 设备（员工端）。
     *
     * @param username 当前登录员工用户名
     * @param current  页码
     * @param size     每页条数
     * @return 分页结果
     */
    IPage<NfcDevice> queryMyDevices(String username, long current, long size);

    /**
     * 回收 NFC 设备：清空访客绑定与有效期，状态置为已回收。
     * <p>
     * 权限：保安可回收任意设备；其他员工仅可回收自己名下的设备。
     *
     * @param operatorUsername 当前登录员工用户名
     * @param id               设备 ID
     * @return 回收后的设备
     */
    NfcDevice recycle(String operatorUsername, Long id);

    /**
     * 禁用 NFC 设备（挂失/停用），状态置为已禁用，读取终端将拒绝放行。
     * <p>
     * 权限：保安可禁用任意设备；其他员工仅可禁用自己的设备。
     *
     * @param operatorUsername 当前登录员工用户名
     * @param id               设备 ID
     * @return 禁用后的设备
     */
    NfcDevice disable(String operatorUsername, Long id);

    /**
     * 读取终端校验：根据 SN 获取设备状态与有效期，判断是否允许通行。
     *
     * @param dto 校验请求（SN 必填）
     * @return 校验结果，{@code allowed=true} 表示放行
     */
    NfcVerifyResultDto verify(NfcVerifyDto dto);
}

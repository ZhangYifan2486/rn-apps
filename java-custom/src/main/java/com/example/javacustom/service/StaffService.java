package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.ChangePasswordDto;
import com.example.javacustom.dto.StaffCarDto;
import com.example.javacustom.dto.StaffDto;
import com.example.javacustom.dto.StaffLoginDto;
import com.example.javacustom.dto.StaffLoginResponse;
import com.example.javacustom.dto.StaffPasswordDto;
import com.example.javacustom.dto.SysMenuTreeDto;
import com.example.javacustom.entity.SysStaff;

import java.util.List;

/**
 * 员工账号 Service 接口。
 */
public interface StaffService {

    /**
     * 分页查询员工。
     *
     * @param current 页码，从 1 开始
     * @param size    每页条数
     * @param name    姓名（可选，模糊匹配）
     * @param dept    部门（可选，模糊匹配）
     * @return 分页结果（不含密码）
     */
    IPage<SysStaff> queryPage(long current, long size, String name, String dept);

    /**
     * 根据 ID 查询员工。
     *
     * @param id 员工 ID
     * @return 员工信息（不含密码）
     */
    SysStaff findById(Long id);

    /**
     * 新增员工。
     *
     * @param dto 新增参数，loginable=1 时必须有用户名和密码
     * @return 新增后的员工（不含密码）
     */
    SysStaff addStaff(StaffDto dto);

    /**
     * 更新员工。
     *
     * @param id  员工 ID
     * @param dto 更新参数
     * @return 更新后的员工（不含密码）
     */
    SysStaff updateStaff(Long id, StaffDto dto);

    /**
     * 删除员工，并失效其登录状态。
     *
     * @param id 员工 ID
     */
    void removeStaff(Long id);

    /**
     * 设置/重置员工登录密码，设置后变为可登录，并强制该员工重新登录。
     *
     * @param id  员工 ID
     * @param dto 用户名与密码
     * @return 更新后的员工（不含密码）
     */
    SysStaff setPassword(Long id, StaffPasswordDto dto);

    /**
     * 员工 APP 登录。
     *
     * @param dto 登录参数
     * @return 登录成功后的 token 与员工信息
     */
    StaffLoginResponse login(StaffLoginDto dto);

    /**
     * 查询职员角色 menu 字段授权的导航菜单。
     */
    List<SysMenuTreeDto> getNavigationMenus(String username);

    /**
     * 退出登录，使当前 token 立即失效。
     *
     * @param token 当前登录 token
     */
    void logout(String token);

    /**
     * 修改本人密码，修改成功后强制所有会话下线。
     *
     * @param username 当前登录用户名
     * @param dto      原密码与新密码
     */
    void changePassword(String username, ChangePasswordDto dto);

    /**
     * 查询本人信息（含车牌号）。
     *
     * @param username 当前登录用户名
     * @return 员工信息（不含密码）
     */
    SysStaff findByUsername(String username);

    /**
     * 维护本人车牌号：员工可自行新增、修改、删除（传空即删除），用于车辆进出。
     *
     * @param username 当前登录用户名
     * @param dto      车牌号，为空表示删除
     * @return 更新后的员工信息（不含密码）
     */
    SysStaff updateMyCar(String username, StaffCarDto dto);
}

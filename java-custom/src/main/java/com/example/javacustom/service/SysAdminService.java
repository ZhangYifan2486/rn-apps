package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.IService;
import com.example.javacustom.dto.AdminDto;
import com.example.javacustom.dto.ChangePasswordDto;
import com.example.javacustom.dto.LoginDto;
import com.example.javacustom.dto.LoginResponse;
import com.example.javacustom.dto.SysMenuTreeDto;
import com.example.javacustom.entity.SysAdmin;

import java.util.List;

/**
 * 管理员账户 Service 接口。
 */
public interface SysAdminService extends IService<SysAdmin> {

    /**
     * 分页查询管理员。
     *
     * @param current  页码，从 1 开始
     * @param size     每页条数
     * @param username 用户名（可选，模糊匹配）
     * @param role     角色（可选，精确匹配）
     * @return 分页结果（不含密码）
     */
    IPage<SysAdmin> queryPage(long current, long size, String username, String role);

    /**
     * 根据 ID 查询管理员。
     *
     * @param id 管理员 ID
     * @return 管理员，不存在时抛出业务异常
     */
    SysAdmin findById(Long id);

    /**
     * 新增管理员。
     *
     * @param adminDto 新增参数
     * @return 新增后的管理员
     */
    SysAdmin addAdmin(AdminDto adminDto);

    /**
     * 更新管理员（按 ID 全量更新，null 字段不会写入数据库）。
     *
     * @param id    管理员 ID
     * @param admin 待更新的数据，不存在时抛出业务异常
     */
    void updateAdmin(Long id, SysAdmin admin);

    /**
     * 删除管理员，并使其登录状态立即失效。
     *
     * @param id 管理员 ID，不存在时抛出业务异常
     */
    void removeAdmin(Long id);

    /**
     * 管理员登录。
     *
     * @param loginDto 登录参数
     * @return 登录成功后的 token、用户名及角色导航菜单
     */
    LoginResponse login(LoginDto loginDto);

    /**
     * 查询当前管理员角色可展示的导航菜单。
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
}

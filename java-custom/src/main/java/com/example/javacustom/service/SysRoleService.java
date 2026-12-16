package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.IService;
import com.example.javacustom.dto.RoleDto;
import com.example.javacustom.dto.RoleMenuTreeDto;
import com.example.javacustom.entity.SysRole;

import java.util.List;

/**
 * 角色 Service 接口。
 */
public interface SysRoleService extends IService<SysRole> {

    /**
     * 分页查询角色。
     *
     * @param current 页码，从 1 开始
     * @param size    每页条数
     * @param name    角色名称（可选，模糊匹配）
     * @return 分页结果
     */
    IPage<SysRole> queryPage(long current, long size, String name);

    /**
     * 根据 ID 查询角色。
     *
     * @param id 角色 ID
     * @return 角色，不存在时抛出业务异常
     */
    SysRole findById(Integer id);

    /**
     * 新增角色。
     *
     * @param roleDto 新增参数
     * @return 新增后的角色
     */
    SysRole addRole(RoleDto roleDto);

    /**
     * 更新角色（按 ID 全量更新）。
     *
     * @param id      角色 ID
     * @param roleDto 待更新的数据，不存在时抛出业务异常
     */
    void updateRole(Integer id, RoleDto roleDto);

    /**
     * 删除角色。
     *
     * @param id 角色 ID，不存在时抛出业务异常
     */
    void removeRole(Integer id);

    /**
     * 获取角色菜单树与当前已选菜单 ID。
     */
    RoleMenuTreeDto getMenuTree(Integer id);

    /**
     * 更新角色菜单权限。
     */
    void updateMenuIds(Integer id, List<Long> menuIds);

    /**
     * 获取角色已配置的菜单 ID。
     */
    List<Long> getMenuIds(Integer id);
}

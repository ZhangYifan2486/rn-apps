package com.example.javacustom.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.example.javacustom.dto.SysMenuDto;
import com.example.javacustom.dto.SysMenuTreeDto;
import com.example.javacustom.entity.SysMenu;

import java.util.Collection;
import java.util.List;

/**
 * 后台菜单 Service 接口。
 */
public interface SysMenuService extends IService<SysMenu> {

    /**
     * 查询包含禁用、隐藏节点的菜单管理树。
     */
    List<SysMenuTreeDto> getTree();

    /**
     * 查询指定菜单权限范围内启用且可见的前端导航树。
     */
    List<SysMenuTreeDto> getNavigationTree(Collection<Long> allowedMenuIds);

    /**
     * 根据 ID 查询菜单详情。
     */
    SysMenu findById(Long id);

    /**
     * 新增菜单。
     */
    SysMenu addMenu(SysMenuDto menuDto);

    /**
     * 更新菜单。
     */
    SysMenu updateMenu(Long id, SysMenuDto menuDto);

    /**
     * 删除没有子菜单的菜单。
     */
    void removeMenu(Long id);
}

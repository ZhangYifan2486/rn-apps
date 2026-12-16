package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.dto.SysMenuDto;
import com.example.javacustom.dto.SysMenuTreeDto;
import com.example.javacustom.entity.SysMenu;
import com.example.javacustom.mapper.SysMenuMapper;
import com.example.javacustom.service.SysMenuService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 后台菜单 Service 实现。
 */
@Service
public class SysMenuServiceImpl extends ServiceImpl<SysMenuMapper, SysMenu> implements SysMenuService {

    @Override
    public List<SysMenuTreeDto> getTree() {
        return buildTree(listOrdered());
    }

    @Override
    public List<SysMenuTreeDto> getNavigationTree(Collection<Long> allowedMenuIds) {
        Set<Long> allowedIds = allowedMenuIds == null ? Set.of() : new HashSet<>(allowedMenuIds);
        return filterNavigationNodes(getTree(), allowedIds);
    }

    @Override
    public SysMenu findById(Long id) {
        SysMenu menu = getById(id);
        if (menu == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "菜单不存在");
        }
        return menu;
    }

    @Override
    @Transactional
    public SysMenu addMenu(SysMenuDto menuDto) {
        SysMenu menu = toEntity(menuDto, null);
        validateParent(menu, null);
        ensureRouteNameAvailable(menu.getRouteName(), null);
        try {
            save(menu);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "路由名称已存在");
        }
        return findById(menu.getId());
    }

    @Override
    @Transactional
    public SysMenu updateMenu(Long id, SysMenuDto menuDto) {
        SysMenu existing = findById(id);
        SysMenu menu = toEntity(menuDto, id);
        validateParent(menu, existing);
        ensureRouteNameAvailable(menu.getRouteName(), id);

        LambdaUpdateWrapper<SysMenu> update = new LambdaUpdateWrapper<SysMenu>()
                .eq(SysMenu::getId, id)
                .set(SysMenu::getParentId, menu.getParentId())
                .set(SysMenu::getName, menu.getName())
                .set(SysMenu::getRouteName, menu.getRouteName())
                .set(SysMenu::getPath, menu.getPath())
                .set(SysMenu::getComponent, menu.getComponent())
                .set(SysMenu::getIcon, menu.getIcon())
                .set(SysMenu::getMenuLevel, menu.getMenuLevel())
                .set(SysMenu::getSortOrder, menu.getSortOrder())
                .set(SysMenu::getStatus, menu.getStatus())
                .set(SysMenu::getVisible, menu.getVisible())
                .set(SysMenu::getKeepAlive, menu.getKeepAlive())
                .set(SysMenu::getPermission, menu.getPermission());
        try {
            baseMapper.update(null, update);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "路由名称已存在");
        }
        return findById(id);
    }

    @Override
    @Transactional
    public void removeMenu(Long id) {
        findById(id);
        long childCount = count(new LambdaQueryWrapper<SysMenu>()
                .eq(SysMenu::getParentId, id));
        if (childCount > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "该菜单下仍有子菜单，请先删除子菜单");
        }
        if (!removeById(id)) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "菜单不存在");
        }
    }

    private List<SysMenu> listOrdered() {
        return list(new LambdaQueryWrapper<SysMenu>()
                .orderByAsc(SysMenu::getMenuLevel)
                .orderByAsc(SysMenu::getSortOrder)
                .orderByAsc(SysMenu::getId));
    }

    private List<SysMenuTreeDto> buildTree(List<SysMenu> menus) {
        Map<Long, SysMenu> menuById = new LinkedHashMap<>();
        Map<Long, SysMenuTreeDto> nodeById = new LinkedHashMap<>();
        for (SysMenu menu : menus) {
            if (menu.getId() == null) {
                throw new BusinessException(ApiResponse.CODE_ERROR, "菜单数据缺少 ID");
            }
            menuById.put(menu.getId(), menu);
            nodeById.put(menu.getId(), toTreeNode(menu));
        }

        List<SysMenuTreeDto> roots = new ArrayList<>();
        int attachedCount = 0;
        for (SysMenu menu : menus) {
            Long parentId = menu.getParentId();
            if (parentId == null || parentId == 0) {
                if (!Objects.equals(menu.getMenuLevel(), 1)) {
                    throw new BusinessException(ApiResponse.CODE_ERROR, "菜单层级数据异常");
                }
                roots.add(nodeById.get(menu.getId()));
                attachedCount++;
                continue;
            }

            SysMenu parent = menuById.get(parentId);
            SysMenuTreeDto parentNode = nodeById.get(parentId);
            if (parent == null || parentNode == null
                    || !Objects.equals(menu.getMenuLevel(), parent.getMenuLevel() + 1)) {
                throw new BusinessException(ApiResponse.CODE_ERROR, "菜单父级或层级数据异常");
            }
            parentNode.getChildren().add(nodeById.get(menu.getId()));
            attachedCount++;
        }

        if (attachedCount != menus.size()) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "菜单树存在循环引用");
        }
        return roots;
    }

    private List<SysMenuTreeDto> filterNavigationNodes(List<SysMenuTreeDto> nodes, Set<Long> allowedMenuIds) {
        List<SysMenuTreeDto> visibleNodes = new ArrayList<>();
        for (SysMenuTreeDto node : nodes) {
            if (!Boolean.TRUE.equals(node.getStatus()) || !Boolean.TRUE.equals(node.getVisible())) {
                continue;
            }
            List<SysMenuTreeDto> visibleChildren = filterNavigationNodes(node.getChildren(), allowedMenuIds);
            if (allowedMenuIds.contains(node.getId()) || !visibleChildren.isEmpty()) {
                node.setChildren(visibleChildren);
                visibleNodes.add(node);
            }
        }
        return visibleNodes;
    }

    private SysMenuTreeDto toTreeNode(SysMenu menu) {
        SysMenuTreeDto node = new SysMenuTreeDto();
        node.setId(menu.getId());
        node.setParentId(menu.getParentId());
        node.setName(menu.getName());
        node.setRouteName(menu.getRouteName());
        node.setPath(menu.getPath());
        node.setComponent(menu.getComponent());
        node.setIcon(menu.getIcon());
        node.setMenuLevel(menu.getMenuLevel());
        node.setSortOrder(menu.getSortOrder());
        node.setStatus(menu.getStatus());
        node.setVisible(menu.getVisible());
        node.setKeepAlive(menu.getKeepAlive());
        node.setPermission(menu.getPermission());
        return node;
    }

    private SysMenu toEntity(SysMenuDto dto, Long id) {
        SysMenu menu = new SysMenu();
        menu.setId(id);
        menu.setParentId(dto.getParentId());
        menu.setName(dto.getName().trim());
        menu.setRouteName(StringUtils.hasText(dto.getRouteName()) ? dto.getRouteName().trim() : null);
        menu.setPath(dto.getPath().trim());
        menu.setComponent(trimToNull(dto.getComponent()));
        menu.setIcon(trimToNull(dto.getIcon()));
        menu.setMenuLevel(dto.getMenuLevel());
        menu.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        menu.setStatus(dto.getStatus() == null || dto.getStatus());
        menu.setVisible(dto.getVisible() == null || dto.getVisible());
        menu.setKeepAlive(Boolean.TRUE.equals(dto.getKeepAlive()));
        menu.setPermission(trimToNull(dto.getPermission()));
        return menu;
    }

    private void validateParent(SysMenu menu, SysMenu existing) {
        Long parentId = menu.getParentId();
        Integer menuLevel = menu.getMenuLevel();
        Long menuId = menu.getId();

        if (parentId == null || menuLevel == null || menuLevel < 1 || menuLevel > 3) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "菜单父级或层级参数无效");
        }
        if (parentId == 0) {
            if (menuLevel != 1) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "顶级菜单的层级必须为 1");
            }
        } else {
            if (Objects.equals(parentId, menuId)) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "菜单不能将自身设为父级");
            }
            SysMenu parent = getById(parentId);
            if (parent == null) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "父级菜单不存在");
            }
            if (!Objects.equals(menuLevel, parent.getMenuLevel() + 1)) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "菜单层级必须比父级菜单深一级");
            }
            validateNoCycle(parent, menuId);
        }

        if (existing != null && !Objects.equals(existing.getMenuLevel(), menuLevel)) {
            long childCount = count(new LambdaQueryWrapper<SysMenu>()
                    .eq(SysMenu::getParentId, menuId));
            if (childCount > 0) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "含有子菜单的节点不能直接更改层级");
            }
        }
    }

    private void validateNoCycle(SysMenu parent, Long menuId) {
        SysMenu ancestor = parent;
        Set<Long> visitedIds = new HashSet<>();
        while (ancestor != null) {
            if (Objects.equals(ancestor.getId(), menuId)) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "不能将菜单移动到自己的子级下");
            }
            if (!visitedIds.add(ancestor.getId())) {
                throw new BusinessException(ApiResponse.CODE_ERROR, "现有菜单数据包含循环引用");
            }
            Long ancestorParentId = ancestor.getParentId();
            if (ancestorParentId == null || ancestorParentId == 0) {
                return;
            }
            ancestor = getById(ancestorParentId);
        }
    }

    private void ensureRouteNameAvailable(String routeName, Long id) {
        if (!StringUtils.hasText(routeName)) {
            return;
        }
        LambdaQueryWrapper<SysMenu> query = new LambdaQueryWrapper<SysMenu>()
                .eq(SysMenu::getRouteName, routeName)
                .ne(id != null, SysMenu::getId, id);
        if (count(query) > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "路由名称已存在");
        }
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}

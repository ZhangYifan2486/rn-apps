package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.javacustom.dto.SysMenuTreeDto;
import com.example.javacustom.entity.SysMenu;
import com.example.javacustom.mapper.SysMenuMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SysMenuServiceImplTest {

    @Mock
    private SysMenuMapper sysMenuMapper;

    private SysMenuServiceImpl sysMenuService;

    @BeforeEach
    void setUp() {
        sysMenuService = new SysMenuServiceImpl();
        ReflectionTestUtils.setField(sysMenuService, "baseMapper", sysMenuMapper);
    }

    @Test
    void navigationTreeIncludesGrantedNodeAndItsAncestorsOnly() {
        when(sysMenuMapper.selectList(ArgumentMatchers.<Wrapper<SysMenu>>any())).thenReturn(List.of(
                menu(1L, 0L, 1),
                menu(2L, 1L, 2),
                menu(3L, 2L, 3),
                menu(4L, 1L, 2)));

        List<SysMenuTreeDto> navigation = sysMenuService.getNavigationTree(List.of(3L));

        assertEquals(1, navigation.size());
        assertEquals(1L, navigation.get(0).getId());
        assertEquals(1, navigation.get(0).getChildren().size());
        assertEquals(2L, navigation.get(0).getChildren().get(0).getId());
        assertEquals(3L, navigation.get(0).getChildren().get(0).getChildren().get(0).getId());
    }

    private SysMenu menu(Long id, Long parentId, int level) {
        SysMenu menu = new SysMenu();
        menu.setId(id);
        menu.setParentId(parentId);
        menu.setMenuLevel(level);
        menu.setName("Menu " + id);
        menu.setStatus(true);
        menu.setVisible(true);
        return menu;
    }
}

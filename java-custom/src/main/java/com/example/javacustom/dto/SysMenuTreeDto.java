package com.example.javacustom.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 后台菜单树节点。
 */
@Data
public class SysMenuTreeDto {

    private Long id;
    private Long parentId;
    private String name;
    private String routeName;
    private String path;
    private String component;
    private String icon;
    private Integer menuLevel;
    private Integer sortOrder;
    private Boolean status;
    private Boolean visible;
    private Boolean keepAlive;
    private String permission;
    private List<SysMenuTreeDto> children = new ArrayList<>();
}

package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 待办可绑定的项目事务选项。
 *
 * @param id          事务 ID
 * @param name        事务名称
 * @param projectId   所属项目 ID
 * @param projectName 所属项目名称
 * @param status      事务状态：TODO / IN_PROGRESS / COMPLETED / CANCELLED
 * @param path        事务在项目内的层级路径（父事务 / 子事务）
 */
@Schema(description = "待办可绑定的项目事务选项")
public record TodoTaskOptionVo(
        Long id,
        String name,
        Long projectId,
        String projectName,
        String status,
        String path
) {
}

package com.example.javacustom.service;

import com.example.javacustom.dto.TodoDto;
import com.example.javacustom.dto.TodoTaskOptionVo;
import com.example.javacustom.entity.BizTodo;

import java.util.List;

/**
 * 待办管理 Service 接口。
 * <p>待办按创建人隔离：所有操作仅对创建人本人可见与可管理。</p>
 */
public interface TodoService {

    /** 状态：已创建 */
    String STATUS_CREATED = "CREATED";

    /** 状态：办理中 */
    String STATUS_PROCESSING = "PROCESSING";

    /** 状态：已完结 */
    String STATUS_COMPLETED = "COMPLETED";

    /**
     * 当前登录用户创建的待办列表。
     *
     * @param status   状态筛选（可选）
     * @param category 分类筛选（可选）
     * @param keyword  标题/描述/分类关键字（可选）
     * @param username 当前登录用户名
     * @param userType 当前登录身份类型（ADMIN/STAFF）
     * @return 待办列表（按更新时间倒序）
     */
    List<BizTodo> list(String status, String category, String keyword, String username, String userType);

    /**
     * 查询待办详情（仅创建人可见，其他人视为不存在）。
     */
    BizTodo findById(Long id, String username, String userType);

    /**
     * 新建待办，创建人为当前登录用户，默认状态为已创建。
     */
    BizTodo create(TodoDto dto, String username, String userType);

    /**
     * 更新待办（仅创建人可操作）。
     */
    BizTodo update(Long id, TodoDto dto, String username, String userType);

    /**
     * 更新待办状态（仅创建人可操作）。
     */
    BizTodo updateStatus(Long id, String status, String username, String userType);

    /**
     * 删除待办（仅创建人可操作）。
     */
    void delete(Long id, String username, String userType);

    /**
     * 可绑定的项目事务选项：当前用户可见、且不属于已归档项目的事务。
     */
    List<TodoTaskOptionVo> taskOptions(String username, String userType);

    /**
     * 待办分类选项：读取字典 todo_category 的数组值。
     */
    List<String> categories();
}

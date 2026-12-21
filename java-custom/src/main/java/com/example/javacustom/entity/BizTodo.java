package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 待办实体，对应数据库表 biz_todo。
 * <p>
 * 待办按创建人隔离：只有创建人本人（ownerUsername + ownerUserType）可以查看和管理。
 * 状态：CREATED 已创建 / PROCESSING 办理中 / COMPLETED 已完结。
 * </p>
 */
@Data
@TableName("biz_todo")
public class BizTodo {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 待办标题。
     */
    @TableField("title")
    private String title;

    /**
     * 待办详情/描述。
     */
    @TableField("description")
    private String description;

    /**
     * 状态：CREATED 已创建 / PROCESSING 办理中 / COMPLETED 已完结。
     */
    @TableField("status")
    private String status;

    @TableField("repeat_type")
    private String repeatType;

    /**
     * 分类，取自字典 todo_category 的数组项。
     */
    @TableField("category")
    private String category;

    /**
     * 图片地址：上传后的 /public/todo-images/... 或外部 http(s) 链接。
     */
    @TableField("image_url")
    private String imageUrl;

    /**
     * 开始日期。
     */
    @TableField("start_date")
    private LocalDate startDate;

    /**
     * 结束日期。
     */
    @TableField("end_date")
    private LocalDate endDate;

    /**
     * 可选绑定的项目事务 ID。
     */
    @TableField("task_id")
    private Long taskId;

    /**
     * 创建人用户名（可见性与管理权限依据）。
     */
    @TableField("owner_username")
    private String ownerUsername;

    /**
     * 创建人身份类型：ADMIN / STAFF。
     */
    @TableField("owner_user_type")
    private String ownerUserType;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    /**
     * 展示用：绑定的事务名称（不落库）。
     */
    @TableField(exist = false)
    private String taskName;

    /**
     * 展示用：绑定的事务状态（不落库）。
     */
    @TableField(exist = false)
    private String taskStatus;

    /**
     * 展示用：绑定事务所属项目 ID（不落库）。
     */
    @TableField(exist = false)
    private Long projectId;

    /**
     * 展示用：绑定事务所属项目名称（不落库）。
     */
    @TableField(exist = false)
    private String projectName;

    /**
     * 展示用：待办完结时同步绑定事务的结果提示（不落库，如「绑定事务已同步完成」或未同步原因）。
     */
    @TableField(exist = false)
    private String taskSyncMessage;
}

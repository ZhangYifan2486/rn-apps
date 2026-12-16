package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@TableName("project_task")
public class ProjectTask {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("project_id")
    private Long projectId;

    @TableField("parent_id")
    private Long parentId;

    @TableField("relation_type")
    private String relationType;

    @TableField("name")
    private String name;

    @TableField("detail")
    private String detail;

    @TableField("description")
    private String description;

    @TableField("owner_staff_id")
    private Long ownerStaffId;

    @TableField("start_date")
    private LocalDate startDate;

    @TableField("end_date")
    private LocalDate endDate;

    @TableField("status")
    private String status;

    @TableField("created_by")
    private String createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @TableField(exist = false)
    private List<Long> participantStaffIds = new ArrayList<>();

    @TableField(exist = false)
    private List<ProjectTask> children = new ArrayList<>();
}

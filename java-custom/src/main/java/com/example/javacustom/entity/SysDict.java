package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 系统字典实体，对应数据库表 sys_dict。
 * <p>
 * 当前使用的字典键：
 * <ul>
 *     <li>work_start_time：上班时间（如 08:00），用于员工状态计算；</li>
 *     <li>work_end_time：下班时间（如 17:00），用于员工状态计算；</li>
 *     <li>task_current_project_id：事务管理当前选中的项目 ID；</li>
 *     <li>todo_category：待办分类（数组类型字典，如 ["日常工作","采购"]）。</li>
 * </ul>
 * 字典值类型由 {@code value_type} 区分：TEXT 文本、OBJECT 对象（可嵌套一层对象）、ARRAY 数组，
 * OBJECT/ARRAY 的 {@code dict_value} 存储紧凑 JSON 字符串。
 */
@Data
@TableName("sys_dict")
public class SysDict {

    /**
     * 主键 ID，数据库自增。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 字典键（唯一）。
     */
    @TableField("dict_key")
    private String dictKey;

    /**
     * 字典值（文本，或 OBJECT/ARRAY 的 JSON 字符串）。
     */
    @TableField("dict_value")
    private String dictValue;

    /**
     * 字典值类型：TEXT 文本（默认）、OBJECT 对象、ARRAY 数组。
     */
    @TableField("value_type")
    private String valueType;

    /**
     * 显示名称（如"上班时间"）。
     */
    @TableField("label")
    private String label;

    /**
     * 备注说明。
     */
    @TableField("remark")
    private String remark;
}

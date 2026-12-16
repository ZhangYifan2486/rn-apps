package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内消息接收记录实体，对应数据库表 biz_message_receiver。
 * <p>
 * 按接收人 + 身份类型维护已读状态；接收记录 ID 作为 App 增量拉取的游标（afterId）。
 * </p>
 */
@Data
@TableName("biz_message_receiver")
public class BizMessageReceiver {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 消息 ID，关联 biz_message。
     */
    @TableField("message_id")
    private Long messageId;

    /**
     * 接收人用户名。
     */
    @TableField("receiver_username")
    private String receiverUsername;

    /**
     * 接收人身份类型：STAFF 职员 / ADMIN 管理员。
     */
    @TableField("receiver_type")
    private String receiverType;

    /**
     * 是否已读：0 未读，1 已读。
     */
    @TableField("read_flag")
    private Integer readFlag;

    /**
     * 已读时间。
     */
    @TableField("read_at")
    private LocalDateTime readAt;

    @TableField("created_at")
    private LocalDateTime createdAt;
}

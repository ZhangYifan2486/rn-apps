package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内消息实体，对应数据库表 biz_message。
 * <p>
 * 一条消息可发送给多个接收人，接收与已读状态记录在 biz_message_receiver；
 * 消息内容落库保存，App 端每次进入或回到前台时按接收记录 ID 增量拉取。
 * </p>
 */
@Data
@TableName("biz_message")
public class BizMessage {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 消息标题。
     */
    @TableField("title")
    private String title;

    /**
     * 消息内容。
     */
    @TableField("content")
    private String content;

    /**
     * 消息类型：SYSTEM 系统消息 / TASK 事务 / AUDIT 审批 等。
     */
    @TableField("type")
    private String type;

    /**
     * 关联业务类型（可选）。
     */
    @TableField("biz_type")
    private String bizType;

    /**
     * 关联业务 ID（可选）。
     */
    @TableField("biz_id")
    private Long bizId;

    /**
     * 发送人用户名（系统自动触发时可为空）。
     */
    @TableField("sender_username")
    private String senderUsername;

    @TableField("created_at")
    private LocalDateTime createdAt;

    /**
     * 展示用：接收人数（不落库，消息发送历史与非数据库字段）。
     */
    @TableField(exist = false)
    private Long receiverCount;

    /**
     * 展示用：接收人摘要（如「全体职员（6人）」「张三、李四」，不落库）。
     */
    @TableField(exist = false)
    private String receiverSummary;
}

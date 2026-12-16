package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 一对一聊天消息实体，对应数据库表 biz_chat_message。
 * <p>
 * read_flag 表示接收人是否已读：0 未读，1 已读；接收人拉取消息时自动标记为已读。
 * </p>
 */
@Data
@TableName("biz_chat_message")
public class BizChatMessage {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 会话 ID，关联 biz_chat_conversation。
     */
    @TableField("conversation_id")
    private Long conversationId;

    /**
     * 发送人用户名。
     */
    @TableField("sender_username")
    private String senderUsername;

    /**
     * 消息内容。
     */
    @TableField("content")
    private String content;

    /**
     * 接收人是否已读：0 未读，1 已读。
     */
    @TableField("read_flag")
    private Integer readFlag;

    @TableField("created_at")
    private LocalDateTime createdAt;
}

package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 一对一会话实体，对应数据库表 biz_chat_conversation。
 * <p>
 * 两个参与者按用户名字典序存入 userOne / userTwo，配合唯一键保证同一对职员只有一个会话。
 * </p>
 */
@Data
@TableName("biz_chat_conversation")
public class BizChatConversation {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 参与者一（用户名按字典序较小）。
     */
    @TableField("user_one")
    private String userOne;

    /**
     * 参与者二（用户名按字典序较大）。
     */
    @TableField("user_two")
    private String userTwo;

    /**
     * 最后一条消息摘要。
     */
    @TableField("last_message")
    private String lastMessage;

    /**
     * 最后一条消息发送人用户名。
     */
    @TableField("last_sender_username")
    private String lastSenderUsername;

    /**
     * 最后一条消息时间。
     */
    @TableField("last_message_at")
    private LocalDateTime lastMessageAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;
}

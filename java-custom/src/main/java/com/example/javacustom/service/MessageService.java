package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.MessagePullVo;
import com.example.javacustom.dto.MessageSendDto;
import com.example.javacustom.dto.MessageStaffOptionVo;
import com.example.javacustom.dto.MessageUnreadVo;
import com.example.javacustom.entity.BizMessage;

import java.util.List;

/**
 * 站内消息 Service 接口。
 * <p>
 * 第一阶段采用 MySQL 落库 + REST 拉取：管理端发送给职员，App 端进入/回到前台时增量拉取并弹本地通知。
 * 发送权限仅管理员；接收、未读数与已读标记均按当前登录用户与身份类型隔离。
 * </p>
 */
public interface MessageService {

    /** 默认消息类型：系统消息 */
    String TYPE_SYSTEM = "SYSTEM";

    /** 默认消息标题 */
    String DEFAULT_TITLE = "系统消息";

    /** 接收人身份类型：职员 */
    String RECEIVER_TYPE_STAFF = "STAFF";

    /**
     * 管理员发送站内消息：targetUsernames 为空时发送给全部职员。
     *
     * @param username 当前登录用户名
     * @param userType 当前登录身份类型
     * @param dto      发送内容
     * @return 发送后的消息（含接收人数）
     */
    BizMessage send(String username, String userType, MessageSendDto dto);

    /**
     * 管理员查看已发送消息历史（按发送时间倒序，带接收人数与接收人摘要）。
     */
    IPage<BizMessage> sentPage(String username, String userType, long current, long size);

    /**
     * 管理端消息发送对象选项：全部可接收消息的职员（仅管理员）。
     */
    List<MessageStaffOptionVo> staffOptions(String username, String userType);

    /**
     * App 增量拉取当前登录用户的消息：按接收记录 ID 升序返回 id &gt; afterId 的记录。
     *
     * @param afterId 本地已拉取的最后一条接收记录 ID，首次传 0
     * @param size    本次拉取数量（1~100）
     */
    List<MessagePullVo> pull(String username, String userType, Long afterId, long size);

    /**
     * 当前登录用户的消息分页（按接收时间倒序）。
     */
    IPage<MessagePullVo> page(String username, String userType, long current, long size);

    /**
     * 当前登录用户的未读消息数。
     */
    MessageUnreadVo unreadCount(String username, String userType);

    /**
     * 标记单条接收记录为已读（仅接收人本人可操作）。
     *
     * @param receiverId 接收记录 ID
     */
    void markRead(Long receiverId, String username, String userType);

    /**
     * 将当前登录用户的全部未读消息标记为已读。
     */
    void markAllRead(String username, String userType);
}

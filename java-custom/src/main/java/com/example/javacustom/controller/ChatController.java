package com.example.javacustom.controller;

import com.example.javacustom.dto.ChatContactVo;
import com.example.javacustom.dto.ChatConversationVo;
import com.example.javacustom.dto.ChatMessageSendDto;
import com.example.javacustom.dto.ChatMessageVo;
import com.example.javacustom.dto.ChatStartDto;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.service.ChatService;
import com.example.javacustom.support.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 员工一对一聊天接口（App 聊天页）。
 * <p>
 * 会话列表、发起与指定职员的会话、拉取消息、发送消息；
 * 所有操作仅限会话参与者本人，非参与者访问会话返回「会话不存在」。
 * </p>
 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@Tag(name = "员工聊天", description = "App 聊天页：联系人、会话列表、发起聊天、消息收发")
public class ChatController {

    private final ChatService chatService;

    @GetMapping("/contacts")
    @Operation(summary = "聊天联系人列表（全部职员，排除当前登录用户）")
    public ApiResponse<List<ChatContactVo>> contacts(HttpServletRequest request) {
        return ApiResponse.success(chatService.contacts(
                username(request), userType(request)));
    }

    @GetMapping("/conversations")
    @Operation(summary = "会话列表（按最后消息时间倒序，带未读数）")
    public ApiResponse<List<ChatConversationVo>> conversations(HttpServletRequest request) {
        return ApiResponse.success(chatService.conversations(
                username(request), userType(request)));
    }

    @PostMapping("/conversations")
    @Operation(summary = "发起聊天（与指定职员创建或获取已有会话）")
    public ApiResponse<ChatConversationVo> startConversation(
            HttpServletRequest request, @RequestBody @Valid ChatStartDto dto) {
        return ApiResponse.success("会话已就绪",
                chatService.startConversation(username(request), userType(request), dto));
    }

    @GetMapping("/conversations/{id}/messages")
    @Operation(summary = "拉取会话消息（按时间正序，自动将对方消息标记为已读）",
            description = "不传 afterId 返回最新 size 条；传 afterId 只返回 ID 大于 afterId 的新消息")
    public ApiResponse<List<ChatMessageVo>> messages(
            HttpServletRequest request,
            @PathVariable Long id,
            @RequestParam(required = false) Long afterId,
            @RequestParam(defaultValue = "50") long size) {
        return ApiResponse.success(chatService.messages(
                id, username(request), userType(request), afterId, size));
    }

    @PostMapping("/conversations/{id}/messages")
    @Operation(summary = "发送聊天消息")
    public ApiResponse<ChatMessageVo> sendMessage(
            HttpServletRequest request,
            @PathVariable Long id,
            @RequestBody @Valid ChatMessageSendDto dto) {
        return ApiResponse.success("发送成功",
                chatService.sendMessage(id, username(request), userType(request), dto));
    }

    private String username(HttpServletRequest request) {
        return JwtInterceptor.getLoginUsername(request);
    }

    private String userType(HttpServletRequest request) {
        return JwtInterceptor.getLoginUserType(request);
    }
}

package com.example.javacustom.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.dto.MessagePullVo;
import com.example.javacustom.dto.MessageSendDto;
import com.example.javacustom.dto.MessageStaffOptionVo;
import com.example.javacustom.dto.MessageUnreadVo;
import com.example.javacustom.entity.BizMessage;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.service.MessageService;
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
 * 站内消息接口。
 * <p>
 * 管理端：发送消息（默认发给全体职员）、查看已发送消息历史（态势信息页聊天面板）
 * 职员端：增量拉取消息、分页列表、未读数、标记已读/全部已读（App 每次进入/回到前台拉取）
 * </p>
 */
@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
@Tag(name = "消息通知", description = "站内消息发送、App 增量拉取、未读数与已读标记")
public class MessageController {

    private final MessageService messageService;

    @PostMapping("/send")
    @Operation(summary = "发送站内消息（仅管理员）",
            description = "不传 targetUsernames 时发送给全部职员；消息落库后由 App 拉取并弹本地通知")
    public ApiResponse<BizMessage> send(HttpServletRequest request,
                                        @RequestBody @Valid MessageSendDto dto) {
        return ApiResponse.success("消息已发送",
                messageService.send(username(request), userType(request), dto));
    }

    @GetMapping("/sent/page")
    @Operation(summary = "已发送消息分页（仅管理员，带接收人数）",
            description = "按发送时间倒序，用于管理端聊天面板展示与统计消息总数")
    public ApiResponse<IPage<BizMessage>> sentPage(HttpServletRequest request,
                                                   @RequestParam(defaultValue = "1") long current,
                                                   @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.success(messageService.sentPage(
                username(request), userType(request), current, size));
    }

    @GetMapping("/staff-options")
    @Operation(summary = "消息发送对象职员选项（仅管理员）",
            description = "用于管理端聊天面板选择指定职员发送消息；不传 targetUsernames 时发送给全体职员")
    public ApiResponse<List<MessageStaffOptionVo>> staffOptions(HttpServletRequest request) {
        return ApiResponse.success(messageService.staffOptions(
                username(request), userType(request)));
    }

    @GetMapping("/pull")
    @Operation(summary = "App 增量拉取消息",
            description = "按接收记录 ID 升序返回 id > afterId 的消息；afterId 传本地已拉取的最后一条 receiverId，首次传 0")
    public ApiResponse<List<MessagePullVo>> pull(HttpServletRequest request,
                                                 @RequestParam(defaultValue = "0") Long afterId,
                                                 @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.success(messageService.pull(
                username(request), userType(request), afterId, size));
    }

    @GetMapping("/page")
    @Operation(summary = "当前用户消息分页（按接收时间倒序）")
    public ApiResponse<IPage<MessagePullVo>> page(HttpServletRequest request,
                                                  @RequestParam(defaultValue = "1") long current,
                                                  @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.success(messageService.page(
                username(request), userType(request), current, size));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "当前用户未读消息数")
    public ApiResponse<MessageUnreadVo> unreadCount(HttpServletRequest request) {
        return ApiResponse.success(messageService.unreadCount(
                username(request), userType(request)));
    }

    @PostMapping("/{receiverId}/read")
    @Operation(summary = "标记单条接收记录为已读",
            description = "receiverId 为 /pull 或 /page 返回的 receiverId，仅接收人本人可操作")
    public ApiResponse<Void> markRead(HttpServletRequest request, @PathVariable Long receiverId) {
        messageService.markRead(receiverId, username(request), userType(request));
        return ApiResponse.success("消息已读", null);
    }

    @PostMapping("/read-all")
    @Operation(summary = "当前用户全部未读消息标记为已读")
    public ApiResponse<Void> markAllRead(HttpServletRequest request) {
        messageService.markAllRead(username(request), userType(request));
        return ApiResponse.success("全部消息已标记为已读", null);
    }

    private String username(HttpServletRequest request) {
        return JwtInterceptor.getLoginUsername(request);
    }

    private String userType(HttpServletRequest request) {
        return JwtInterceptor.getLoginUserType(request);
    }
}

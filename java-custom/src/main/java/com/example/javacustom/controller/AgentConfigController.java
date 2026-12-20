package com.example.javacustom.controller;

import com.example.javacustom.dto.AgentChatRequest;
import com.example.javacustom.dto.AgentChatResponse;
import com.example.javacustom.dto.AgentConfigDto;
import com.example.javacustom.dto.AgentConfigVo;
import com.example.javacustom.dto.AgentPreviewVo;
import com.example.javacustom.entity.AgentConfig;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.service.AgentAccessService;
import com.example.javacustom.service.AgentPermissions;
import com.example.javacustom.service.AgentChatService;
import com.example.javacustom.service.AgentConfigService;
import com.example.javacustom.service.AgentPreviewService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Set;

/**
 * 内置 AI Agent 接口：配置读写、公开简介、对话以及批量操作预览确认。
 */
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
@Tag(name = "AI Agent", description = "内置 AI 助手配置、对话与批量操作预览")
public class AgentConfigController {

    private final AgentConfigService agentConfigService;
    private final AgentAccessService agentAccessService;
    private final AgentPermissions permissions;
    private final AgentChatService agentChatService;
    private final AgentPreviewService agentPreviewService;

    @Operation(summary = "获取 Agent 简介", description = "所有已登录用户可用，仅返回名称、欢迎语、启用状态等非敏感信息")
    @GetMapping("/profile")
    public ApiResponse<Map<String, Object>> profile(HttpServletRequest request) {
        AgentConfig config = agentConfigService.getConfig();
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("canConfigure", "ADMIN".equals(JwtInterceptor.getLoginUserType(request))
                && agentAccessService.isSystemAdmin(JwtInterceptor.getLoginUsername(request)));
        profile.put("name", config.getName());
        profile.put("welcomeMessage", config.getWelcomeMessage());
        profile.put("enabled", config.getEnabled());
        profile.put("model", config.getModel());
        profile.put("hasApiKey", StringUtils.hasText(config.getApiKey()));
        return ApiResponse.success(profile);
    }

    @Operation(summary = "获取 Agent 配置", description = "仅系统管理员可用，API Key 脱敏返回")
    @GetMapping("/config")
    public ApiResponse<AgentConfigVo> getConfig(HttpServletRequest request) {
        requireAdmin(request);
        return ApiResponse.success(agentConfigService.getConfigView());
    }

    @Operation(summary = "保存 Agent 配置", description = "仅系统管理员可用，API Key 留空或传脱敏掩码时保持原值")
    @PutMapping("/config")
    public ApiResponse<AgentConfigVo> saveConfig(HttpServletRequest request,
                                                 @RequestBody @Valid AgentConfigDto dto) {
        requireAdmin(request);
        return ApiResponse.success("Agent 配置已保存", agentConfigService.saveConfig(dto));
    }

    @Operation(summary = "Agent 对话", description = "执行模型对话与内部工具调用，批量变更只会生成预览等待用户确认")
    @PostMapping("/chat")
    public ApiResponse<AgentChatResponse> chat(HttpServletRequest request,
                                               @RequestBody @Valid AgentChatRequest body) {
        return ApiResponse.success(agentChatService.chat(permissions.resolve(request), body));
    }

    @Operation(summary = "查询批量操作预览", description = "仅预览创建人可查看")
    @GetMapping("/previews/{id}")
    public ApiResponse<AgentPreviewVo> getPreview(HttpServletRequest request, @PathVariable Long id) {
        return ApiResponse.success(agentPreviewService.getPreview(id, permissions.resolve(request)));
    }

    @Operation(summary = "确认执行批量操作", description = "按预览内容逐条执行变更并返回每条结果")
    @PostMapping("/previews/{id}/confirm")
    public ApiResponse<AgentPreviewVo> confirmPreview(HttpServletRequest request, @PathVariable Long id,
                                                       @RequestParam(required = false) MultipartFile image) {
        return ApiResponse.success("变更已执行", agentPreviewService.confirm(id, permissions.resolve(request), image));
    }

    @Operation(summary = "取消批量操作", description = "放弃待确认的预览，不修改任何业务数据")
    @PostMapping("/previews/{id}/cancel")
    public ApiResponse<AgentPreviewVo> cancelPreview(HttpServletRequest request, @PathVariable Long id) {
        return ApiResponse.success("已取消本次批量操作",
                agentPreviewService.cancel(id, permissions.resolve(request)));
    }

    @GetMapping("/roles/{roleId}/permissions")
    public ApiResponse<List<AgentPermissions.Row>> permissions(HttpServletRequest request, @PathVariable Integer roleId) {
        requireAdmin(request);
        return ApiResponse.success(permissions.rows(roleId));
    }

    @PutMapping("/roles/{roleId}/permissions")
    public ApiResponse<Void> savePermissions(HttpServletRequest request, @PathVariable Integer roleId,
                                             @RequestBody Set<AgentPermissions.Grant> grants) {
        requireAdmin(request);
        permissions.save(roleId, grants);
        return ApiResponse.success();
    }

    private void requireAdmin(HttpServletRequest request) {
        if (!"ADMIN".equals(JwtInterceptor.getLoginUserType(request))) {
            throw new BusinessException(ApiResponse.CODE_FORBIDDEN, "仅系统管理员可管理 AI 权限");
        }
        agentAccessService.requireSystemAdmin(JwtInterceptor.getLoginUsername(request));
    }
}

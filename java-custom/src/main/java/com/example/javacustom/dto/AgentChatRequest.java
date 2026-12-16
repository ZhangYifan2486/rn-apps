package com.example.javacustom.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * Agent 对话请求。
 */
@Data
public class AgentChatRequest {

    /** 会话 ID，不传则由服务端生成 */
    @Size(max = 64, message = "会话 ID 不能超过 64 个字符")
    private String conversationId;

    /** 文本消息，上传附件时可为空 */
    @Size(max = 4000, message = "消息内容不能超过 4000 个字符")
    private String message;

    /** 最近的对话历史，由前端回传，服务端只保留有限条数 */
    @Size(max = 40, message = "历史消息不能超过 40 条")
    private List<HistoryMessage> history;

    /** 附件：图片（image）或表格（spreadsheet，支持 xlsx / csv） */
    @Valid
    @Size(max = 4, message = "单次最多上传 4 个附件")
    private List<Attachment> attachments;

    @Data
    public static class HistoryMessage {
        /** user 或 assistant */
        private String role;
        @Size(max = 8000, message = "单条历史消息不能超过 8000 个字符")
        private String content;
    }

    @Data
    public static class Attachment {
        /** image / spreadsheet */
        private String kind;

        @Size(max = 255, message = "附件名称过长")
        private String name;

        @Size(max = 100, message = "附件 MIME 类型过长")
        private String mimeType;

        /** Base64 或 Data URL（data:image/png;base64,...） */
        @Size(max = 20_000_000, message = "附件内容过大，请控制单个附件不超过 5 MB")
        private String data;
    }
}

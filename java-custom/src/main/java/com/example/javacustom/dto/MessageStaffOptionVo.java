package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息发送对象职员选项 VO（管理端聊天面板选择个人发送）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "消息发送对象职员选项")
public class MessageStaffOptionVo {

    @Schema(description = "职员登录用户名")
    private String username;

    @Schema(description = "职员姓名")
    private String name;

    @Schema(description = "所属部门")
    private String dept;
}

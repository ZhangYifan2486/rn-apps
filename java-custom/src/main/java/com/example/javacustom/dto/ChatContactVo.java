package com.example.javacustom.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 聊天联系人选项 VO（发起聊天选择职员）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "聊天联系人")
public class ChatContactVo {

    @Schema(description = "职员用户名")
    private String username;

    @Schema(description = "职员姓名")
    private String name;

    @Schema(description = "所属部门")
    private String dept;
}

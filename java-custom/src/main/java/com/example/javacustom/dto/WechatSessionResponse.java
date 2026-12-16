package com.example.javacustom.dto;

import com.alibaba.fastjson2.annotation.JSONField;
import lombok.Data;

/**
 * 微信 jscode2session 接口响应。
 */
@Data
public class WechatSessionResponse {

    /** 用户唯一标识 */
    private String openid;

    /** 会话密钥 */
    @JSONField(name = "session_key")
    private String sessionKey;

    /** 用户在开放平台的唯一标识 */
    private String unionid;

    /** 错误码，0 或 null 表示成功 */
    private Integer errcode;

    /** 错误信息 */
    private String errmsg;
}

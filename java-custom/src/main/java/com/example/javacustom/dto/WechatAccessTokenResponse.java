package com.example.javacustom.dto;

import com.alibaba.fastjson2.annotation.JSONField;
import lombok.Data;

/**
 * 微信获取接口调用凭据（cgi-bin/token）接口响应。
 */
@Data
public class WechatAccessTokenResponse {

    /** 接口调用凭据 */
    @JSONField(name = "access_token")
    private String accessToken;

    /** 凭据有效期（秒） */
    @JSONField(name = "expires_in")
    private Integer expiresIn;

    /** 错误码，0 或 null 表示成功 */
    private Integer errcode;

    /** 错误信息 */
    private String errmsg;

    /**
     * 是否获取成功。
     */
    public boolean success() {
        return accessToken != null && !accessToken.isBlank();
    }
}

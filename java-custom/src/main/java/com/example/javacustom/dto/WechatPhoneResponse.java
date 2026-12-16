package com.example.javacustom.dto;

import com.alibaba.fastjson2.annotation.JSONField;
import lombok.Data;

/**
 * 微信手机号快速验证（wxa/business/getuserphonenumber）接口响应。
 */
@Data
public class WechatPhoneResponse {

    /** 错误码，0 表示成功 */
    private Integer errcode;

    /** 错误信息 */
    private String errmsg;

    /** 手机号信息 */
    @JSONField(name = "phone_info")
    private PhoneInfo phoneInfo;

    /**
     * 是否获取成功。
     */
    public boolean success() {
        return (errcode == null || errcode == 0) && phoneInfo != null;
    }

    /**
     * 手机号信息。
     */
    @Data
    public static class PhoneInfo {

        /** 带区号的手机号，如 +86 13800000000 */
        private String phoneNumber;

        /** 不带区号的手机号，如 13800000000 */
        private String purePhoneNumber;

        /** 区号，如 86 */
        private String countryCode;
    }
}

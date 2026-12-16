package com.example.javacustom.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 微信小程序相关配置，对应 application.yml 中的 app.wechat.*。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.wechat")
public class WechatProperties {

    /** 小程序 AppID */
    private String appid;

    /** 小程序 AppSecret */
    private String secret;

    /** code 换取 openid 的微信接口地址 */
    private String code2sessionUrl = "https://api.weixin.qq.com/sns/jscode2session";

    /** 获取接口调用凭据（access_token）的微信接口地址 */
    private String accessTokenUrl = "https://api.weixin.qq.com/cgi-bin/token";

    /** 手机号快速验证（phoneCode 换取真实手机号）的微信接口地址 */
    private String phoneNumberUrl = "https://api.weixin.qq.com/wxa/business/getuserphonenumber";

    /** 微信接口连接超时（毫秒） */
    private int connectTimeout = 3000;

    /** 微信接口读取超时（毫秒） */
    private int readTimeout = 5000;

    /**
     * 是否已配置 appid/secret。
     */
    public boolean configured() {
        return appid != null && !appid.isBlank()
                && secret != null && !secret.isBlank()
                && !appid.startsWith("your-")
                && !secret.startsWith("your-");
    }
}

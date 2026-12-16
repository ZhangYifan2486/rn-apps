package com.example.javacustom.service;

import com.alibaba.fastjson2.JSON;
import com.example.javacustom.config.WechatProperties;
import com.example.javacustom.dto.WechatAccessTokenResponse;
import com.example.javacustom.dto.WechatPhoneResponse;
import com.example.javacustom.dto.WechatSessionResponse;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Collections;

/**
 * 微信鉴权服务：使用 wx.login 返回的 code 换取真实 openid，
 * 使用 getPhoneNumber 返回的 phoneCode 换取真实手机号。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WechatAuthService {

    private final WechatProperties wechatProperties;
    private final RestTemplate restTemplate;

    /** access_token 进程内缓存值 */
    private volatile String cachedAccessToken;

    /** access_token 缓存失效时间戳（毫秒） */
    private volatile long accessTokenExpireAt;

    /**
     * 使用 code 向微信换取 openid。
     *
     * @param code wx.login 返回的临时凭证
     * @return 微信会话信息（含 openid）
     * @throws BusinessException 未配置小程序参数、code 无效或微信接口异常时抛出
     */
    public WechatSessionResponse code2Session(String code) {
        if (!StringUtils.hasText(code)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "code 不能为空");
        }
        if (!wechatProperties.configured()) {
            throw new BusinessException(ApiResponse.CODE_ERROR,
                    "未配置小程序 appid/secret，请在 application.yml 的 app.wechat 下配置");
        }

        URI uri = UriComponentsBuilder.fromUriString(wechatProperties.getCode2sessionUrl())
                .queryParam("appid", wechatProperties.getAppid())
                .queryParam("secret", wechatProperties.getSecret())
                .queryParam("js_code", code)
                .queryParam("grant_type", "authorization_code")
                .build()
                .toUri();

        String body;
        try {
            body = restTemplate.getForObject(uri, String.class);
        } catch (RestClientException e) {
            log.error("调用微信 code2session 接口失败", e);
            throw new BusinessException(ApiResponse.CODE_ERROR, "微信服务暂不可用，请稍后重试");
        }

        if (!StringUtils.hasText(body)) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "微信返回内容为空");
        }

        WechatSessionResponse session = JSON.parseObject(body, WechatSessionResponse.class);
        if (session == null || !StringUtils.hasText(session.getOpenid())) {
            String msg = session == null ? body : session.getErrmsg();
            log.warn("code 换取 openid 失败: code={}, response={}", code, body);
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "微信登录失败：" + (msg == null ? "无效的 code" : msg));
        }
        return session;
    }

    /**
     * 使用小程序端 getPhoneNumber 返回的 phoneCode 换取真实手机号。
     * <p>
     * 小程序端拿不到明文手机号，只能拿到一次性 phoneCode，必须由后端换取，
     * 所以前端直接上报的手机号不可信。
     *
     * @param phoneCode 手机号授权返回的临时凭证
     * @return 真实手机号（纯号码，不含区号）
     * @throws BusinessException 未配置小程序参数、phoneCode 无效或微信接口异常时抛出
     */
    public String getPhoneNumber(String phoneCode) {
        if (!StringUtils.hasText(phoneCode)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "phoneCode 不能为空");
        }
        if (!wechatProperties.configured()) {
            throw new BusinessException(ApiResponse.CODE_ERROR,
                    "未配置小程序 appid/secret，请在 application.yml 的 app.wechat 下配置");
        }

        URI uri = UriComponentsBuilder.fromUriString(wechatProperties.getPhoneNumberUrl())
                .queryParam("access_token", accessToken())
                .build()
                .toUri();

        String body;
        try {
            body = restTemplate.postForObject(uri, Collections.singletonMap("code", phoneCode), String.class);
        } catch (RestClientException e) {
            log.error("调用微信 getuserphonenumber 接口失败", e);
            throw new BusinessException(ApiResponse.CODE_ERROR, "微信服务暂不可用，请稍后重试");
        }

        if (!StringUtils.hasText(body)) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "微信返回内容为空");
        }

        WechatPhoneResponse response = JSON.parseObject(body, WechatPhoneResponse.class);
        WechatPhoneResponse.PhoneInfo phoneInfo = response == null ? null : response.getPhoneInfo();
        String phone = phoneInfo == null ? null
                : (StringUtils.hasText(phoneInfo.getPurePhoneNumber())
                        ? phoneInfo.getPurePhoneNumber()
                        : phoneInfo.getPhoneNumber());
        if (!StringUtils.hasText(phone)) {
            String msg = response == null ? body : response.getErrmsg();
            log.warn("phoneCode 换取手机号失败: response={}", body);
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "获取微信手机号失败：" + (msg == null ? "无效的 phoneCode" : msg));
        }
        return phone;
    }

    /**
     * 获取接口调用凭据 access_token，带进程内缓存。
     * <p>
     * 微信对 access_token 的获取次数有限制，且新 token 会使旧 token 失效，
     * 因此这里缓存复用，并在过期前 5 分钟主动刷新。
     *
     * @return access_token
     * @throws BusinessException 微信接口异常或返回异常时抛出
     */
    private String accessToken() {
        if (StringUtils.hasText(cachedAccessToken) && System.currentTimeMillis() < accessTokenExpireAt) {
            return cachedAccessToken;
        }
        synchronized (this) {
            if (StringUtils.hasText(cachedAccessToken) && System.currentTimeMillis() < accessTokenExpireAt) {
                return cachedAccessToken;
            }

            URI uri = UriComponentsBuilder.fromUriString(wechatProperties.getAccessTokenUrl())
                    .queryParam("grant_type", "client_credential")
                    .queryParam("appid", wechatProperties.getAppid())
                    .queryParam("secret", wechatProperties.getSecret())
                    .build()
                    .toUri();

            String body;
            try {
                body = restTemplate.getForObject(uri, String.class);
            } catch (RestClientException e) {
                log.error("调用微信 access_token 接口失败", e);
                throw new BusinessException(ApiResponse.CODE_ERROR, "微信服务暂不可用，请稍后重试");
            }

            WechatAccessTokenResponse response = StringUtils.hasText(body)
                    ? JSON.parseObject(body, WechatAccessTokenResponse.class)
                    : null;
            if (response == null || !response.success()) {
                String msg = response == null ? body : response.getErrmsg();
                log.warn("获取 access_token 失败: response={}", body);
                throw new BusinessException(ApiResponse.CODE_ERROR,
                        "获取微信 access_token 失败：" + (msg == null ? "微信返回异常" : msg));
            }
            cachedAccessToken = response.getAccessToken();
            // 提前 5 分钟失效，避免边界上拿到刚过期的 token
            int expiresIn = response.getExpiresIn() == null ? 7200 : response.getExpiresIn();
            accessTokenExpireAt = System.currentTimeMillis() + Math.max(expiresIn - 300, 60) * 1000L;
            return cachedAccessToken;
        }
    }
}

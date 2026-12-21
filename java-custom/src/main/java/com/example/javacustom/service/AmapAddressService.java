package com.example.javacustom.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.example.javacustom.support.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Service
public class AmapAddressService {
    private final String key;
    private final HttpClient client;

    @Autowired
    public AmapAddressService(@Value("${amap.web-service-key:${AMAP_WEB_SERVICE_KEY:}}") String key) {
        this(key, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
    }

    AmapAddressService(String key, HttpClient client) {
        this.key = key.trim();
        this.client = client;
    }

    public String lookup(BigDecimal longitude, BigDecimal latitude) {
        if (longitude == null || latitude == null || longitude.abs().compareTo(BigDecimal.valueOf(180)) > 0
                || latitude.abs().compareTo(BigDecimal.valueOf(90)) > 0) {
            throw new BusinessException("这次打卡没有有效坐标");
        }
        if (key.isBlank()) {
            throw new BusinessException("尚未配置高德 Web 服务 Key，请联系管理员");
        }
        // 打卡坐标为 WGS84，高德逆地理编码需要高德坐标。
        String gps = format(longitude) + "," + format(latitude);
        JSONObject converted = request("assistant/coordinate/convert?coordsys=gps&locations=" + gps);
        String point = converted.getString("locations");
        if (point == null || !point.matches("-?\\d+(?:\\.\\d+)?,-?\\d+(?:\\.\\d+)?")) {
            throw new BusinessException("高德未能转换打卡坐标");
        }
        String[] pair = point.split(",");
        String location = format(new BigDecimal(pair[0])) + "," + format(new BigDecimal(pair[1]));
        JSONObject data = request("geocode/regeo?extensions=base&location=" + location);
        if (data.get("regeocode") instanceof JSONObject result
                && result.get("formatted_address") instanceof String address && !address.isBlank()) {
            return address.trim();
        }
        throw new BusinessException("该位置暂无可用的中文地址");
    }

    private static String format(BigDecimal value) {
        return value.setScale(6, RoundingMode.HALF_UP).toPlainString();
    }

    private JSONObject request(String path) {
        String url = "https://restapi.amap.com/v3/" + path + "&output=json&key="
                + URLEncoder.encode(key, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(5)).GET().build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() == 200) {
                JSONObject data = JSON.parseObject(response.body());
                if (data != null && "1".equals(data.getString("status"))) return data;
                if (data != null && data.getString("infocode") != null && data.getString("infocode").matches("[0-9]{5}")) {
                    throw new BusinessException("高德地址查询失败，错误码 " + data.getString("infocode"));
                }
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (IOException | com.alibaba.fastjson2.JSONException ignored) {
            // 不向客户端或日志传递含密钥、坐标的请求 URL。
        }
        throw new BusinessException("高德地址服务暂不可用，请稍后重试");
    }
}

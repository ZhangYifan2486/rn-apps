package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.dto.SysDictDto;
import com.example.javacustom.entity.SysDict;
import com.example.javacustom.mapper.SysDictMapper;
import com.example.javacustom.service.SysDictService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * 系统字典 Service 实现。
 */
@Service
public class SysDictServiceImpl extends ServiceImpl<SysDictMapper, SysDict> implements SysDictService {

    /** 时间类字典值的标准输出格式 */
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    @Override
    public IPage<SysDict> queryPage(long current, long size, String keyword) {
        LambdaQueryWrapper<SysDict> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(SysDict::getDictKey, kw)
                    .or().like(SysDict::getLabel, kw)
                    .or().like(SysDict::getDictValue, kw));
        }
        wrapper.orderByAsc(SysDict::getId);
        return page(new Page<>(Math.max(current, 1), Math.max(size, 1)), wrapper);
    }

    @Override
    public SysDict findById(Long id) {
        SysDict dict = getById(id);
        if (dict == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "字典项不存在");
        }
        return dict;
    }

    @Override
    public SysDict create(SysDictDto dto) {
        String dictKey = dto.getDictKey().trim();
        long duplicated = count(new LambdaQueryWrapper<SysDict>().eq(SysDict::getDictKey, dictKey));
        if (duplicated > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "字典键已存在：" + dictKey);
        }
        SysDict dict = new SysDict();
        dict.setDictKey(dictKey);
        String valueType = normalizeValueType(dto.getValueType());
        dict.setDictValue(normalizeValue(dictKey, valueType, dto.getDictValue()));
        dict.setValueType(valueType);
        dict.setLabel(dto.getLabel().trim());
        dict.setRemark(dto.getRemark());
        save(dict);
        return dict;
    }

    @Override
    public SysDict update(Long id, SysDictDto dto) {
        SysDict dict = findById(id);
        String dictKey = StringUtils.hasText(dto.getDictKey()) ? dto.getDictKey().trim() : dict.getDictKey();
        if (!dictKey.equals(dict.getDictKey())) {
            long duplicated = count(new LambdaQueryWrapper<SysDict>()
                    .eq(SysDict::getDictKey, dictKey)
                    .ne(SysDict::getId, id));
            if (duplicated > 0) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "字典键已存在：" + dictKey);
            }
        }
        dict.setDictKey(dictKey);
        String valueType = StringUtils.hasText(dto.getValueType())
                ? normalizeValueType(dto.getValueType())
                : normalizeValueType(dict.getValueType());
        dict.setDictValue(normalizeValue(dictKey, valueType, dto.getDictValue()));
        dict.setValueType(valueType);
        if (StringUtils.hasText(dto.getLabel())) {
            dict.setLabel(dto.getLabel().trim());
        }
        if (dto.getRemark() != null) {
            dict.setRemark(dto.getRemark());
        }
        updateById(dict);
        return dict;
    }

    @Override
    public void delete(Long id) {
        findById(id);
        removeById(id);
    }

    @Override
    public LocalTime getWorkStartTime() {
        return getTimeValue(KEY_WORK_START_TIME, LocalTime.of(8, 0));
    }

    @Override
    public LocalTime getWorkEndTime() {
        return getTimeValue(KEY_WORK_END_TIME, LocalTime.of(17, 0));
    }

    /**
     * 读取时间类字典值，缺失或格式非法时使用默认值。
     *
     * @param key          字典键
     * @param defaultValue 默认时间
     * @return 生效时间
     */
    private LocalTime getTimeValue(String key, LocalTime defaultValue) {
        SysDict dict = getOne(new LambdaQueryWrapper<SysDict>().eq(SysDict::getDictKey, key));
        if (dict == null || !StringUtils.hasText(dict.getDictValue())) {
            return defaultValue;
        }
        LocalTime parsed = parseTime(dict.getDictValue());
        return parsed != null ? parsed : defaultValue;
    }

    /**
     * 标准化字典值类型，缺省为 TEXT。
     */
    private String normalizeValueType(String rawType) {
        if (!StringUtils.hasText(rawType)) {
            return TYPE_TEXT;
        }
        String type = rawType.trim().toUpperCase();
        if (!TYPE_TEXT.equals(type) && !TYPE_OBJECT.equals(type) && !TYPE_ARRAY.equals(type)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "无效的字典值类型：" + rawType + "，可选 TEXT / OBJECT / ARRAY");
        }
        return type;
    }

    /**
     * 校验并标准化字典值：
     * <ul>
     *     <li>时间类字典（上班/下班时间）必须为 TEXT 且为 HH:mm 格式并统一补零输出；</li>
     *     <li>ARRAY 类型必须为合法的非空 JSON 数组，元素仅支持文本、数字或布尔值；</li>
     *     <li>OBJECT 类型必须为合法的非空 JSON 对象，字段值可为简单值、数组，或再嵌套一层对象
     *     （嵌套对象内部仅支持简单值）。</li>
     * </ul>
     *
     * @param dictKey   字典键
     * @param valueType 字典值类型（TEXT/OBJECT/ARRAY）
     * @param rawValue  原始值
     * @return 标准化后的值（OBJECT/ARRAY 输出紧凑 JSON 字符串）
     */
    private String normalizeValue(String dictKey, String valueType, String rawValue) {
        String value = rawValue == null ? "" : rawValue.trim();
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "字典值不能为空");
        }
        boolean timeKey = KEY_WORK_START_TIME.equals(dictKey) || KEY_WORK_END_TIME.equals(dictKey);
        if (timeKey && !TYPE_TEXT.equals(valueType)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "时间类字典仅支持文本类型");
        }
        if (TYPE_ARRAY.equals(valueType)) {
            return normalizeArrayValue(value);
        }
        if (TYPE_OBJECT.equals(valueType)) {
            return normalizeObjectValue(value);
        }
        if (!timeKey) {
            return value;
        }
        LocalTime time = parseTime(value);
        if (time == null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "时间字典值格式应为 HH:mm（如 08:00）");
        }
        return time.format(TIME_FORMATTER);
    }

    private String normalizeArrayValue(String value) {
        JSONArray array;
        try {
            array = JSON.parseArray(value);
        } catch (Exception e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "数组字典值需为合法的 JSON 数组，如 [\"A\",\"B\"]");
        }
        if (array == null || array.isEmpty()) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "数组字典值至少包含一项");
        }
        for (Object item : array) {
            if (item instanceof JSONObject || item instanceof JSONArray) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "数组字典元素仅支持文本、数字或布尔值");
            }
        }
        return JSON.toJSONString(array);
    }

    private String normalizeObjectValue(String value) {
        JSONObject object;
        try {
            object = JSON.parseObject(value);
        } catch (Exception e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "对象字典值需为合法的 JSON 对象，如 {\"key\":\"value\"}");
        }
        if (object == null || object.isEmpty()) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "对象字典值至少包含一个字段");
        }
        for (Map.Entry<String, Object> entry : object.entrySet()) {
            Object fieldValue = entry.getValue();
            if (fieldValue instanceof JSONObject nested) {
                for (Object nestedValue : nested.values()) {
                    if (nestedValue instanceof JSONObject || nestedValue instanceof JSONArray) {
                        throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "对象字典最多嵌套一层对象");
                    }
                }
            } else if (fieldValue instanceof JSONArray array) {
                for (Object item : array) {
                    if (item instanceof JSONObject || item instanceof JSONArray) {
                        throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "对象字典的数组字段仅支持简单值");
                    }
                }
            }
        }
        return JSON.toJSONString(object);
    }

    /**
     * 宽松解析时间字符串：支持 08:00、8:00 等写法。
     *
     * @param text 时间文本
     * @return 解析结果，非法时返回 null
     */
    private LocalTime parseTime(String text) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        String value = text.trim();
        try {
            return LocalTime.parse(value);
        } catch (Exception ignored) {
            // 尝试兼容未补零写法（如 8:00）
        }
        try {
            String[] parts = value.split(":");
            if (parts.length >= 2) {
                int hour = Integer.parseInt(parts[0].trim());
                int minute = Integer.parseInt(parts[1].trim());
                return LocalTime.of(hour, minute);
            }
        } catch (Exception ignored) {
            // 解析失败返回 null
        }
        return null;
    }
}

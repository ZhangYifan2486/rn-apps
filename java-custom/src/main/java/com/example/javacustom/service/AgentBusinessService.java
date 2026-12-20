package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.javacustom.controller.ProductController;
import com.example.javacustom.controller.PropertyController;
import com.example.javacustom.controller.TodoController;
import com.example.javacustom.dto.*;
import com.example.javacustom.service.AgentBusinessCatalog.Operation;
import com.example.javacustom.service.AgentPermissions.Scope;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Validator;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.ReflectionUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.*;

import static com.example.javacustom.service.AgentPermissions.Action.*;

@Service
@RequiredArgsConstructor
public class AgentBusinessService {
    private final AgentBusinessCatalog catalog;
    private final Validator validator;
    private final VisitorService visitors;
    private final TodoService todos;
    private final PropertyFundService funds;

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
                    DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY, DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT).build();
    private static final Set<String> HIDDEN = Set.of("password", "openid", "idNumber", "accountNumber", "token");

    public String describe(Scope scope, String filter) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Operation op : catalog.operations()) {
            if (!op.allowed(scope)) continue;
            boolean detailed = filter != null && !filter.isBlank();
            if (detailed && !op.key().equals(filter) && !op.route().equals(filter)
                    && !catalog.group(op.route()).contains(filter) && !catalog.label(op.route()).contains(filter) && !op.title().contains(filter)) continue;
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("title", op.title());
            info.put("action", op.action());
            if (detailed) info.put("parameters", schema(op));
            result.put(op.key(), info);
        }
        return JSON.writeValueAsString(result);
    }

    private Map<String, String> schema(Operation op) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (Parameter p : op.method().getParameters()) {
            if (p.getType() == HttpServletRequest.class) continue;
            if (p.isAnnotationPresent(RequestBody.class)) {
                for (Field f : p.getType().getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers()) || f.getName().equals("openid")) continue;
                    boolean required = f.isAnnotationPresent(NotNull.class) || f.isAnnotationPresent(NotBlank.class)
                            || f.isAnnotationPresent(NotEmpty.class) || p.getType().isRecord();
                    Pattern pattern = f.getAnnotation(Pattern.class);
                    Schema note = f.getAnnotation(Schema.class);
                    String type = f.getType() == List.class ? "Long[]" : f.getType().getSimpleName();
                    fields.put(f.getName(), type + (required ? " 必填" : "")
                            + (pattern == null ? "" : " " + pattern.regexp())
                            + (note == null ? "" : " " + note.description()));
                }
            } else if (!p.getName().equals("openid")) {
                fields.put(p.getName(), p.getType().getSimpleName()
                        + (p.isAnnotationPresent(PathVariable.class) ? " 必填" : ""));
            }
        }
        if (op.action() == READ) {
            fields.putIfAbsent("current", "页码，默认1");
            fields.putIfAbsent("size", "每页1至100，默认20");
        }
        return fields;
    }

    public String query(Scope scope, String operation, String arguments) {
        Operation op = catalog.require(scope, operation, false);
        Map<String, Object> params = parse(arguments);
        long page = number(params, "current", 1, 1_000_000);
        long size = number(params, "size", 20, 100);
        Object data = invoke(op, bind(scope, op, params)).getData();
        Map<String, Object> result = new LinkedHashMap<>();
        if (data instanceof IPage<?> paged) {
            result.put("total", paged.getTotal());
            result.put("items", paged.getRecords());
            result.put("hasMore", paged.getCurrent() < paged.getPages());
        } else if (data instanceof List<?> list) {
            int from = (int) Math.min((page - 1) * size, list.size());
            int end = (int) Math.min(from + size, list.size());
            result.put("total", list.size());
            result.put("items", list.subList(from, end));
            result.put("hasMore", end < list.size());
        } else {
            result.put("item", data);
        }
        if ("inventory.logs".equals(operation)) result.put("limitNote", "底层最多查询最近 500 条流水");
        Map<?, ?> safe = JSON.convertValue(result, LinkedHashMap.class);
        redact(safe);
        String json = JSON.writeValueAsString(safe);
        if (json.length() > 48000) throw invalid("返回数据过长，请缩小每页条数或筛选范围");
        return json;
    }

    private void redact(Object value) {
        if (value instanceof Map<?, ?> map) {
            map.keySet().removeIf(HIDDEN::contains);
            map.values().forEach(this::redact);
        } else if (value instanceof Collection<?> list) {
            list.forEach(this::redact);
        }
    }

    public record Change(String operation, String parameters, String title, String summary) {}

    public Change prepare(Scope scope, String operation, String arguments) {
        Operation op = catalog.require(scope, operation, true);
        Map<String, Object> params = parse(arguments);
        bind(scope, op, params);
        String summary = switch (op.action()) {
            case DELETE -> "请核对目标 ID，删除或停用可能无法恢复。";
            case TRANSACT -> "将按所列方向和金额变更账户余额，请核对账户、金额和收款方。";
            case UPDATE -> "请核对全部字段，表单更新可能清空未填写的可选字段。";
            default -> "确认后将提交给业务系统，结果以执行回执为准。";
        };
        if ("todos".equals(op.route())) summary += " 完结待办可能同步完成关联事务。";
        return new Change(operation, JSON.writeValueAsString(params), op.title(), summary);
    }

    // 仅 AgentPreviewService 在原子领取待执行预览后调用。重新绑定参数、检查权限并执行原业务逻辑。
    String execute(Scope scope, String operation, String arguments, MultipartFile image) throws IOException {
        Operation op = catalog.require(scope, operation, true);
        Map<String, Object> params = parse(arguments);
        if (image != null) {
            String field = imageField(operation);
            if (field == null || image.isEmpty()) throw invalid("当前操作不接受该图片");
            String url = switch (op.controller()) {
                case ProductController c -> c.uploadImage(image).getData();
                case TodoController c -> c.uploadImage(image).getData();
                case PropertyController c -> "icon".equals(field)
                        ? c.uploadIcon(scope.request(), image).getData()
                        : c.uploadReservationImage(scope.request(), image).getData();
                default -> throw invalid("不支持图片上传");
            };
            params.put(field, url);
        }
        ApiResponse<?> response = invoke(op, bind(scope, op, params));
        String message = response.getMessage();
        if (response.getData() != null) {
            Map<?, ?> data = JSON.convertValue(response.getData(), LinkedHashMap.class);
            if (data.get("id") != null) message += "，ID " + data.get("id");
            if (data.get("taskSyncMessage") != null) message += "，" + data.get("taskSyncMessage");
        }
        return message;
    }

    // 图片仅接受用户点击确认时主动选择的文件，不从模型输出或第三方地址下载。
    static String imageField(String operation) {
        return switch (operation) {
            case "products.create", "products.update" -> "mainImage";
            case "todos.create", "todos.update", "property-reservations.createReservation",
                    "property-reservations.updateReservation" -> "imageUrl";
            case "property-assets.createAsset", "property-assets.updateAsset",
                    "property-funds.createFund", "property-funds.updateFund" -> "icon";
            case "property-funds.transactFund" -> "proofImageUrl";
            default -> null;
        };
    }

    private ApiResponse<?> invoke(Operation op, Object[] args) {
        ApiResponse<?> response = (ApiResponse<?>) ReflectionUtils.invokeMethod(op.method(), op.controller(), args);
        if (response == null || !response.isSuccess()) throw invalid("业务接口未成功执行");
        return response;
    }

    private Object[] bind(Scope scope, Operation op, Map<String, Object> params) {
        if (!schema(op).keySet().containsAll(params.keySet())) throw invalid("参数包含未定义字段，请先查看操作参数");
        Map<String, Object> body = new LinkedHashMap<>(params);
        Parameter[] parameters = op.method().getParameters();
        Object[] args = new Object[parameters.length];
        for (int i = 0; i < parameters.length; i++) {
            Parameter p = parameters[i];
            String name = p.getName();
            if (p.getType() == HttpServletRequest.class) {
                args[i] = scope.request();
            } else if (p.isAnnotationPresent(PathVariable.class)) {
                args[i] = number(params, name, 0, Long.MAX_VALUE);
                body.remove(name);
            } else if (p.isAnnotationPresent(RequestParam.class)) {
                if ("current".equals(name)) args[i] = number(params, name, 1, 1_000_000);
                else if ("size".equals(name)) args[i] = number(params, name, 20, 100);
                else args[i] = convert(params.get(name), p.getType());
            } else if (!p.isAnnotationPresent(RequestBody.class)) {
                throw invalid("不支持的接口参数");
            }
        }
        for (int i = 0; i < parameters.length; i++) {
            if (!parameters[i].isAnnotationPresent(RequestBody.class)) continue;
            Class<?> type = parameters[i].getType();
            if (type.isRecord() && Arrays.stream(type.getRecordComponents()).anyMatch(c -> body.get(c.getName()) == null)) {
                throw invalid("缺少必填参数");
            }
            if (body.isEmpty() && parameters[i].getAnnotation(RequestBody.class).required()) throw invalid("请填写业务参数");
            if (type == VisitorDto.class) {
                body.put("openid", visitors.findById(number(params,"id",0,Long.MAX_VALUE)).getOpenid());
            }
            if (op.key().equals("property-funds.updateFund") && !body.containsKey("accountNumber")) {
                body.put("accountNumber", funds.findById(number(params,"id",0,Long.MAX_VALUE)).getAccountNumber());
            }
            Object dto = convert(body, type);
            validator.validate(dto).stream().findFirst().ifPresent(v -> {
                throw invalid(v.getPropertyPath() + " " + v.getMessage());
            });
            args[i] = dto;
        }
        checkRelatedChanges(scope, op, params);
        return args;
    }

    private void checkRelatedChanges(Scope scope, Operation op, Map<String, Object> params) {
        if ("property-categories.updateCategory".equals(op.key())
                && "INACTIVE".equals(params.get("status"))) scope.require("property-categories", DELETE);
        if ("tasks.updateTask".equals(op.key()) && params.get("status") != null) scope.require("tasks", STATUS);
        if ("todos.taskOptions".equals(op.key()) || ("todos".equals(op.route()) && params.get("taskId") != null))
            scope.require("tasks", READ);
        if ("todos".equals(op.route()) && "COMPLETED".equalsIgnoreCase(String.valueOf(params.get("status")).trim())) {
            Object taskId = params.get("taskId");
            if ("todos.updateStatus".equals(op.key())) {
                taskId = todos.findById(number(params, "id", 0, Long.MAX_VALUE), scope.username(), scope.userType()).getTaskId();
            }
            if (taskId != null) scope.require("tasks", STATUS);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parse(String arguments) {
        if (arguments == null || arguments.isBlank()) return Map.of();
        if (arguments.length() > 12000) throw invalid("单次操作参数过长");
        try {
            var tree = JSON.readTree(arguments);
            if (!tree.isObject()) throw invalid("参数必须为 JSON 对象");
            return JSON.convertValue(tree, LinkedHashMap.class);
        } catch (tools.jackson.core.JacksonException e) {
            throw invalid("无法解析参数，请使用无重复字段的 JSON 对象");
        }
    }

    private long number(Map<String, Object> params, String key, long fallback, long max) {
        Object value = params.getOrDefault(key, fallback);
        if (value != null && value.toString().matches("[1-9][0-9]{0,18}")) {
            try {
                long n = Long.parseLong(value.toString());
                if (n <= max) return n;
            } catch (NumberFormatException ignored) { }
        }
        throw invalid(key + " 必须为正整数且不超过 " + max);
    }

    private Object convert(Object value, Class<?> type) {
        try {
            return JSON.convertValue(value, type);
        } catch (IllegalArgumentException | tools.jackson.core.JacksonException e) {
            throw invalid("字段类型或日期格式错误，请查看 " + type.getSimpleName() + " 参数");
        }
    }

    private BusinessException invalid(String message) {
        return new BusinessException(ApiResponse.CODE_BAD_REQUEST, message);
    }
}

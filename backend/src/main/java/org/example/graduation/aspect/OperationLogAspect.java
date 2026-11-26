package org.example.graduation.aspect;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.example.graduation.common.Result;
import org.example.graduation.entity.SysOperationLog;
import org.example.graduation.mapper.SysOperationLogMapper;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    /** 日志中必须脱敏的字段名（统一转小写比较） */
    private static final Set<String> SENSITIVE_FIELDS = Set.of(
            "password", "oldpassword", "newpassword", "confirmpassword",
            "token", "secret", "authorization"
    );

    private final SysOperationLogMapper operationLogMapper;
    private final ObjectMapper objectMapper;

    @Around("@annotation(org.springframework.web.bind.annotation.PostMapping) || " +
            "@annotation(org.springframework.web.bind.annotation.PutMapping) || " +
            "@annotation(org.springframework.web.bind.annotation.DeleteMapping)")
    public Object aroundWriteOperation(ProceedingJoinPoint joinPoint) throws Throwable {
        SysOperationLog opLog = new SysOperationLog();
        opLog.setStatus(1); // 默认成功

        long start = System.currentTimeMillis();
        try {
            // 获取当前用户
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
                opLog.setUsername(auth.getName());
                try {
                    opLog.setUserId(Long.parseLong(auth.getName()));
                } catch (NumberFormatException e) {
                    // principal 可能是用户名而非ID
                }
            }

            // 获取请求信息
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                HttpServletRequest request = attrs.getRequest();
                opLog.setRequestMethod(request.getMethod());
                opLog.setRequestUrl(request.getRequestURI());
                opLog.setRequestIp(getClientIp(request));
            }

            // 记录操作类型
            String methodName = joinPoint.getSignature().getName();
            String className = joinPoint.getSignature().getDeclaringType().getSimpleName();
            opLog.setOperation(className + "." + methodName);

            // 记录参数（跳过请求/响应对象和文件上传，并对密码等敏感字段脱敏）
            Object[] args = joinPoint.getArgs();
            List<Object> loggableArgs = new ArrayList<>();
            if (args != null) {
                for (Object arg : args) {
                    if (arg == null || arg instanceof ServletRequest || arg instanceof ServletResponse) {
                        continue;
                    }
                    loggableArgs.add(arg);
                }
            }
            if (!loggableArgs.isEmpty() && !hasMultipartArg(args)) {
                try {
                    JsonNode node = objectMapper.valueToTree(loggableArgs);
                    maskSensitiveFields(node);
                    opLog.setSummary(objectMapper.writeValueAsString(node));
                } catch (Exception e) {
                    opLog.setSummary("[参数序列化失败]");
                }
            }

            Object result = joinPoint.proceed();
            fillObjectIdentity(opLog, result);
            return result;
        } catch (Throwable e) {
            opLog.setStatus(0);
            opLog.setErrorMsg(e.getMessage());
            throw e;
        } finally {
            fillUsernameIfMissing(opLog);
            try {
                operationLogMapper.insert(opLog);
            } catch (Exception e) {
                log.error("保存操作日志失败", e);
            }
        }
    }

    /**
     * 写入业务对象类型和ID，支持按单据查询操作日志。
     */
    private void fillObjectIdentity(SysOperationLog opLog, Object result) {
        String url = opLog.getRequestUrl();
        if (url == null || url.isBlank()) {
            return;
        }
        String path = url.startsWith("/api/") ? url.substring(5) : url;
        String objectType = objectTypeOf(path);
        if (objectType == null) {
            return;
        }
        opLog.setObjectType(objectType);
        Object objectId = extractObjectId(result);
        if (objectId != null) {
            opLog.setObjectId(String.valueOf(objectId));
        } else {
            opLog.setObjectId(firstNumericSegment(path));
        }
    }

    private String objectTypeOf(String path) {
        if (path.contains("/shipments")) return "SHIPMENT";
        if (path.contains("/arrivals")) return "ARRIVAL";
        if (path.contains("/material-issues")) return "MATERIAL_ISSUE";
        if (path.contains("/after-sales")) return "AFTER_SALES";
        if (path.contains("/finished-inspections")) return "FINISHED_INSPECTION";
        if (path.contains("/finished-batches")) return "FINISHED_BATCH";
        if (path.contains("/release")) return "WORK_ORDER";
        if (path.contains("/progress")) return "PRODUCTION_PROGRESS";
        if (path.contains("/quality-dispositions")) return "QUALITY_DISPOSITION";
        if (path.contains("/status-logs")) return "WORK_ORDER";
        String first = path.split("/")[0];
        return switch (first) {
            case "purchase-orders" -> "PURCHASE_ORDER";
            case "sales-orders" -> "SALES_ORDER";
            case "shipments" -> "SHIPMENT";
            case "arrivals" -> "ARRIVAL";
            case "material-issues" -> "MATERIAL_ISSUE";
            case "after-sales" -> "AFTER_SALES";
            case "work-orders" -> "WORK_ORDER";
            case "production-plans" -> "PRODUCTION_PLAN";
            case "material-batches" -> "MATERIAL_BATCH";
            case "finished-batches" -> "FINISHED_BATCH";
            case "quality-dispositions" -> "QUALITY_DISPOSITION";
            case "inventory" -> "INVENTORY";
            case "suppliers" -> "SUPPLIER";
            case "materials" -> "MATERIAL";
            case "products" -> "PRODUCT";
            case "skus", "product-skus" -> "PRODUCT_SKU";
            case "warehouses" -> "WAREHOUSE";
            case "users" -> "SYS_USER";
            case "roles" -> "SYS_ROLE";
            default -> null;
        };
    }

    private Object extractObjectId(Object result) {
        if (!(result instanceof Result<?> response) || response.getData() == null) {
            return null;
        }
        Object data = response.getData();
        try {
            Map<?, ?> map = objectMapper.convertValue(data, Map.class);
            Object id = map.get("id");
            if (id != null) {
                return id;
            }
            Object recordId = map.get("recordId");
            return recordId != null ? recordId : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private String firstNumericSegment(String path) {
        for (String segment : path.split("/")) {
            if (segment.matches("\\d+")) {
                return segment;
            }
        }
        return null;
    }

    /**
     * 登录接口执行时尚未建立认证上下文，从请求参数中补充尝试登录的用户名。
     */
    private void fillUsernameIfMissing(SysOperationLog opLog) {
        if (opLog.getUsername() != null && !opLog.getUsername().isBlank()) {
            return;
        }
        String summary = opLog.getSummary();
        if (summary == null || summary.isBlank()) {
            return;
        }
        try {
            JsonNode node = objectMapper.readTree(summary);
            if (node.isArray() && !node.isEmpty() && node.get(0).hasNonNull("username")) {
                opLog.setUsername(node.get(0).get("username").asText());
            }
        } catch (Exception ignored) {
            // 历史摘要或非 JSON 内容，保持原样
        }
    }

    /**
     * 递归遍历 JSON，将密码、令牌等敏感字段替换为 ***，避免明文写入操作日志。
     */
    private void maskSensitiveFields(JsonNode node) {
        if (node == null) {
            return;
        }
        if (node.isArray()) {
            node.forEach(this::maskSensitiveFields);
            return;
        }
        if (node.isObject()) {
            ObjectNode objectNode = (ObjectNode) node;
            List<String> sensitiveKeys = new ArrayList<>();
            Iterator<Map.Entry<String, JsonNode>> fields = objectNode.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                if (SENSITIVE_FIELDS.contains(field.getKey().toLowerCase())) {
                    sensitiveKeys.add(field.getKey());
                } else {
                    maskSensitiveFields(field.getValue());
                }
            }
            sensitiveKeys.forEach(key -> objectNode.put(key, "***"));
        }
    }

    private boolean hasMultipartArg(Object[] args) {
        for (Object arg : args) {
            if (arg != null && arg.getClass().getName().contains("MultipartFile")) {
                return true;
            }
        }
        return false;
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return ip != null && ip.contains(",") ? ip.split(",")[0].trim() : ip;
    }
}
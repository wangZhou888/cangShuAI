package com.cangshu.framework.aspectj;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.utils.DateUtils;
import com.cangshu.common.utils.IpUtils;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.ServletUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.framework.manager.AsyncManager;
import com.cangshu.framework.manager.factory.AsyncFactory;
import com.cangshu.system.domain.SysOperLog;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.StringNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * 操作日志切面：拦截 @Log 注解方法，异步落库。
 */
@Slf4j
@Aspect
@Component
public class LogAspect {

    private static final int MAX_LENGTH = 2000;
    private static final String MASK = "******";
    private static final Set<String> SENSITIVE_FIELDS = Set.of(
            "password", "passwd", "pwd", "oldpassword", "newpassword", "confirmpassword",
            "apikey", "keyvalue", "secret", "clientsecret", "accesstoken", "refreshtoken",
            "token", "captcha", "captchacode", "verifycode", "authorization", "credential", "privatekey"
    );

    private final ThreadLocal<Long> startTime = new ThreadLocal<>();

    @Pointcut("@annotation(com.cangshu.common.annotation.Log)")
    public void logPointcut() {
    }

    @Before("logPointcut()")
    public void doBefore() {
        startTime.set(System.currentTimeMillis());
    }

    @AfterReturning(pointcut = "logPointcut()", returning = "jsonResult")
    public void doAfterReturning(JoinPoint joinPoint, Object jsonResult) {
        handleLog(joinPoint, null, jsonResult);
    }

    @AfterThrowing(value = "logPointcut()", throwing = "e")
    public void doAfterThrowing(JoinPoint joinPoint, Exception e) {
        handleLog(joinPoint, e, null);
    }

    private void handleLog(JoinPoint joinPoint, Exception e, Object jsonResult) {
        try {
            Log controllerLog = annotationLog(joinPoint);
            if (controllerLog == null) {
                return;
            }
            SysOperLog operLog = new SysOperLog();
            operLog.setStatus(e == null ? 0 : 1);
            operLog.setErrorMsg(e == null ? null : StringUtils.substring(e.getMessage(), 0, MAX_LENGTH));
            operLog.setTitle(controllerLog.title());
            operLog.setBusinessType(controllerLog.businessType().getCode());
            operLog.setOperatorType(controllerLog.operatorType().getCode());

            LoginUser loginUser = currentLoginUser();
            if (loginUser != null) {
                operLog.setOperName(loginUser.getUsername());
                if (loginUser.getUser() != null) {
                    operLog.setDeptName(loginUser.getUser().getDeptName());
                }
            }
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            operLog.setMethod(signature.getDeclaringTypeName() + "." + signature.getName() + "()");

            HttpServletRequest request = ServletUtils.getRequest();
            if (request != null) {
                operLog.setOperUrl(StringUtils.substring(request.getRequestURI(), 0, 255));
                operLog.setOperIp(IpUtils.getIpAddr(request));
                operLog.setRequestMethod(request.getMethod());
                operLog.setOperLocation(operLocation(operLog.getOperIp()));
                if (controllerLog.isSaveRequestData()) {
                    setRequestValue(joinPoint, signature, operLog, controllerLog.excludeParamNames());
                }
            }
            if (controllerLog.isSaveResponseData() && jsonResult != null) {
                JsonNode result = maskJson(JsonUtils.getMapper().valueToTree(jsonResult));
                operLog.setJsonResult(StringUtils.substring(JsonUtils.toJsonString(result), 0, MAX_LENGTH));
            }
            operLog.setOperTime(DateUtils.now());
            Long start = startTime.get();
            if (start != null) {
                operLog.setCostTime(System.currentTimeMillis() - start);
            }
            AsyncManager.me().execute(AsyncFactory.recordOper(operLog));
        } catch (Exception ex) {
            log.error("记录操作日志异常", ex);
        } finally {
            startTime.remove();
        }
    }

    private void setRequestValue(JoinPoint joinPoint, MethodSignature signature, SysOperLog operLog, String[] excludeParamNames) {
        String value = requestParams(joinPoint, signature, excludeParamNames);
        operLog.setOperParam(StringUtils.substring(value, 0, MAX_LENGTH));
    }

    /** 优先取 Query/Form 参数，否则序列化方法参数（过滤请求响应与文件对象） */
    private String requestParams(JoinPoint joinPoint, MethodSignature signature, String[] excludeParamNames) {
        HttpServletRequest request = ServletUtils.getRequest();
        Map<String, String[]> parameterMap = request.getParameterMap();
        if (!parameterMap.isEmpty()) {
            Map<String, Object> params = new LinkedHashMap<>(parameterMap.size());
            parameterMap.forEach((key, values) -> {
                if (!excluded(key, excludeParamNames)) {
                    params.put(key, sensitive(key) ? MASK : String.join(",", values));
                }
            });
            return JsonUtils.toJsonString(params);
        }
        Object[] args = joinPoint.getArgs();
        if (args == null || args.length == 0) {
            return "";
        }
        String[] parameterNames = signature.getParameterNames();
        Map<String, Object> params = new LinkedHashMap<>(args.length);
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            if (filterObject(arg)) {
                continue;
            }
            String name = parameterNames != null && i < parameterNames.length ? parameterNames[i] : ("arg" + i);
            if (excluded(name, excludeParamNames)) {
                continue;
            }
            params.put(name, sensitive(name) ? MASK : maskJson(JsonUtils.getMapper().valueToTree(arg)));
        }
        return JsonUtils.toJsonString(params);
    }

    private boolean excluded(String name, String[] excludeParamNames) {
        if (excludeParamNames == null || excludeParamNames.length == 0) {
            return false;
        }
        for (String exclude : excludeParamNames) {
            if (exclude.equals(name) || name.endsWith("." + exclude)) {
                return true;
            }
        }
        return false;
    }

    private JsonNode maskJson(JsonNode node) {
        if (node.isObject()) {
            ObjectNode object = (ObjectNode) node;
            List<String> names = new ArrayList<>(object.propertyNames());
            for (String name : names) {
                object.set(name, sensitive(name) ? StringNode.valueOf(MASK) : maskJson(object.get(name)));
            }
        } else if (node.isArray()) {
            ArrayNode array = (ArrayNode) node;
            for (int i = 0; i < array.size(); i++) {
                array.set(i, maskJson(array.get(i)));
            }
        }
        return node;
    }

    private boolean sensitive(String name) {
        String normalized = name.substring(name.lastIndexOf('.') + 1)
                .replace("_", "")
                .replace("-", "")
                .toLowerCase(Locale.ROOT);
        return SENSITIVE_FIELDS.contains(normalized);
    }

    private boolean filterObject(Object arg) {
        return arg instanceof MultipartFile
                || arg instanceof HttpServletRequest
                || arg instanceof HttpServletResponse
                || arg instanceof org.springframework.validation.BindingResult;
    }

    private Log annotationLog(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        return signature.getMethod().getAnnotation(Log.class);
    }

    private LoginUser currentLoginUser() {
        try {
            return SecurityUtils.getLoginUser();
        } catch (Exception e) {
            return null;
        }
    }

    private String operLocation(String ip) {
        if (StringUtils.isBlank(ip)) {
            return "";
        }
        return IpUtils.internalIp(ip) ? "内网IP" : "外网IP";
    }
}
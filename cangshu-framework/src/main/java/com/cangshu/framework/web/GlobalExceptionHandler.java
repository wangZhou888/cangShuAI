package com.cangshu.framework.web;

import com.cangshu.common.core.domain.R;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.StringUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 全局异常处理器：统一转换为 R 结构响应。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 业务异常 */
    @ExceptionHandler(ServiceException.class)
    public Object handleServiceException(ServiceException e, HttpServletRequest request) {
        log.info("请求地址'{}'，业务异常'{}'", request.getRequestURI(), e.getMessage());
        // 业务提示面向用户，SSE 端点以其原文下发，普通端点返回 JSON
        return respond(request, R.fail(e.resolveCode(), e.getMessage()), null);
    }

    /**
     * 客户端提前断开（SSE/异步请求常见：用户关页、切会话、abort）：属正常现象，
     * 响应已不可写，仅降级为 debug 日志，不写响应体、不刷 ERROR。
     */
    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleAsyncRequestNotUsable(AsyncRequestNotUsableException e, HttpServletRequest request) {
        log.debug("请求地址'{}'，客户端已断开，忽略后续写回：{}", request.getRequestURI(), e.getMessage());
    }

    /** 权限不足 */
    @ExceptionHandler(AccessDeniedException.class)
    public R<Void> handleAccessDeniedException(AccessDeniedException e, HttpServletRequest request) {
        log.info("请求地址'{}'，权限校验失败'{}'", request.getRequestURI(), e.getMessage());
        return R.fail(R.FORBIDDEN, "没有权限，请联系管理员授权");
    }

    /** 认证异常（用户名密码错误等） */
    @ExceptionHandler(AuthenticationException.class)
    public R<Void> handleAuthenticationException(AuthenticationException e, HttpServletRequest request) {
        log.info("请求地址'{}'，认证失败'{}'", request.getRequestURI(), e.getMessage());
        return R.fail(R.UNAUTHORIZED, StringUtils.isBlank(e.getMessage()) ? "认证失败" : e.getMessage());
    }

    /** 请求方式不支持 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public R<Void> handleHttpRequestMethodNotSupported(HttpRequestMethodNotSupportedException e,
                                                       HttpServletRequest request) {
        log.info("请求地址'{}'，不支持'{}'请求", request.getRequestURI(), e.getMethod());
        return R.fail("不支持的请求方式：" + e.getMethod());
    }

    /** 参数校验失败（@Valid @RequestBody） */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Object handleMethodArgumentNotValid(MethodArgumentNotValidException e, HttpServletRequest request) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .findFirst()
                .orElse("参数校验失败");
        return respond(request, R.fail(message), null);
    }

    /** 参数校验失败（表单绑定） */
    @ExceptionHandler(BindException.class)
    public R<Void> handleBindException(BindException e) {
        String message = e.getAllErrors().stream()
                .map(error -> error.getDefaultMessage())
                .findFirst()
                .orElse("参数绑定失败");
        return R.fail(message);
    }

    /** 参数校验失败（@Validated 方法参数） */
    @ExceptionHandler(ConstraintViolationException.class)
    public R<Void> handleConstraintViolation(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .findFirst()
                .orElse("参数校验失败");
        return R.fail(message);
    }

    /** 缺少请求参数 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public R<Void> handleMissingParameter(MissingServletRequestParameterException e) {
        return R.fail("缺少必要参数：" + e.getParameterName());
    }

    /** 参数类型不匹配 */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public R<Void> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return R.fail("参数类型错误：" + e.getName());
    }

    /** 静态资源不存在 */
    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public R<Void> handleNoResourceFound(NoResourceFoundException e) {
        return R.fail(HttpStatus.NOT_FOUND.value(), "资源不存在：" + e.getResourcePath());
    }

    /** 兜底异常：内部根因（SQL/网络/序列化等技术细节）只进日志，前端统一展示友好提示 */
    @ExceptionHandler(Exception.class)
    public Object handleException(Exception e, HttpServletRequest request) {
        log.error("请求地址'{}'，系统异常", request.getRequestURI(), e);
        // SSE 端点不能暴露技术错误/超时文案，统一以软性友好提示下发
        return respond(request, R.fail("系统异常，请稍后操作"), "抱歉，当前服务繁忙，请稍后重试～");
    }

    /**
     * 统一响应：普通请求返回 R（JSON）；若请求 Accept 为 text/event-stream（SSE 端点），
     * 则改为以 event-stream 帧下发，避免 JSON 与 Accept 无法协商而抛 HttpMediaTypeNotAcceptableException。
     * sseSoftMessage 非空时优先用它作为 SSE 帧的展示文案（用于隐藏技术错误）。
     */
    private Object respond(HttpServletRequest request, R<Void> result, String sseSoftMessage) {
        String accept = request.getHeader("Accept");
        if (accept != null && accept.contains(MediaType.TEXT_EVENT_STREAM_VALUE)) {
            Map<String, Object> frame = new LinkedHashMap<>();
            frame.put("delta", StringUtils.isNotBlank(sseSoftMessage) ? sseSoftMessage : result.msg());
            frame.put("done", false);
            String body = "data:" + JsonUtils.toJsonString(frame) + "\n\n";
            return ResponseEntity.ok().contentType(MediaType.TEXT_EVENT_STREAM).body(body);
        }
        return result;
    }
}
package com.shenglang.liu.testdrive.adapter.web;

import com.shenglang.liu.testdrive.app.ApplicationException;
import com.shenglang.liu.testdrive.client.dto.ApiDtos.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.dao.*;
import java.util.*;

@RestControllerAdvice
public class GlobalExceptionHandler {
    /** 把预期业务拒绝转换为稳定HTTP状态和错误码。 */
    @ExceptionHandler(ApplicationException.class)
    ResponseEntity<ErrorResponse> business(ApplicationException e, HttpServletRequest r) {
        int status =
                switch (e.code()) {
                    case "RESOURCE_NOT_FOUND" -> 404;
                    case "UNAUTHENTICATED" -> 401;
                    case "FORBIDDEN" -> 403;
                    case "VALIDATION_ERROR", "NOTICE_REQUIRED" -> 400;
                    default -> 409;
                };
        return error(status, e.code(), e.getMessage(), r, Map.of());
    }

    /** 合并字段校验失败信息，不回显用户提交的敏感值。 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> validation(
            MethodArgumentNotValidException e, HttpServletRequest r) {
        Map<String, String> fields = new LinkedHashMap<>();
        e.getBindingResult()
                .getFieldErrors()
                .forEach(f -> fields.putIfAbsent(f.getField(), f.getDefaultMessage()));
        return error(400, "VALIDATION_ERROR", "请检查输入内容", r, fields);
    }

    /** 处理无法解析的请求体、缺失请求头和参数类型错误。 */
    @ExceptionHandler({
        org.springframework.http.converter.HttpMessageNotReadableException.class,
        org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
        org.springframework.web.bind.MissingRequestHeaderException.class,
        IllegalArgumentException.class
    })
    ResponseEntity<ErrorResponse> badRequest(Exception e, HttpServletRequest r) {
        return error(400, "VALIDATION_ERROR", "请求格式或参数无效", r, Map.of());
    }

    /** 统一资源不存在响应，避免泄漏资源所属账户或门店。 */
    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ErrorResponse> missing(Exception e, HttpServletRequest r) {
        return error(404, "RESOURCE_NOT_FOUND", "资源不存在或无权访问", r, Map.of());
    }

    /** 锁等待或查询超时返回503，允许客户端沿用原请求号重试。 */
    @ExceptionHandler({CannotAcquireLockException.class, QueryTimeoutException.class})
    ResponseEntity<ErrorResponse> busy(Exception e, HttpServletRequest r) {
        return error(503, "SERVICE_BUSY", "服务繁忙，请稍后用原请求号重试", r, Map.of());
    }

    /** 唯一约束冲突返回可读的资源冲突，不暴露SQL。 */
    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<ErrorResponse> duplicate(Exception e, HttpServletRequest r) {
        return error(409, "RESOURCE_CONFLICT", "资源已存在，请刷新后重试", r, Map.of());
    }

    /** 未知异常仅记录请求号与异常类型，响应中不暴露内部细节。 */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorResponse> internal(Exception e, HttpServletRequest r) {
        System.getLogger(getClass().getName())
                .log(
                        System.Logger.Level.ERROR,
                        "requestId={0}, type={1}",
                        r.getAttribute("requestId"),
                        e.getClass().getName());
        return error(500, "INTERNAL_ERROR", "服务暂时不可用，请提供请求号联系维护人员", r, Map.of());
    }

    /** 组装带请求号的统一错误响应。 */
    private ResponseEntity<ErrorResponse> error(
            int status,
            String code,
            String message,
            HttpServletRequest r,
            Map<String, String> fields) {
        return ResponseEntity.status(status)
                .body(
                        new ErrorResponse(
                                code, message, (String) r.getAttribute("requestId"), fields));
    }
}

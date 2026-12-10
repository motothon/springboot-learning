package com.motothon.learning.controller;

import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

import com.motothon.learning.dto.PracticeLogRequest;
import com.motothon.learning.dto.PracticeLogResponse;
import com.motothon.learning.service.PracticeLogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.exc.MismatchedInputException;

@RestController
public class PracticeLogController {

    private final PracticeLogService practiceLogs;

    public PracticeLogController(PracticeLogService practiceLogs) {
        this.practiceLogs = practiceLogs;
    }

    @PostMapping("/api/practice-logs")
    public ResponseEntity<PracticeLogResponse> create(@Valid @RequestBody PracticeLogRequest request) {
        PracticeLogResponse saved = practiceLogs.create(request);
        URI location = URI.create("/api/practice-logs/" + saved.id());
        return ResponseEntity.created(location).body(saved);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> invalid(MethodArgumentNotValidException ex, HttpServletRequest request) {
        StringJoiner message = new StringJoiner(" ");
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            message.add(error.getField() + ": " + error.getDefaultMessage());
        }
        return error(message.toString(), request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> unreadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        return error(unreadableMessage(ex), request);
    }

    private static String unreadableMessage(HttpMessageNotReadableException ex) {
        Throwable cause = ex.getMostSpecificCause();
        String reason = reasonFor(cause);
        if (!(cause instanceof JacksonException jackson)) {
            return reason;
        }
        String field = null;
        for (JacksonException.Reference reference : jackson.getPath()) {
            if (reference.getPropertyName() != null) {
                field = reference.getPropertyName();
            }
        }
        if (field == null) {
            return reason;
        }
        return field + ": " + reason;
    }

    private static String reasonFor(Throwable cause) {
        if (!(cause instanceof MismatchedInputException mismatch)) {
            return "形が不正です";
        }
        JsonToken token = mismatch.getCurrentToken();
        if (token == JsonToken.START_OBJECT || token == JsonToken.START_ARRAY) {
            return "形が不正です";
        }
        Class<?> target = mismatch.getTargetType();
        if (target == Boolean.class || target == boolean.class) {
            return "真偽値ではありません";
        }
        if (isNumber(target)) {
            return "数値ではありません";
        }
        return "形が不正です";
    }

    private static boolean isNumber(Class<?> target) {
        return target == Integer.class || target == int.class
                || target == Long.class || target == long.class
                || target == Short.class || target == short.class
                || target == Byte.class || target == byte.class
                || target == Double.class || target == double.class
                || target == Float.class || target == float.class;
    }

    private static ResponseEntity<Map<String, Object>> error(String message, HttpServletRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", 400);
        body.put("error", "Bad Request");
        body.put("message", message);
        body.put("path", request.getRequestURI());
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON).body(body);
    }
}

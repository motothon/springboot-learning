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
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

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
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", 400);
        body.put("error", "Bad Request");
        body.put("message", message.toString());
        body.put("path", request.getRequestURI());
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON).body(body);
    }
}

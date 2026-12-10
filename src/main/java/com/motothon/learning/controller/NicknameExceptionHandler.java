package com.motothon.learning.controller;

import java.net.URI;
import java.util.StringJoiner;

import com.motothon.learning.exception.NicknameTakenException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = NicknameController.class)
public class NicknameExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> invalid(MethodArgumentNotValidException ex, HttpServletRequest request) {
        StringJoiner detail = new StringJoiner(" ");
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            detail.add(error.getField() + ": " + error.getDefaultMessage());
        }
        return problem(HttpStatus.BAD_REQUEST, "/problems/invalid-nickname", "入力が不正です", detail.toString(), request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> unreadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "/problems/invalid-nickname", "入力が不正です", "JSON の形が不正です", request);
    }

    @ExceptionHandler(NicknameTakenException.class)
    public ResponseEntity<ProblemDetail> taken(NicknameTakenException ex, HttpServletRequest request) {
        return problem(HttpStatus.CONFLICT, "/problems/nickname-taken", "名前が使われています",
                ex.name() + " は既に使われています", request);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> missing(ResponseStatusException ex, HttpServletRequest request) {
        String detail = ex.getReason() == null ? "id がありません" : ex.getReason();
        if (ex.getStatusCode().value() != HttpStatus.NOT_FOUND.value()) {
            return problem(HttpStatus.valueOf(ex.getStatusCode().value()), "/problems/invalid-nickname", "入力が不正です",
                    detail, request);
        }
        return problem(HttpStatus.NOT_FOUND, "/problems/nickname-not-found", "見つかりません", detail, request);
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String type, String title, String detail,
            HttpServletRequest request) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setType(URI.create(type));
        body.setTitle(title);
        body.setInstance(URI.create(request.getRequestURI()));
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(body);
    }
}

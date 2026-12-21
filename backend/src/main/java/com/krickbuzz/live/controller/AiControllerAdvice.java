package com.krickbuzz.live.controller;

import com.krickbuzz.live.ai.GeminiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = AskController.class)
public class AiControllerAdvice {
    @ExceptionHandler(GeminiException.class)
    public ProblemDetail gemini(GeminiException exception) {
        return ProblemDetail.forStatusAndDetail(exception.configured() ? HttpStatus.BAD_GATEWAY : HttpStatus.SERVICE_UNAVAILABLE,
                exception.getMessage());
    }
}

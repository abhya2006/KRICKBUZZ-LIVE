package com.krickbuzz.live.controller;

import com.krickbuzz.live.service.MatchNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = {MatchController.class, DeliveryController.class, PredictionController.class, ChatController.class, AskController.class, CommentaryController.class})
public class MatchExceptionHandler {
    @ExceptionHandler(MatchNotFoundException.class)
    public ProblemDetail notFound(MatchNotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }
}

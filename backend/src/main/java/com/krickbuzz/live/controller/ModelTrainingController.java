package com.krickbuzz.live.controller;

import com.krickbuzz.live.prediction.ModelTrainingService;
import com.krickbuzz.live.prediction.TrainingDataException;
import com.krickbuzz.live.prediction.WinProbabilityService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin/ml")
public class ModelTrainingController {
    private final ModelTrainingService training;
    private final WinProbabilityService model;
    public ModelTrainingController(ModelTrainingService training, WinProbabilityService model) {
        this.training = training; this.model = model;
    }

    @PostMapping("/training-data")
    public TrainingResponse upload(
            @RequestHeader(value = "X-Training-Token", required = false) String token,
            @RequestPart("file") MultipartFile file) {
        var imported = training.replace(token, file);
        model.invalidateTrainingCache();
        var estimate = model.estimate("demo");
        return new TrainingResponse(imported.trainingMatches(), imported.snapshots(),
                estimate.validationBrier(), estimate.trainingSource());
    }

    public record TrainingResponse(int trainingMatches, int snapshots, Double validationBrier, String source) {}

    @RestControllerAdvice(assignableTypes = ModelTrainingController.class)
    public static class Errors {
        @ExceptionHandler(TrainingDataException.class)
        public ProblemDetail training(TrainingDataException error) {
            var result = ProblemDetail.forStatusAndDetail(HttpStatus.valueOf(error.status()), error.getMessage());
            result.setTitle("Model training request failed");
            return result;
        }
    }
}

package com.tradewise.userservice.exceptions;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;


@RestControllerAdvice
@Slf4j
public class ApiExceptionHandler {

      @ExceptionHandler(ResponseStatusException.class)
      public ResponseEntity<ApiErrorResponse> handleResponseStatus(ResponseStatusException exception) {
            HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
            return ResponseEntity.status(status).body(error(status,
                    exception.getReason() == null ? status.getReasonPhrase() : exception.getReason()));
      }



      @ExceptionHandler(MethodArgumentNotValidException.class)
      public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException exception) {
            String message = exception.getBindingResult().getAllErrors().stream()
                    .findFirst()
                    .map(ObjectError::getDefaultMessage)
                    .orElse("Request validation failed");
            return ResponseEntity.badRequest().body(error(HttpStatus.BAD_REQUEST, message));
      }


      @ExceptionHandler({MissingRequestHeaderException.class,
              MissingServletRequestParameterException.class,
              HttpMessageNotReadableException.class})
      public ResponseEntity<ApiErrorResponse> handleBadRequest(Exception exception) {
            return ResponseEntity.badRequest().body(error(HttpStatus.BAD_REQUEST,
                    "Request is missing required data or has an invalid format"));
      }


      private ApiErrorResponse error(HttpStatus status, String message) {
            return ApiErrorResponse.builder()
                    .timestamp(java.time.LocalDateTime.now())
                    .status(status.value())
                    .error(status.getReasonPhrase())
                    .message(message)
                    .build();
      }




}

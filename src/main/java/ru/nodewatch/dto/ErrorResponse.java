package ru.nodewatch.dto;



public record ErrorResponse(String code, String message, String requestId) { }

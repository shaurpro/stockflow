package com.stockflow.dto;

/** Every error handled by the API has this same JSON shape. */
public record ApiError(int status, String error, String message) {
}

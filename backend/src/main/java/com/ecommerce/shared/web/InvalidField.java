package com.ecommerce.shared.web;

/**
 * One invalid input in a 400 response: the field (or parameter) name and a message
 * the frontend can show next to it. The rejected value is never echoed back.
 */
public record InvalidField(String field, String message) {
}

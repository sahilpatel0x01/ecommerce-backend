package com.sahil.ecommerce.entity;

/**
 * Lifecycle states an order moves through.
 */
public enum OrderStatus {
    PENDING,
    PAID,
    SHIPPED,
    DELIVERED,
    CANCELLED
}

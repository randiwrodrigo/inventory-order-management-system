package com.inventory.inventory_management.exception;

public class DuplicateOrderItemException extends RuntimeException {
    public DuplicateOrderItemException(Long productId) {
        super("Product appears more than once in the order. Product ID: " + productId);
    }
}

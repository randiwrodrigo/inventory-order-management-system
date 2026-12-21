package com.inventory.inventory_management.exception;

public class ProductInUseException extends RuntimeException {
    public ProductInUseException(Long id) {
        super("Cannot delete product because it is part of existing orders. Product ID: " + id);
    }
}

package com.inventory.inventory_management.exception;

public class CustomerInUseException extends RuntimeException {
    public CustomerInUseException(Long id) {
        super("Cannot delete customer because they have existing orders. Customer ID: " + id);
    }
}

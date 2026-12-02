package com.inventory.inventory_management.exception;

public class InvalidSortFieldException extends RuntimeException {
    public InvalidSortFieldException(String field) {
        super("Cannot sort by field: " + field);
    }
}

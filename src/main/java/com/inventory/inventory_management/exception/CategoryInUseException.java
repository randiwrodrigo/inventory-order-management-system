package com.inventory.inventory_management.exception;

public class CategoryInUseException extends RuntimeException {
    public CategoryInUseException(Long id) {
        super("Cannot delete category because products are using it. Category ID: " + id);
    }
}

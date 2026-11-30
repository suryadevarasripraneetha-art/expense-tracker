package com.expensetracker.category.dto;

import com.expensetracker.category.Category;

/** {@code isDefault = true}: shared category that can't be edited or deleted. */
public record CategoryResponse(Long id, String name, String color, boolean isDefault) {

    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getColor(), category.isDefault());
    }
}

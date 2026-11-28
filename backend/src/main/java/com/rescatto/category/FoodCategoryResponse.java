package com.rescatto.category;

/** Categoría pública. No expone el factor de kg: es un detalle del cálculo de impacto. */
public record FoodCategoryResponse(Short id, String code, String name) {

    public static FoodCategoryResponse from(FoodCategory category) {
        return new FoodCategoryResponse(category.getId(), category.getCode(), category.getName());
    }
}

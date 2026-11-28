package com.rescatto.category;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/** Categoría de alimento. {@code kgPerUnit} es un supuesto documentado, no una medición. */
@Getter
@Setter
@Entity
@Table(name = "food_category")
public class FoodCategory {

    @Id
    private Short id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(name = "kg_per_unit", nullable = false)
    private BigDecimal kgPerUnit;
}

package com.rescatto.category;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Catálogo público de categorías (para filtros y formularios). */
@RestController
@RequestMapping("/api/public/categories")
@RequiredArgsConstructor
public class FoodCategoryController {

    private final FoodCategoryRepository categoryRepository;

    @GetMapping
    public List<FoodCategoryResponse> list() {
        return categoryRepository.findAllByOrderByIdAsc().stream().map(FoodCategoryResponse::from).toList();
    }
}

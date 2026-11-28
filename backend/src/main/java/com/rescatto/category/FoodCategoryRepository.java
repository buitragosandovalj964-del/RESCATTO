package com.rescatto.category;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FoodCategoryRepository extends JpaRepository<FoodCategory, Short> {

    List<FoodCategory> findAllByOrderByIdAsc();
}

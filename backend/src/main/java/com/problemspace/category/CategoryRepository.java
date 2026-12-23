package com.problemspace.category;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data writes the implementation, including the query implied by the method name. */
public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByOrderByIdAsc();
}

package com.example.auction.lot;

import com.example.auction.lot.domain.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findByParentIdIsNull();

    @Query(value = """
            WITH RECURSIVE subcategories AS (
                SELECT * FROM categories WHERE id = :id
                UNION ALL
                SELECT c.* FROM categories c
                JOIN subcategories s ON c.parent_id = s.id
            )
            SELECT * FROM subcategories
            """, nativeQuery = true)
    List<Category> findAllDescendants(@Param("id") Long id);

    @Query(value = """
            WITH RECURSIVE path AS (
                SELECT * FROM categories WHERE id = :id
                UNION ALL
                SELECT c.* FROM categories c
                JOIN path p ON c.id = p.parent_id
            )
            SELECT * FROM path ORDER BY id
            """, nativeQuery = true)
    List<Category> findCategoryPath(@Param("id") Long id);
}

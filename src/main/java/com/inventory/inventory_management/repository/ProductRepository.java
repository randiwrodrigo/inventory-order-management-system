package com.inventory.inventory_management.repository;

import com.inventory.inventory_management.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {
    boolean existsBySku(String sku);

    boolean existsByCategory_Id(Long id);

    // A null categoryId matches every category; an empty name matches every product
    @Query("""
            select p from Product p
            where (:categoryId is null or p.category.id = :categoryId)
              and lower(p.name) like lower(concat('%', :name, '%'))
            """)
    Page<Product> search(@Param("categoryId") Long categoryId,
                         @Param("name") String name,
                         Pageable pageable);
}

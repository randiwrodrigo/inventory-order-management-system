package com.inventory.inventory_management.repository;

import com.inventory.inventory_management.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {
    boolean existsBySku(String sku);

    boolean existsByCategory_Id(Long id);

    // Atomic in the database, so concurrent adjustments cannot oversell stock.
    // Returns 0 when the product does not exist or the stock would go below zero.
    @Modifying(clearAutomatically = true)
    @Query("""
            update Product p
            set p.quantity = p.quantity + :adjustment
            where p.id = :id and p.quantity + :adjustment >= 0
            """)
    int adjustStock(@Param("id") Long id, @Param("adjustment") int adjustment);

    Page<Product> findByQuantityLessThanEqual(int threshold, Pageable pageable);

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

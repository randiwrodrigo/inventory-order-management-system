package com.inventory.inventory_management.repository;

import com.inventory.inventory_management.entity.Order;
import com.inventory.inventory_management.entity.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    boolean existsByCustomer_Id(Long customerId);

    // A null customerId or status matches everything
    @EntityGraph(attributePaths = "customer")
    @Query("""
            select o from Order o
            where (:customerId is null or o.customer.id = :customerId)
              and (:status is null or o.status = :status)
            """)
    Page<Order> search(@Param("customerId") Long customerId,
                       @Param("status") OrderStatus status,
                       Pageable pageable);

    // Locks the row so two status changes on the same order cannot run at once
    // (for example two cancellations that would both put the stock back)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);
}

package com.stockflow.order;

import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, UUID> {

    @Query("select o from CustomerOrder o where (:status is null or o.status = :status)")
    Page<CustomerOrder> findAllByStatus(@Param("status") OrderStatus status, Pageable pageable);

    @Query("""
            select new com.stockflow.order.OrderStatusPeriodAggregate(
                o.status, count(distinct o.id), sum(item.quantity * item.unitPrice))
            from CustomerOrder o
            left join o.items item
            where o.createdAt >= :start and o.createdAt < :end
            group by o.status
            """)
    List<OrderStatusPeriodAggregate> summarizeByCreatedAt(
            @Param("start") Instant start,
            @Param("end") Instant end);

    @Query("select distinct o from CustomerOrder o left join fetch o.items where o.id = :id")
    Optional<CustomerOrder> findDetailedById(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.id = :id")
    Optional<CustomerOrder> findByIdForUpdate(@Param("id") UUID id);
}

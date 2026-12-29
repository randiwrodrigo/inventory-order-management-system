package com.inventory.inventory_management.service;

import com.inventory.inventory_management.dto.OrderItemRequest;
import com.inventory.inventory_management.dto.OrderRequest;
import com.inventory.inventory_management.dto.OrderResponse;
import com.inventory.inventory_management.dto.PageResponse;
import com.inventory.inventory_management.entity.Customer;
import com.inventory.inventory_management.entity.Order;
import com.inventory.inventory_management.entity.OrderItem;
import com.inventory.inventory_management.entity.OrderStatus;
import com.inventory.inventory_management.entity.Product;
import com.inventory.inventory_management.exception.DuplicateOrderItemException;
import com.inventory.inventory_management.exception.InsufficientStockException;
import com.inventory.inventory_management.exception.InvalidOrderStatusException;
import com.inventory.inventory_management.exception.InvalidSortFieldException;
import com.inventory.inventory_management.exception.OrderNotFoundException;
import com.inventory.inventory_management.exception.ProductNotFoundException;
import com.inventory.inventory_management.repository.OrderRepository;
import com.inventory.inventory_management.repository.ProductRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class OrderService {

    private static final Set<String> SORTABLE_FIELDS =
            Set.of("id", "createdAt", "totalAmount", "status");

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final CustomerService customerService;

    public OrderService(OrderRepository orderRepository,
                        ProductRepository productRepository,
                        CustomerService customerService) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.customerService = customerService;
    }

    // Everything runs in one transaction: if any item is short on stock,
    // the exception rolls back the stock already taken for earlier items.
    @Transactional
    public OrderResponse placeOrder(OrderRequest request) {

        Customer customer = customerService.findCustomer(request.customerId());

        Set<Long> productIds = new HashSet<>();
        for (OrderItemRequest item : request.items()) {
            if (!productIds.add(item.productId())) {
                throw new DuplicateOrderItemException(item.productId());
            }
        }

        // Take stock in product id order so concurrent orders cannot deadlock each other
        List<OrderItemRequest> sortedItems = request.items().stream()
                .sorted(Comparator.comparing(OrderItemRequest::productId))
                .toList();

        Order order = new Order();
        order.setCustomer(customer);

        BigDecimal total = BigDecimal.ZERO;

        for (OrderItemRequest item : sortedItems) {

            Product product = productRepository.findById(item.productId())
                    .orElseThrow(() -> new ProductNotFoundException(item.productId()));

            // Atomic stock reduction: updates nothing if stock would go below zero
            if (productRepository.adjustStock(product.getId(), -item.quantity()) == 0) {
                throw new InsufficientStockException(product.getId());
            }

            OrderItem orderItem = new OrderItem();
            orderItem.setProduct(product);
            orderItem.setQuantity(item.quantity());
            orderItem.setUnitPrice(product.getPrice());
            order.addItem(orderItem);

            total = total.add(product.getPrice().multiply(BigDecimal.valueOf(item.quantity())));
        }

        order.setTotalAmount(total);

        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse updateStatus(Long id, OrderStatus newStatus) {

        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new OrderNotFoundException(id));

        OrderStatus currentStatus = order.getStatus();

        if (!currentStatus.canChangeTo(newStatus)) {
            throw new InvalidOrderStatusException(currentStatus, newStatus);
        }

        if (newStatus == OrderStatus.CANCELLED) {

            // Read the items first: adjustStock clears the persistence context
            List<OrderItem> items = List.copyOf(order.getItems());

            for (OrderItem item : items) {
                productRepository.adjustStock(item.getProduct().getId(), item.getQuantity());
            }

            // The order is detached after the stock updates, so load it again before changing it
            order = findOrder(id);
        }

        order.setStatus(newStatus);

        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> getOrders(Long customerId, OrderStatus status, Pageable pageable) {

        // Reject unknown sort fields before they reach the query
        pageable.getSort().forEach(order -> {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new InvalidSortFieldException(order.getProperty());
            }
        });

        // Report an unknown customer instead of returning an empty list
        if (customerId != null) {
            customerService.findCustomer(customerId);
        }

        return PageResponse.from(
                orderRepository.search(customerId, status, pageable)
                        .map(OrderResponse::from)
        );
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id) {
        return OrderResponse.from(findOrder(id));
    }

    private Order findOrder(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }
}

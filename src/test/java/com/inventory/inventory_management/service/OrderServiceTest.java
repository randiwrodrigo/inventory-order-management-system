package com.inventory.inventory_management.service;

import com.inventory.inventory_management.dto.OrderItemRequest;
import com.inventory.inventory_management.dto.OrderRequest;
import com.inventory.inventory_management.dto.OrderResponse;
import com.inventory.inventory_management.entity.Customer;
import com.inventory.inventory_management.entity.Order;
import com.inventory.inventory_management.entity.OrderItem;
import com.inventory.inventory_management.entity.OrderStatus;
import com.inventory.inventory_management.entity.Product;
import com.inventory.inventory_management.exception.CustomerNotFoundException;
import com.inventory.inventory_management.exception.DuplicateOrderItemException;
import com.inventory.inventory_management.exception.InsufficientStockException;
import com.inventory.inventory_management.exception.InvalidOrderStatusException;
import com.inventory.inventory_management.exception.OrderNotFoundException;
import com.inventory.inventory_management.exception.ProductNotFoundException;
import com.inventory.inventory_management.repository.OrderRepository;
import com.inventory.inventory_management.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CustomerService customerService;

    @InjectMocks
    private OrderService orderService;

    // ---------- placeOrder ----------

    @Test
    void placeOrder_reducesStockCopiesPricesAndCalculatesTotal() {
        Customer customer = customer(1L, "Alice");
        Product a = product(1L, "A", "10.50");
        Product b = product(2L, "B", "2.25");

        when(customerService.findCustomer(1L)).thenReturn(customer);
        when(productRepository.findById(1L)).thenReturn(Optional.of(a));
        when(productRepository.findById(2L)).thenReturn(Optional.of(b));
        when(productRepository.adjustStock(1L, -2)).thenReturn(1);
        when(productRepository.adjustStock(2L, -1)).thenReturn(1);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        // Items are sent with product 2 first on purpose
        OrderResponse response = orderService.placeOrder(new OrderRequest(1L, List.of(
                new OrderItemRequest(2L, 1),
                new OrderItemRequest(1L, 2))));

        assertThat(response.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.customerId()).isEqualTo(1L);
        assertThat(response.totalAmount()).isEqualByComparingTo("23.25");
        assertThat(response.items()).hasSize(2);
        assertThat(response.items().get(0).productId()).isEqualTo(1L);
        assertThat(response.items().get(0).unitPrice()).isEqualByComparingTo("10.50");
        assertThat(response.items().get(0).lineTotal()).isEqualByComparingTo("21.00");
        assertThat(response.items().get(1).lineTotal()).isEqualByComparingTo("2.25");
    }

    @Test
    void placeOrder_takesStockInProductIdOrder() {
        when(customerService.findCustomer(1L)).thenReturn(customer(1L, "Alice"));
        when(productRepository.findById(1L)).thenReturn(Optional.of(product(1L, "A", "1.00")));
        when(productRepository.findById(2L)).thenReturn(Optional.of(product(2L, "B", "1.00")));
        when(productRepository.adjustStock(anyLong(), anyInt())).thenReturn(1);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        orderService.placeOrder(new OrderRequest(1L, List.of(
                new OrderItemRequest(2L, 1),
                new OrderItemRequest(1L, 1))));

        InOrder inOrder = inOrder(productRepository);
        inOrder.verify(productRepository).adjustStock(1L, -1);
        inOrder.verify(productRepository).adjustStock(2L, -1);
    }

    @Test
    void placeOrder_notEnoughStock_throwsAndSavesNothing() {
        when(customerService.findCustomer(1L)).thenReturn(customer(1L, "Alice"));
        when(productRepository.findById(1L)).thenReturn(Optional.of(product(1L, "A", "10.00")));
        // The atomic update changes no rows when stock would go below zero
        when(productRepository.adjustStock(1L, -5)).thenReturn(0);

        assertThrows(InsufficientStockException.class, () ->
                orderService.placeOrder(new OrderRequest(1L, List.of(new OrderItemRequest(1L, 5)))));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void placeOrder_sameProductTwice_isRejectedBeforeTouchingStock() {
        when(customerService.findCustomer(1L)).thenReturn(customer(1L, "Alice"));

        assertThrows(DuplicateOrderItemException.class, () ->
                orderService.placeOrder(new OrderRequest(1L, List.of(
                        new OrderItemRequest(1L, 1),
                        new OrderItemRequest(1L, 2)))));

        verifyNoInteractions(productRepository, orderRepository);
    }

    @Test
    void placeOrder_unknownCustomer_throws() {
        when(customerService.findCustomer(9L)).thenThrow(new CustomerNotFoundException(9L));

        assertThrows(CustomerNotFoundException.class, () ->
                orderService.placeOrder(new OrderRequest(9L, List.of(new OrderItemRequest(1L, 1)))));

        verifyNoInteractions(productRepository, orderRepository);
    }

    @Test
    void placeOrder_unknownProduct_throws() {
        when(customerService.findCustomer(1L)).thenReturn(customer(1L, "Alice"));
        when(productRepository.findById(7L)).thenReturn(Optional.empty());

        assertThrows(ProductNotFoundException.class, () ->
                orderService.placeOrder(new OrderRequest(1L, List.of(new OrderItemRequest(7L, 1)))));

        verify(productRepository, never()).adjustStock(anyLong(), anyInt());
        verify(orderRepository, never()).save(any());
    }

    // ---------- updateStatus ----------

    @Test
    void updateStatus_validStep_changesStatusWithoutTouchingStock() {
        Order order = order(5L, OrderStatus.PENDING);
        when(orderRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(order));

        OrderResponse response = orderService.updateStatus(5L, OrderStatus.CONFIRMED);

        assertThat(response.status()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        verifyNoInteractions(productRepository);
    }

    @Test
    void updateStatus_skippingAStep_throwsAndKeepsStatus() {
        Order order = order(5L, OrderStatus.PENDING);
        when(orderRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(order));

        assertThrows(InvalidOrderStatusException.class, () ->
                orderService.updateStatus(5L, OrderStatus.SHIPPED));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        verifyNoInteractions(productRepository);
    }

    @Test
    void updateStatus_cancel_putsStockBackForEveryItem() {
        Order order = order(5L, OrderStatus.CONFIRMED);
        addItem(order, product(1L, "A", "10.00"), 4);
        addItem(order, product(2L, "B", "2.00"), 3);

        when(orderRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(order));
        // The service loads the order again after the stock updates
        when(orderRepository.findById(5L)).thenReturn(Optional.of(order));
        when(productRepository.adjustStock(1L, 4)).thenReturn(1);
        when(productRepository.adjustStock(2L, 3)).thenReturn(1);

        OrderResponse response = orderService.updateStatus(5L, OrderStatus.CANCELLED);

        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(productRepository).adjustStock(1L, 4);
        verify(productRepository).adjustStock(2L, 3);
    }

    @Test
    void updateStatus_cancelAfterShipping_throwsAndKeepsStock() {
        Order order = order(5L, OrderStatus.SHIPPED);
        addItem(order, product(1L, "A", "10.00"), 4);
        when(orderRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(order));

        assertThrows(InvalidOrderStatusException.class, () ->
                orderService.updateStatus(5L, OrderStatus.CANCELLED));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.SHIPPED);
        verifyNoInteractions(productRepository);
    }

    @Test
    void updateStatus_unknownOrder_throws() {
        when(orderRepository.findByIdForUpdate(9L)).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () ->
                orderService.updateStatus(9L, OrderStatus.CONFIRMED));
    }

    // ---------- helpers ----------

    private Customer customer(Long id, String name) {
        Customer customer = new Customer();
        customer.setId(id);
        customer.setName(name);
        return customer;
    }

    private Product product(Long id, String name, String price) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setSku(name + "-SKU");
        product.setPrice(new BigDecimal(price));
        return product;
    }

    private Order order(Long id, OrderStatus status) {
        Order order = new Order();
        order.setId(id);
        order.setCustomer(customer(1L, "Alice"));
        order.setStatus(status);
        return order;
    }

    private void addItem(Order order, Product product, int quantity) {
        OrderItem item = new OrderItem();
        item.setProduct(product);
        item.setQuantity(quantity);
        item.setUnitPrice(product.getPrice());
        order.addItem(item);
    }
}

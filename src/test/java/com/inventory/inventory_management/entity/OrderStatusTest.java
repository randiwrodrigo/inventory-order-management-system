package com.inventory.inventory_management.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static com.inventory.inventory_management.entity.OrderStatus.CANCELLED;
import static com.inventory.inventory_management.entity.OrderStatus.CONFIRMED;
import static com.inventory.inventory_management.entity.OrderStatus.DELIVERED;
import static com.inventory.inventory_management.entity.OrderStatus.PENDING;
import static com.inventory.inventory_management.entity.OrderStatus.SHIPPED;
import static org.assertj.core.api.Assertions.assertThat;

class OrderStatusTest {

    // The rules written out as a table, independent of how canChangeTo is implemented
    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            PENDING, EnumSet.of(CONFIRMED, CANCELLED),
            CONFIRMED, EnumSet.of(SHIPPED, CANCELLED),
            SHIPPED, EnumSet.of(DELIVERED),
            DELIVERED, EnumSet.noneOf(OrderStatus.class),
            CANCELLED, EnumSet.noneOf(OrderStatus.class)
    );

    // Every from/to combination: 5 x 5 = 25 cases
    static Stream<Arguments> allPairs() {
        return Stream.of(OrderStatus.values())
                .flatMap(from -> Stream.of(OrderStatus.values())
                        .map(to -> Arguments.of(from, to)));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("allPairs")
    void canChangeTo_matchesTheAllowedTable(OrderStatus from, OrderStatus to) {
        assertThat(from.canChangeTo(to)).isEqualTo(ALLOWED.get(from).contains(to));
    }

    @Test
    void anOrderCanNeverStayInTheSameStatus() {
        for (OrderStatus status : OrderStatus.values()) {
            assertThat(status.canChangeTo(status)).isFalse();
        }
    }

    @Test
    void cancellingIsOnlyAllowedBeforeShipping() {
        assertThat(PENDING.canChangeTo(CANCELLED)).isTrue();
        assertThat(CONFIRMED.canChangeTo(CANCELLED)).isTrue();
        assertThat(SHIPPED.canChangeTo(CANCELLED)).isFalse();
        assertThat(DELIVERED.canChangeTo(CANCELLED)).isFalse();
    }
}

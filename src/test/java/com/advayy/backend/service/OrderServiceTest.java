package com.advayy.backend.service;

import com.advayy.backend.dto.request.OrderRequest;
import com.advayy.backend.model.Address;
import com.advayy.backend.model.Order;
import com.advayy.backend.model.OrderItem;
import com.advayy.backend.model.OrderStatus;
import com.advayy.backend.model.PaymentMethod;
import com.advayy.backend.model.PaymentStatus;
import com.advayy.backend.model.Product;
import com.advayy.backend.model.Store;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private StoreService storeService;

    @Mock
    private DeliveryService deliveryService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private SocketIOService socketIOService;

    @InjectMocks
    private OrderService orderService;

    @Test
    void placesPickupOrderWithoutDeliveryFeeOrAddress() {
        Store store = store();
        Product product = product();
        when(storeService.getStoreById("store-1")).thenReturn(store);
        when(productRepository.findById("product-1")).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Order order = orderService.placeOrder(request(true), "user-1");

        assertTrue(order.isSelfPickup());
        assertEquals(0.0, order.getDeliveryFee());
        assertEquals(200.0, order.getTotal());
        assertNull(order.getDeliveryAddress());
        assertTrue(order.getPickupCode() != null && order.getPickupCode().matches("\\d{4}"));
        assertNull(order.getDeliveryCode());
        assertEquals(12.9716, order.getStoreLatitude());
        assertEquals(77.5946, order.getStoreLongitude());
        assertEquals(4, product.getStock());
        verify(deliveryService, never()).createDeliveryRequest(any());
    }

    @Test
    void placesDeliveryOrderWithAddressAndStandardFee() {
        Store store = store();
        Product product = product();
        OrderRequest request = request(false);
        request.setDeliveryAddress(Address.builder()
                .line1("1 Main Street")
                .city("Bengaluru")
                .state("Karnataka")
                .pincode("560001")
                .build());
        when(storeService.getStoreById("store-1")).thenReturn(store);
        when(productRepository.findById("product-1")).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Order order = orderService.placeOrder(request, "user-1");

        assertFalse(order.isSelfPickup());
        assertNull(order.getPickupCode());
        assertTrue(order.getDeliveryCode() != null && order.getDeliveryCode().matches("\\d{4}"));
        assertEquals(30.0, order.getDeliveryFee());
        assertEquals(230.0, order.getTotal());
        assertEquals("1 Main Street", order.getDeliveryAddress().getLine1());
    }

    @Test
    void pickupOrderDoesNotCreateDeliveryRequestWhenReady() {
        Order order = Order.builder()
                .id("order-1")
                .storeId("store-1")
                .userId("user-1")
                .status(OrderStatus.PLACED)
                .selfPickup(true)
                .build();
        when(orderRepository.findById("order-1")).thenReturn(Optional.of(order));
        when(storeService.getStoreById("store-1")).thenReturn(store());
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Order updated = orderService.updateOrderStatus(
                "order-1",
                OrderStatus.READY_FOR_PICKUP,
                "manager-1",
                "STORE_MANAGER"
        );

        assertEquals(OrderStatus.READY_FOR_PICKUP, updated.getStatus());
        assertTrue(updated.isSelfPickup());
        verify(deliveryService, never()).createDeliveryRequest(any());
    }

    @Test
    void rejectsDeliveryOrderWithoutCompleteAddress() {
        when(storeService.getStoreById("store-1")).thenReturn(store());

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> orderService.placeOrder(request(false), "user-1")
        );

        assertEquals(
                "A complete delivery address is required for delivery orders.",
                error.getMessage()
        );
        verify(productRepository, never()).findById(any());
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void rejectsDeliveryPartnerUpdatesForPickupOrders() {
        Order order = Order.builder()
                .id("order-1")
                .storeId("store-1")
                .selfPickup(true)
                .build();
        when(orderRepository.findById("order-1")).thenReturn(Optional.of(order));
        when(storeService.getStoreById("store-1")).thenReturn(store());

        assertThrows(
                SecurityException.class,
                () -> orderService.updateOrderStatus(
                        "order-1",
                        OrderStatus.OUT_FOR_DELIVERY,
                        "partner-1",
                        "DELIVERY_PARTNER"
                )
        );

        verify(orderRepository, never()).save(any(Order.class));
        verify(deliveryService, never()).createDeliveryRequest(any());
    }

    @Test
    void loadsOrdersAcrossAllStoresOwnedByManager() {
        Store first = store();
        Store second = Store.builder().id("store-2").name("Bakery").managerId("manager-1").build();
        Order expected = Order.builder().id("ord-1").storeId("store-2").build();
        when(storeService.getStoresByManagerId("manager-1")).thenReturn(List.of(first, second));
        when(orderRepository.findByStoreIdInOrderByCreatedAtDesc(List.of("store-1", "store-2")))
                .thenReturn(List.of(expected));

        List<Order> result = orderService.getOrdersForManager("manager-1", null);

        assertEquals(1, result.size());
        assertEquals("ord-1", result.get(0).getId());
    }

    @Test
    void rejectsWrongPickupCodeWhenCompletingSelfPickupOrder() {
        Order order = Order.builder()
                .id("order-1")
                .storeId("store-1")
                .selfPickup(true)
                .pickupCode("4321")
                .status(OrderStatus.READY_FOR_PICKUP)
                .build();
        when(orderRepository.findById("order-1")).thenReturn(Optional.of(order));
        when(storeService.getStoreById("store-1")).thenReturn(store());

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> orderService.updateOrderStatus(
                        "order-1",
                        OrderStatus.DELIVERED,
                        "manager-1",
                        "STORE_MANAGER",
                        "9999"
                )
        );

        assertEquals("Invalid self-pickup verification code.", error.getMessage());
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void customerCancelRestoresProductStockAndMarksPrepaidOrderRefunded() {
        OrderItem item = OrderItem.builder().productId("product-1").quantity(2).build();
        Order order = Order.builder()
                .id("order-1")
                .storeId("store-1")
                .userId("user-1")
                .status(OrderStatus.PLACED)
                .paymentMethod(PaymentMethod.UPI)
                .paymentStatus(PaymentStatus.PAID)
                .items(List.of(item))
                .build();
        Product product = Product.builder()
                .id("product-1")
                .storeId("store-1")
                .stock(0)
                .isAvailable(false)
                .build();
        when(orderRepository.findById("order-1")).thenReturn(Optional.of(order));
        when(storeService.getStoreById("store-1")).thenReturn(store());
        when(productRepository.findById("product-1")).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order cancelled = orderService.updateOrderStatus(
                "order-1",
                OrderStatus.CANCELLED,
                "user-1",
                "USER"
        );

        assertEquals(OrderStatus.CANCELLED, cancelled.getStatus());
        assertEquals(PaymentStatus.REFUNDED, cancelled.getPaymentStatus());
        assertEquals("user-1", cancelled.getCancelledBy());
        assertEquals(2, product.getStock());
        assertTrue(product.getIsAvailable());
    }

    @Test
    void rejectsCustomerCancellationAfterOrderIsPacked() {
        Order order = Order.builder()
                .id("order-1")
                .storeId("store-1")
                .userId("user-1")
                .status(OrderStatus.PACKED)
                .build();
        when(orderRepository.findById("order-1")).thenReturn(Optional.of(order));
        when(storeService.getStoreById("store-1")).thenReturn(store());

        assertThrows(
                IllegalStateException.class,
                () -> orderService.updateOrderStatus(
                        "order-1",
                        OrderStatus.CANCELLED,
                        "user-1",
                        "USER"
                )
        );
    }

    private OrderRequest request(boolean selfPickup) {
        OrderRequest request = new OrderRequest();
        request.setStoreId("store-1");
        request.setSelfPickup(selfPickup);
        OrderRequest.OrderItemRequest item = new OrderRequest.OrderItemRequest();
        item.setProductId("product-1");
        item.setQuantity(1);
        request.setItems(List.of(item));
        return request;
    }

    private Store store() {
        return Store.builder()
                .id("store-1")
                .name("Market")
                .managerId("manager-1")
                .location(new GeoJsonPoint(77.5946, 12.9716))
                .build();
    }

    private Product product() {
        return Product.builder()
                .id("product-1")
                .storeId("store-1")
                .name("Apples")
                .price(200.0)
                .stock(5)
                .isAvailable(true)
                .build();
    }
}

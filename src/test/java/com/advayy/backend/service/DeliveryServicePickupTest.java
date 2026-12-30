package com.advayy.backend.service;

import com.advayy.backend.model.DeliveryRequest;
import com.advayy.backend.model.DeliveryStatus;
import com.advayy.backend.model.NotificationType;
import com.advayy.backend.model.Order;
import com.advayy.backend.model.OrderStatus;
import com.advayy.backend.model.Store;
import com.advayy.backend.model.User;
import com.advayy.backend.repository.DeliveryRequestRepository;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeliveryServicePickupTest {

    @Mock
    private DeliveryRequestRepository deliveryRequestRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private StoreService storeService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private SocketIOService socketIOService;

    @InjectMocks
    private DeliveryService deliveryService;

    @Test
    void refusesToCreateDeliveryRequestForPickupOrder() {
        Order order = Order.builder()
                .id("order-1")
                .selfPickup(true)
                .build();

        assertThrows(
                IllegalStateException.class,
                () -> deliveryService.createDeliveryRequest(order)
        );

        verifyNoInteractions(
                deliveryRequestRepository,
                orderRepository,
                userRepository,
                storeService,
                notificationService,
                socketIOService
        );
    }

    @Test
    void refusesStatusChangesForPickupOrderEvenIfARequestExists() {
        DeliveryRequest request = DeliveryRequest.builder()
                .id("delivery-1")
                .orderId("order-1")
                .deliveryPartnerId("partner-1")
                .status(DeliveryStatus.ACCEPTED)
                .build();
        Order order = Order.builder()
                .id("order-1")
                .selfPickup(true)
                .build();
        when(deliveryRequestRepository.findById("delivery-1"))
                .thenReturn(Optional.of(request));
        when(orderRepository.findById("order-1")).thenReturn(Optional.of(order));

        assertThrows(
                IllegalStateException.class,
                () -> deliveryService.updateDeliveryStatus(
                        "delivery-1",
                        DeliveryStatus.IN_TRANSIT,
                        "partner-1"
                )
        );

        verify(deliveryRequestRepository, never()).save(any(DeliveryRequest.class));
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void filtersOutRejectedRequestsForSameDriverOnly() {
        DeliveryRequest skipped = DeliveryRequest.builder()
                .id("d1")
                .status(DeliveryStatus.PENDING)
                .rejectedDriverIds(List.of("driver-1"))
                .build();
        DeliveryRequest open = DeliveryRequest.builder()
                .id("d2")
                .status(DeliveryStatus.PENDING)
                .build();
        when(deliveryRequestRepository.findByStatus(DeliveryStatus.PENDING))
                .thenReturn(List.of(skipped, open));

        List<DeliveryRequest> forDriver1 = deliveryService.getPendingRequests("driver-1");
        List<DeliveryRequest> forDriver2 = deliveryService.getPendingRequests("driver-2");

        assertEquals(1, forDriver1.size());
        assertEquals("d2", forDriver1.get(0).getId());
        assertEquals(2, forDriver2.size());
    }

    @Test
    void keepsReadyForPickupOnAcceptAndAdvancesOrderToOutForDeliveryOnPickup() {
        DeliveryRequest request = DeliveryRequest.builder()
                .id("d1")
                .orderId("order-1")
                .storeId("store-1")
                .status(DeliveryStatus.PENDING)
                .build();
        Order order = Order.builder()
                .id("order-1")
                .storeId("store-1")
                .userId("user-1")
                .status(OrderStatus.READY_FOR_PICKUP)
                .selfPickup(false)
                .build();
        User driver = User.builder().id("driver-1").name("Vikram").build();
        Store store = Store.builder().id("store-1").managerId("manager-1").build();

        when(deliveryRequestRepository.findById("d1")).thenReturn(Optional.of(request));
        when(userRepository.findById("driver-1")).thenReturn(Optional.of(driver));
        when(orderRepository.findById("order-1")).thenReturn(Optional.of(order));
        when(storeService.getStoreById("store-1")).thenReturn(store);
        when(deliveryRequestRepository.save(any(DeliveryRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        DeliveryRequest accepted = deliveryService.acceptDelivery("d1", "driver-1");
        assertEquals(OrderStatus.READY_FOR_PICKUP, order.getStatus());
        assertEquals("Vikram", accepted.getDeliveryPartnerName());
        assertEquals("Vikram", order.getDeliveryPartnerName());
        assertTrue("driver-1".equals(order.getDeliveryPartnerId()));

        deliveryService.updateDeliveryStatus("d1", DeliveryStatus.PICKED_UP, "driver-1");
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, order.getStatus());

        order.setDeliveryCode("5678");
        assertThrows(
                IllegalArgumentException.class,
                () -> deliveryService.updateDeliveryStatus("d1", DeliveryStatus.DELIVERED, "driver-1", "9999")
        );
        deliveryService.updateDeliveryStatus("d1", DeliveryStatus.DELIVERED, "driver-1", "5678");
        assertEquals(OrderStatus.DELIVERED, order.getStatus());
    }

    @Test
    void routesArrivalAndGateAlertsToStoreManagerAndCustomer() {
        DeliveryRequest request = DeliveryRequest.builder()
                .id("d1")
                .orderId("order-1")
                .storeId("store-1")
                .deliveryPartnerId("driver-1")
                .deliveryPartnerName("Vikram")
                .status(DeliveryStatus.ACCEPTED)
                .build();
        Order order = Order.builder()
                .id("order-1")
                .storeId("store-1")
                .userId("user-1")
                .build();
        Store store = Store.builder()
                .id("store-1")
                .name("Fresh Mart")
                .managerId("manager-1")
                .build();
        when(deliveryRequestRepository.findById("d1")).thenReturn(Optional.of(request));
        when(orderRepository.findById("order-1")).thenReturn(Optional.of(order));
        when(storeService.getStoreById("store-1")).thenReturn(store);

        deliveryService.sendDeliveryAlert("d1", "ARRIVED_AT_STORE", "driver-1");
        verify(notificationService).sendNotification(
                eq("manager-1"),
                eq(NotificationType.DELIVERY_ALERT),
                eq("Partner at Store"),
                any(),
                any()
        );

        deliveryService.sendDeliveryAlert("d1", "AT_CUSTOMER_GATE", "driver-1");
        verify(notificationService).sendNotification(
                eq("user-1"),
                eq(NotificationType.DELIVERY_ALERT),
                eq("Partner at Your Gate"),
                any(),
                any()
        );
    }

    @Test
    void filtersDeliveryHistoryByDeliveredStatusAndWindowDays() {
        Instant now = Instant.now();
        DeliveryRequest todayTrip = DeliveryRequest.builder()
                .id("d1")
                .deliveryPartnerId("driver-1")
                .status(DeliveryStatus.DELIVERED)
                .estimatedEarning(50.0)
                .estimatedDistance(3.0)
                .deliveredAt(now.minus(2, ChronoUnit.HOURS))
                .build();
        DeliveryRequest weekTrip = DeliveryRequest.builder()
                .id("d2")
                .deliveryPartnerId("driver-1")
                .status(DeliveryStatus.DELIVERED)
                .estimatedEarning(75.0)
                .estimatedDistance(4.5)
                .deliveredAt(now.minus(4, ChronoUnit.DAYS))
                .build();
        DeliveryRequest activeTrip = DeliveryRequest.builder()
                .id("d3")
                .deliveryPartnerId("driver-1")
                .status(DeliveryStatus.IN_TRANSIT)
                .build();

        when(deliveryRequestRepository.findByDeliveryPartnerIdOrderByAssignedAtDesc("driver-1"))
                .thenReturn(List.of(todayTrip, activeTrip, weekTrip));

        List<DeliveryRequest> todayOnly = deliveryService.getDeliveryHistory("driver-1", 1);
        List<DeliveryRequest> sevenDays = deliveryService.getDeliveryHistory("driver-1", 7);

        assertEquals(1, todayOnly.size());
        assertEquals("d1", todayOnly.get(0).getId());
        assertEquals(2, sevenDays.size());
    }

    @Test
    void updatesLiveDriverCoordinatesOnDeliveryAndSyncedOrder() {
        DeliveryRequest request = DeliveryRequest.builder()
                .id("d1")
                .orderId("order-1")
                .deliveryPartnerId("driver-1")
                .status(DeliveryStatus.IN_TRANSIT)
                .build();
        Order order = Order.builder()
                .id("order-1")
                .storeId("store-1")
                .userId("user-1")
                .build();

        when(deliveryRequestRepository.findById("d1")).thenReturn(Optional.of(request));
        when(orderRepository.findById("order-1")).thenReturn(Optional.of(order));
        when(deliveryRequestRepository.save(any(DeliveryRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        DeliveryRequest updated = deliveryService.updateDeliveryLocation("d1", 12.9716, 77.5946, "driver-1");

        assertEquals(12.9716, updated.getDriverLatitude());
        assertEquals(77.5946, updated.getDriverLongitude());
        assertEquals(12.9716, order.getDriverLatitude());
        assertEquals(77.5946, order.getDriverLongitude());
        verify(socketIOService).broadcastLocationUpdate("order-1", 12.9716, 77.5946);

        assertThrows(
                IllegalArgumentException.class,
                () -> deliveryService.updateDeliveryLocation("d1", 120.0, 77.5946, "driver-1")
        );
    }
}

package com.advayy.backend.service;

import com.advayy.backend.model.Order;
import com.advayy.backend.model.DeliveryRequest;
import com.advayy.backend.model.DeliveryStatus;
import com.advayy.backend.repository.DeliveryRequestRepository;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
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
}

package com.advayy.backend.service;

import com.advayy.backend.dto.request.CreateRiderBookingRequest;
import com.advayy.backend.model.Address;
import com.advayy.backend.model.PaymentMethod;
import com.advayy.backend.model.RiderBooking;
import com.advayy.backend.model.RiderBookingStatus;
import com.advayy.backend.model.Store;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.repository.RiderBookingRepository;
import com.advayy.backend.repository.StoreRepository;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiderBookingServiceTest {

    @Mock
    private RiderBookingRepository riderBookingRepository;

    @Mock
    private StoreRepository storeRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private SocketIOService socketIOService;

    @InjectMocks
    private RiderBookingService riderBookingService;

    @Test
    void booksHourlyShiftAtFixed200InrPerHourAndBroadcastsToPartners() {
        User manager = User.builder().id("mgr-1").name("Ramesh").phone("+919876543211").role(UserRole.STORE_MANAGER).build();
        Store store = Store.builder()
                .id("store-1")
                .managerId("mgr-1")
                .name("Advayy Daily Mart")
                .address(Address.builder().city("Bengaluru").build())
                .build();
        when(storeRepository.findById("store-1")).thenReturn(Optional.of(store));
        when(userRepository.findAll()).thenReturn(List.of());
        when(riderBookingRepository.save(any(RiderBooking.class))).thenAnswer(inv -> {
            RiderBooking b = inv.getArgument(0);
            b.setId("rb-1");
            return b;
        });

        CreateRiderBookingRequest request = new CreateRiderBookingRequest();
        request.setStoreId("store-1");
        request.setDurationHours(2);
        request.setEstimatedBulkOrders(12);
        request.setVehiclePreference("BIKE");
        request.setPaymentMethod(PaymentMethod.UPI);
        request.setShiftNotes("Evening apartment bulk delivery");

        RiderBooking created = riderBookingService.createBooking(request, manager);

        assertTrue(created.getBookingCode().startsWith("RB-"));
        assertEquals(200.0, created.getHourlyRate());
        assertEquals(400.0, created.getTotalPrice());
        assertEquals(12, created.getEstimatedBulkOrders());
        assertEquals(RiderBookingStatus.REQUESTED, created.getStatus());
        verify(socketIOService).broadcastNewDeliveryRequest(
                "rb-1",
                "Advayy Daily Mart (2h Bulk Shift)",
                0.0,
                400.0
        );
    }

    @Test
    void rejectsDoubleBookedDriverAndAllowsCheckInPinAndExtension() {
        User driver = User.builder().id("drv-1").name("Suresh").phone("+919876543212").role(UserRole.DELIVERY_PARTNER).build();
        User manager = User.builder().id("mgr-1").name("Ramesh").role(UserRole.STORE_MANAGER).build();
        Instant now = Instant.now();

        RiderBooking requested = RiderBooking.builder()
                .id("rb-new")
                .bookingCode("RB-222333")
                .storeId("store-1")
                .storeName("Daily Mart")
                .managerId("mgr-1")
                .durationHours(1)
                .hourlyRate(200.0)
                .totalPrice(200.0)
                .status(RiderBookingStatus.REQUESTED)
                .scheduledStartAt(now)
                .scheduledEndAt(now.plus(1, ChronoUnit.HOURS))
                .build();

        RiderBooking overlapping = RiderBooking.builder()
                .id("rb-busy")
                .status(RiderBookingStatus.ACTIVE)
                .scheduledStartAt(now.minus(10, ChronoUnit.MINUTES))
                .scheduledEndAt(now.plus(50, ChronoUnit.MINUTES))
                .build();

        when(riderBookingRepository.findById("rb-new")).thenReturn(Optional.of(requested));
        when(riderBookingRepository.findByDeliveryPartnerIdAndStatusIn(any(), any()))
                .thenReturn(List.of(overlapping));

        assertThrows(IllegalStateException.class, () -> riderBookingService.acceptBooking("rb-new", driver));

        when(riderBookingRepository.findByDeliveryPartnerIdAndStatusIn(any(), any())).thenReturn(List.of());
        when(riderBookingRepository.save(any(RiderBooking.class))).thenAnswer(inv -> inv.getArgument(0));

        RiderBooking accepted = riderBookingService.acceptBooking("rb-new", driver);
        assertEquals(RiderBookingStatus.ACCEPTED, accepted.getStatus());
        assertNotNull(accepted.getCheckInCode());

        RiderBooking extended = riderBookingService.extendBooking("rb-new", 2, manager);
        assertEquals(3, extended.getDurationHours());
        assertEquals(600.0, extended.getTotalPrice());

        assertThrows(IllegalArgumentException.class,
                () -> riderBookingService.updateStatus("rb-new", RiderBookingStatus.ACTIVE, "0000", driver));

        RiderBooking active = riderBookingService.updateStatus(
                "rb-new",
                RiderBookingStatus.ACTIVE,
                accepted.getCheckInCode(),
                driver);
        assertEquals(RiderBookingStatus.ACTIVE, active.getStatus());
        assertNotNull(active.getStartedAt());
    }
}

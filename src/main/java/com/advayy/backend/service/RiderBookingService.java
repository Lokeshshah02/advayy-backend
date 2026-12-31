package com.advayy.backend.service;

import com.advayy.backend.dto.request.CreateRiderBookingRequest;
import com.advayy.backend.model.NotificationType;
import com.advayy.backend.model.PaymentMethod;
import com.advayy.backend.model.RiderBooking;
import com.advayy.backend.model.RiderBookingStatus;
import com.advayy.backend.model.Store;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.repository.RiderBookingRepository;
import com.advayy.backend.repository.StoreRepository;
import com.advayy.backend.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Service
public class RiderBookingService {

    public static final double HOURLY_RATE_INR = 200.0;
    private static final SecureRandom CODE_RANDOM = new SecureRandom();

    @Autowired
    private RiderBookingRepository riderBookingRepository;

    @Autowired
    private StoreRepository storeRepository;

    @Autowired(required = false)
    private UserRepository userRepository;

    @Autowired(required = false)
    private NotificationService notificationService;

    @Autowired(required = false)
    private SocketIOService socketIOService;

    /**
     * Books a dedicated hourly rider shift at a fixed ₹200/hr rate for bulk store deliveries.
     */
    public RiderBooking createBooking(CreateRiderBookingRequest request, User manager) {
        if (manager.getRole() != UserRole.STORE_MANAGER) {
            throw new SecurityException("Only store managers can book hourly riders.");
        }
        Store store = storeRepository.findById(request.getStoreId())
                .orElseThrow(() -> new IllegalArgumentException("Store not found."));
        if (!Objects.equals(store.getManagerId(), manager.getId())) {
            throw new SecurityException("Unauthorized: You do not manage this store.");
        }

        int hours = request.getDurationHours();
        if (hours < 1 || hours > 8) {
            throw new IllegalArgumentException("Shift duration must be between 1 and 8 hours.");
        }

        Instant now = Instant.now();
        Instant startAt = request.getScheduledStartAt() != null && request.getScheduledStartAt().isAfter(now)
                ? request.getScheduledStartAt()
                : now;
        Instant endAt = startAt.plus(hours, ChronoUnit.HOURS);

        int estimatedOrders = request.getEstimatedBulkOrders() != null && request.getEstimatedBulkOrders() > 0
                ? request.getEstimatedBulkOrders()
                : hours * 5;

        String vehicle = request.getVehiclePreference() != null && !request.getVehiclePreference().isBlank()
                ? request.getVehiclePreference().trim().toUpperCase()
                : "ANY";

        RiderBooking booking = RiderBooking.builder()
                .bookingCode("RB-" + (100000 + CODE_RANDOM.nextInt(900000)))
                .storeId(store.getId())
                .storeName(store.getName())
                .storeCity(store.getAddress() != null ? store.getAddress().getCity() : null)
                .managerId(manager.getId())
                .managerName(manager.getName())
                .managerPhone(manager.getPhone())
                .durationHours(hours)
                .hourlyRate(HOURLY_RATE_INR)
                .totalPrice(hours * HOURLY_RATE_INR)
                .estimatedBulkOrders(estimatedOrders)
                .bulkOrdersDispatched(0)
                .vehiclePreference(vehicle)
                .paymentMethod(request.getPaymentMethod() != null ? request.getPaymentMethod() : PaymentMethod.UPI)
                .shiftNotes(trimOrNull(request.getShiftNotes()))
                .status(RiderBookingStatus.REQUESTED)
                .rejectedDriverIds(new ArrayList<>())
                .scheduledStartAt(startAt)
                .scheduledEndAt(endAt)
                .createdAt(now)
                .updatedAt(now)
                .build();

        RiderBooking saved = riderBookingRepository.save(booking);
        notifyPartnersOfNewShift(saved);
        return saved;
    }

    public List<RiderBooking> getManagerBookings(String managerId) {
        return riderBookingRepository.findByManagerIdOrderByCreatedAtDesc(managerId);
    }

    public List<RiderBooking> getAvailableBookingsForDriver(String driverId) {
        return riderBookingRepository.findByStatusOrderByCreatedAtDesc(RiderBookingStatus.REQUESTED).stream()
                .filter(b -> b.getRejectedDriverIds() == null || !b.getRejectedDriverIds().contains(driverId))
                .collect(Collectors.toList());
    }

    public List<RiderBooking> getDriverBookings(String driverId) {
        return riderBookingRepository.findByDeliveryPartnerIdOrderByCreatedAtDesc(driverId);
    }

    /**
     * Atomically claims an available hourly shift, ensuring the rider has no overlapping active shift.
     */
    public RiderBooking acceptBooking(String bookingId, User driver) {
        if (driver.getRole() != UserRole.DELIVERY_PARTNER) {
            throw new SecurityException("Only delivery partners can accept hourly shifts.");
        }
        RiderBooking booking = getBookingOrThrow(bookingId);
        if (booking.getStatus() != RiderBookingStatus.REQUESTED) {
            throw new IllegalStateException("This hourly shift is no longer available.");
        }

        List<RiderBooking> existing = riderBookingRepository.findByDeliveryPartnerIdAndStatusIn(
                driver.getId(),
                List.of(RiderBookingStatus.ACCEPTED, RiderBookingStatus.ACTIVE)
        );
        boolean overlaps = existing.stream().anyMatch(other -> shiftsOverlap(other, booking));
        if (overlaps) {
            throw new IllegalStateException("You already have an overlapping accepted or active hourly shift.");
        }

        booking.setDeliveryPartnerId(driver.getId());
        booking.setDeliveryPartnerName(driver.getName());
        booking.setDeliveryPartnerPhone(driver.getPhone());
        booking.setCheckInCode(String.format("%04d", 1000 + CODE_RANDOM.nextInt(9000)));
        booking.setStatus(RiderBookingStatus.ACCEPTED);
        booking.setUpdatedAt(Instant.now());

        RiderBooking saved = riderBookingRepository.save(booking);
        sendNotificationSafe(
                saved.getManagerId(),
                NotificationType.DELIVERY_ASSIGNED,
                "Hourly Rider Assigned (" + saved.getBookingCode() + ")",
                driver.getName() + " accepted your " + saved.getDurationHours() + " hr shift (₹"
                        + Math.round(saved.getTotalPrice()) + "). PIN: " + saved.getCheckInCode(),
                Map.of("bookingId", saved.getId(), "bookingCode", saved.getBookingCode())
        );
        return saved;
    }

    public void rejectBooking(String bookingId, User driver) {
        if (driver.getRole() != UserRole.DELIVERY_PARTNER) {
            throw new SecurityException("Only delivery partners can skip hourly shifts.");
        }
        RiderBooking booking = getBookingOrThrow(bookingId);
        if (booking.getStatus() != RiderBookingStatus.REQUESTED) {
            throw new IllegalStateException("Only open requested shifts can be skipped.");
        }
        List<String> rejected = booking.getRejectedDriverIds() != null
                ? new ArrayList<>(booking.getRejectedDriverIds())
                : new ArrayList<>();
        if (!rejected.contains(driver.getId())) {
            rejected.add(driver.getId());
            booking.setRejectedDriverIds(rejected);
            booking.setUpdatedAt(Instant.now());
            riderBookingRepository.save(booking);
        }
    }

    /**
     * Extends an existing shift at ₹200/hour before completion.
     */
    public RiderBooking extendBooking(String bookingId, int extraHours, User manager) {
        if (extraHours < 1 || extraHours > 4) {
            throw new IllegalArgumentException("Extension must be between 1 and 4 hours.");
        }
        RiderBooking booking = getBookingOrThrow(bookingId);
        if (!Objects.equals(booking.getManagerId(), manager.getId())) {
            throw new SecurityException("Unauthorized: You do not own this rider booking.");
        }
        if (booking.getStatus() == RiderBookingStatus.COMPLETED
                || booking.getStatus() == RiderBookingStatus.CANCELLED) {
            throw new IllegalStateException("Completed or cancelled shifts cannot be extended.");
        }
        int newTotalHours = booking.getDurationHours() + extraHours;
        if (newTotalHours > 12) {
            throw new IllegalStateException("Total shift length cannot exceed 12 hours.");
        }

        booking.setDurationHours(newTotalHours);
        booking.setTotalPrice(newTotalHours * booking.getHourlyRate());
        Instant baseEnd = booking.getScheduledEndAt() != null ? booking.getScheduledEndAt() : Instant.now();
        booking.setScheduledEndAt(baseEnd.plus(extraHours, ChronoUnit.HOURS));
        booking.setUpdatedAt(Instant.now());

        RiderBooking saved = riderBookingRepository.save(booking);
        if (saved.getDeliveryPartnerId() != null) {
            sendNotificationSafe(
                    saved.getDeliveryPartnerId(),
                    NotificationType.STATUS_UPDATE,
                    "Shift Extended (+₹" + Math.round(extraHours * saved.getHourlyRate()) + ")",
                    saved.getStoreName() + " extended shift " + saved.getBookingCode() + " by "
                            + extraHours + " hr(s). New total: ₹" + Math.round(saved.getTotalPrice()),
                    Map.of("bookingId", saved.getId())
            );
        }
        return saved;
    }

    public RiderBooking incrementBulkDispatchCount(String bookingId, int bulkOrdersDispatched, User actor) {
        if (bulkOrdersDispatched < 0) {
            throw new IllegalArgumentException("Dispatched count cannot be negative.");
        }
        RiderBooking booking = getBookingOrThrow(bookingId);
        boolean isAuthorized = Objects.equals(booking.getManagerId(), actor.getId())
                || Objects.equals(booking.getDeliveryPartnerId(), actor.getId())
                || actor.getRole() == UserRole.ADMIN;
        if (!isAuthorized) {
            throw new SecurityException("Unauthorized to update bulk order count.");
        }
        booking.setBulkOrdersDispatched(bulkOrdersDispatched);
        booking.setUpdatedAt(Instant.now());
        return riderBookingRepository.save(booking);
    }

    public RiderBooking updateStatus(String bookingId, RiderBookingStatus targetStatus, String checkInCode, User actor) {
        RiderBooking booking = getBookingOrThrow(bookingId);
        boolean isAdmin = actor.getRole() == UserRole.ADMIN;
        boolean isManager = Objects.equals(booking.getManagerId(), actor.getId());
        boolean isDriver = Objects.equals(booking.getDeliveryPartnerId(), actor.getId());

        if (!isAdmin && !isManager && !isDriver) {
            throw new SecurityException("Unauthorized to update this hourly shift.");
        }

        if (targetStatus == RiderBookingStatus.CANCELLED) {
            if (!isAdmin && !isManager) {
                throw new SecurityException("Only the store manager or admin can cancel an hourly shift.");
            }
            if (booking.getStatus() == RiderBookingStatus.COMPLETED) {
                throw new IllegalStateException("Completed shift cannot be cancelled.");
            }
        } else if (targetStatus == RiderBookingStatus.ACTIVE) {
            if (booking.getStatus() != RiderBookingStatus.ACCEPTED) {
                throw new IllegalStateException("Only accepted shifts can be started.");
            }
            if (isDriver && booking.getCheckInCode() != null
                    && (checkInCode == null || !booking.getCheckInCode().equals(checkInCode.trim()))) {
                throw new IllegalArgumentException("Valid 4-digit store check-in PIN is required.");
            }
            booking.setStartedAt(Instant.now());
        } else if (targetStatus == RiderBookingStatus.COMPLETED) {
            if (booking.getStatus() != RiderBookingStatus.ACTIVE && booking.getStatus() != RiderBookingStatus.ACCEPTED) {
                throw new IllegalStateException("Only active or accepted shifts can be completed.");
            }
            booking.setCompletedAt(Instant.now());
        }

        booking.setStatus(targetStatus);
        booking.setUpdatedAt(Instant.now());
        RiderBooking saved = riderBookingRepository.save(booking);

        if (targetStatus == RiderBookingStatus.COMPLETED && saved.getDeliveryPartnerId() != null) {
            sendNotificationSafe(
                    saved.getDeliveryPartnerId(),
                    NotificationType.ORDER_DELIVERED,
                    "Hourly Shift Completed (" + saved.getBookingCode() + ")",
                    "Shift earned ₹" + Math.round(saved.getTotalPrice()) + " for "
                            + saved.getBulkOrdersDispatched() + " bulk deliveries.",
                    Map.of("bookingId", saved.getId())
            );
        }
        return saved;
    }

    private boolean shiftsOverlap(RiderBooking a, RiderBooking b) {
        if (a.getScheduledStartAt() == null || a.getScheduledEndAt() == null
                || b.getScheduledStartAt() == null || b.getScheduledEndAt() == null) {
            return true;
        }
        return a.getScheduledStartAt().isBefore(b.getScheduledEndAt())
                && b.getScheduledStartAt().isBefore(a.getScheduledEndAt());
    }

    private RiderBooking getBookingOrThrow(String bookingId) {
        return riderBookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Rider booking not found."));
    }

    private void notifyPartnersOfNewShift(RiderBooking booking) {
        if (socketIOService != null) {
            try {
                socketIOService.broadcastNewDeliveryRequest(
                        booking.getId(),
                        booking.getStoreName() + " (" + booking.getDurationHours() + "h Bulk Shift)",
                        0.0,
                        booking.getTotalPrice()
                );
            } catch (Exception ex) {
                log.warn("Could not emit socket shift broadcast: {}", ex.getMessage());
            }
        }
        if (notificationService != null && userRepository != null) {
            try {
                userRepository.findAll().stream()
                        .filter(u -> u.getRole() == UserRole.DELIVERY_PARTNER)
                        .forEach(partner -> sendNotificationSafe(
                                partner.getId(),
                                NotificationType.DELIVERY_REQUEST,
                                "New " + booking.getDurationHours() + "h Bulk Rider Booking (₹" + Math.round(booking.getTotalPrice()) + ")",
                                booking.getStoreName() + " needs a rider for " + booking.getDurationHours()
                                        + " hr(s) (~" + booking.getEstimatedBulkOrders() + " bulk orders).",
                                Map.of("bookingId", booking.getId(), "bookingCode", booking.getBookingCode())
                        ));
            } catch (Exception ex) {
                log.warn("Could not send partner notifications: {}", ex.getMessage());
            }
        }
    }

    private void sendNotificationSafe(
            String userId,
            NotificationType type,
            String title,
            String message,
            Map<String, Object> data) {
        if (notificationService == null || userId == null) {
            return;
        }
        try {
            notificationService.sendNotification(userId, type, title, message, data);
        } catch (Exception ex) {
            log.warn("Notification send failed: {}", ex.getMessage());
        }
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

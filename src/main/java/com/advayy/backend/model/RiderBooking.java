package com.advayy.backend.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "rider_bookings")
public class RiderBooking {
    @Id
    private String id;

    @Indexed(unique = true)
    private String bookingCode;

    @Indexed
    private String storeId;

    private String storeName;

    private String storeCity;

    @Indexed
    private String managerId;

    private String managerName;

    private String managerPhone;

    @Indexed
    private String deliveryPartnerId;

    private String deliveryPartnerName;

    private String deliveryPartnerPhone;

    private int durationHours;

    private double hourlyRate;

    private double totalPrice;

    private int estimatedBulkOrders;

    private int bulkOrdersDispatched;

    private String vehiclePreference;

    private PaymentMethod paymentMethod;

    private String shiftNotes;

    private String checkInCode;

    @Indexed
    private RiderBookingStatus status;

    private List<String> rejectedDriverIds;

    private Instant scheduledStartAt;

    private Instant scheduledEndAt;

    private Instant startedAt;

    private Instant completedAt;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}

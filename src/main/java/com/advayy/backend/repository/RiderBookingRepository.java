package com.advayy.backend.repository;

import com.advayy.backend.model.RiderBooking;
import com.advayy.backend.model.RiderBookingStatus;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface RiderBookingRepository extends MongoRepository<RiderBooking, String> {
    List<RiderBooking> findByManagerIdOrderByCreatedAtDesc(String managerId);
    List<RiderBooking> findByStatusOrderByCreatedAtDesc(RiderBookingStatus status);
    List<RiderBooking> findByDeliveryPartnerIdOrderByCreatedAtDesc(String deliveryPartnerId);
    List<RiderBooking> findByDeliveryPartnerIdAndStatusIn(String deliveryPartnerId, Collection<RiderBookingStatus> statuses);
    List<RiderBooking> findAllByOrderByCreatedAtDesc();
}

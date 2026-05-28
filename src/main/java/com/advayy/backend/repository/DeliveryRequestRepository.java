package com.advayy.backend.repository;

import com.advayy.backend.model.DeliveryRequest;
import com.advayy.backend.model.DeliveryStatus;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DeliveryRequestRepository extends MongoRepository<DeliveryRequest, String> {
    List<DeliveryRequest> findByStatus(DeliveryStatus status);
    Optional<DeliveryRequest> findByOrderId(String orderId);
    Optional<DeliveryRequest> findByDeliveryPartnerIdAndStatusIn(String deliveryPartnerId, Collection<DeliveryStatus> statuses);
    List<DeliveryRequest> findByDeliveryPartnerIdOrderByAssignedAtDesc(String deliveryPartnerId);
}

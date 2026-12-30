package com.advayy.backend.repository;

import com.advayy.backend.model.Order;
import com.advayy.backend.model.OrderStatus;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderRepository extends MongoRepository<Order, String> {
    List<Order> findByUserIdOrderByCreatedAtDesc(String userId);
    List<Order> findByStoreIdOrderByCreatedAtDesc(String storeId);
    List<Order> findByStoreIdIn(List<String> storeIds);
    List<Order> findByStoreIdInOrderByCreatedAtDesc(List<String> storeIds);
    List<Order> findByStoreIdAndStatusOrderByCreatedAtDesc(String storeId, OrderStatus status);
    List<Order> findByDeliveryPartnerIdOrderByCreatedAtDesc(String deliveryPartnerId);
}

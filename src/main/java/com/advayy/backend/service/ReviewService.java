package com.advayy.backend.service;

import com.advayy.backend.dto.request.ReviewRequest;
import com.advayy.backend.model.NotificationType;
import com.advayy.backend.model.Order;
import com.advayy.backend.model.OrderStatus;
import com.advayy.backend.model.Review;
import com.advayy.backend.model.Store;
import com.advayy.backend.model.User;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.ReviewRepository;
import com.advayy.backend.repository.StoreRepository;
import com.advayy.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class ReviewService {

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private StoreRepository storeRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NotificationService notificationService;

    @Transactional
    public Review submitReview(ReviewRequest request, String userId) {
        Order order = orderRepository.findById(request.getOrderId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));

        if (!order.getUserId().equals(userId)) {
            throw new SecurityException("Unauthorized: You can only review your own orders.");
        }
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new IllegalStateException("Only delivered orders can be reviewed.");
        }
        if (order.isReviewed() || reviewRepository.findByOrderId(order.getId()).isPresent()) {
            throw new IllegalStateException("This order has already been reviewed.");
        }

        User reviewer = userRepository.findById(userId).orElse(null);
        String reviewerName = reviewer != null && reviewer.getName() != null
                ? reviewer.getName()
                : "Customer";
        String trimmedComment = request.getComment() != null
                ? request.getComment().trim()
                : null;

        Review review = Review.builder()
                .orderId(order.getId())
                .storeId(order.getStoreId())
                .userId(userId)
                .userName(reviewerName)
                .rating(request.getRating())
                .comment(trimmedComment == null || trimmedComment.isEmpty() ? null : trimmedComment)
                .createdAt(Instant.now())
                .build();
        Review savedReview = reviewRepository.save(review);

        order.setReviewed(true);
        order.setCustomerRating(request.getRating());
        orderRepository.save(order);

        Store store = storeRepository.findById(order.getStoreId()).orElse(null);
        if (store != null) {
            List<Review> storeReviews = reviewRepository.findByStoreIdOrderByCreatedAtDesc(store.getId());
            int count = storeReviews.size();
            double avg = storeReviews.stream()
                    .mapToInt(Review::getRating)
                    .average()
                    .orElse(request.getRating().doubleValue());
            store.setTotalReviews(count);
            store.setRating(Math.round(avg * 10.0) / 10.0);
            storeRepository.save(store);

            notificationService.sendNotification(
                    store.getManagerId(),
                    NotificationType.STATUS_UPDATE,
                    "New Store Review (" + request.getRating() + "★)",
                    reviewerName + " rated " + store.getName() + " " + request.getRating() + "/5",
                    Map.of("storeId", store.getId(), "orderId", order.getId())
            );
        }

        return savedReview;
    }

    public List<Review> getStoreReviews(String storeId) {
        return reviewRepository.findByStoreIdOrderByCreatedAtDesc(storeId);
    }
}

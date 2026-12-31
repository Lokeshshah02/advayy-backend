package com.advayy.backend.service;

import com.advayy.backend.dto.request.ReviewRequest;
import com.advayy.backend.model.Order;
import com.advayy.backend.model.OrderStatus;
import com.advayy.backend.model.Review;
import com.advayy.backend.model.Store;
import com.advayy.backend.model.User;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.ReviewRepository;
import com.advayy.backend.repository.StoreRepository;
import com.advayy.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private StoreRepository storeRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private ReviewService reviewService;

    @Test
    void savesReviewAndRecalculatesStoreRating() {
        Order order = Order.builder()
                .id("ord-1")
                .storeId("store-1")
                .userId("user-1")
                .status(OrderStatus.DELIVERED)
                .build();
        Store store = Store.builder().id("store-1").name("Fresh Mart").managerId("mgr-1").build();
        User user = User.builder().id("user-1").name("Asha").build();
        Review older = Review.builder().id("r0").rating(4).build();
        ReviewRequest req = new ReviewRequest();
        req.setOrderId("ord-1");
        req.setRating(5);
        req.setComment("Great produce!");

        when(orderRepository.findById("ord-1")).thenReturn(Optional.of(order));
        when(reviewRepository.findByOrderId("ord-1")).thenReturn(Optional.empty());
        when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
        when(reviewRepository.save(any(Review.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(storeRepository.findById("store-1")).thenReturn(Optional.of(store));
        when(reviewRepository.findByStoreIdOrderByCreatedAtDesc("store-1"))
                .thenReturn(List.of(Review.builder().rating(5).build(), older));
        when(storeRepository.save(any(Store.class))).thenAnswer(inv -> inv.getArgument(0));

        Review saved = reviewService.submitReview(req, "user-1");

        assertEquals(5, saved.getRating());
        assertEquals("Asha", saved.getUserName());
        assertTrue(order.isReviewed());
        assertEquals(4.5, store.getRating());
        assertEquals(2, store.getTotalReviews());
        verify(notificationService).sendNotification(any(), any(), any(), any(), any());
    }

    @Test
    void rejectsDuplicateOrUndeliveredOrderReview() {
        Order pending = Order.builder()
                .id("ord-pending")
                .userId("user-1")
                .status(OrderStatus.PACKED)
                .build();
        when(orderRepository.findById("ord-pending")).thenReturn(Optional.of(pending));
        ReviewRequest req = new ReviewRequest();
        req.setOrderId("ord-pending");
        req.setRating(4);

        assertThrows(IllegalStateException.class, () -> reviewService.submitReview(req, "user-1"));
    }
}

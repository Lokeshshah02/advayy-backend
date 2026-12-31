package com.advayy.backend.service;

import com.advayy.backend.dto.request.AdminProductUpdateRequest;
import com.advayy.backend.dto.request.AdminStoreStatusRequest;
import com.advayy.backend.dto.response.AdminDashboardResponse;
import com.advayy.backend.dto.response.AdminOrderItem;
import com.advayy.backend.dto.response.AdminProductItem;
import com.advayy.backend.model.Category;
import com.advayy.backend.model.ComplaintStatus;
import com.advayy.backend.model.DeletedProfile;
import com.advayy.backend.model.DeliveryRequest;
import com.advayy.backend.model.DeliveryStatus;
import com.advayy.backend.model.HelpComplaint;
import com.advayy.backend.model.Order;
import com.advayy.backend.model.OrderStatus;
import com.advayy.backend.model.PaymentMethod;
import com.advayy.backend.model.PaymentStatus;
import com.advayy.backend.model.Product;
import com.advayy.backend.model.RiderBooking;
import com.advayy.backend.model.RiderBookingStatus;
import com.advayy.backend.model.Store;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.repository.CategoryRepository;
import com.advayy.backend.repository.DeletedProfileRepository;
import com.advayy.backend.repository.DeliveryRequestRepository;
import com.advayy.backend.repository.HelpComplaintRepository;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.ProductRepository;
import com.advayy.backend.repository.RiderBookingRepository;
import com.advayy.backend.repository.StoreRepository;
import com.advayy.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private DeletedProfileRepository deletedProfileRepository;
    @Mock
    private StoreRepository storeRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private DeliveryRequestRepository deliveryRequestRepository;
    @Mock
    private HelpComplaintRepository helpComplaintRepository;
    @Mock
    private RiderBookingRepository riderBookingRepository;
    @Mock
    private StoreService storeService;
    @Mock
    private OrderService orderService;
    @Mock
    private AuthService authService;

    @InjectMocks
    private AdminService adminService;

    @Test
    void computesMetricsAcrossOrdersUsersStoresProductsAndComplaints() {
        Instant now = Instant.now();
        User buyer = User.builder().id("u1").name("Buyer").role(UserRole.USER).createdAt(now).build();
        User mgr = User.builder().id("m1").name("Mgr").role(UserRole.STORE_MANAGER).createdAt(now).build();
        User rider = User.builder().id("d1").name("Rider").role(UserRole.DELIVERY_PARTNER).createdAt(now).build();
        when(userRepository.findAll()).thenReturn(List.of(buyer, mgr, rider));
        when(deletedProfileRepository.findAllByOrderByDeletedAtDesc())
                .thenReturn(List.of(DeletedProfile.builder().id("dp1").email("old@advayy.com").build()));

        Store s1 = Store.builder().id("s1").name("Kirana One").managerId("m1").isOpen(true).rating(4.8).build();
        when(storeRepository.findAll()).thenReturn(List.of(s1));
        when(storeService.isStoreEffectivelyOpen(s1)).thenReturn(true);

        when(categoryRepository.findAll()).thenReturn(List.of(Category.builder().id("c1").name("Dairy").build()));
        when(productRepository.findAll()).thenReturn(List.of(
                Product.builder().id("p1").storeId("s1").categoryId("c1").name("Milk").price(60.0).stock(3).isAvailable(true).build(),
                Product.builder().id("p2").storeId("s1").categoryId("c1").name("Curd").price(50.0).discountPrice(45.0).stock(0).isAvailable(false).build()
        ));

        when(orderRepository.findAll()).thenReturn(List.of(
                Order.builder().id("o1").userId("u1").storeId("s1").status(OrderStatus.DELIVERED).total(300.0).deliveryFee(30.0).paymentMethod(PaymentMethod.UPI).paymentStatus(PaymentStatus.PAID).createdAt(now).build(),
                Order.builder().id("o2").userId("u1").storeId("s1").status(OrderStatus.CANCELLED).total(150.0).paymentMethod(PaymentMethod.COD).paymentStatus(PaymentStatus.REFUNDED).createdAt(now).build(),
                Order.builder().id("o3").userId("u1").storeId("s1").status(OrderStatus.PLACED).total(100.0).selfPickup(true).paymentMethod(PaymentMethod.COD).paymentStatus(PaymentStatus.PENDING).createdAt(now).build()
        ));
        when(deliveryRequestRepository.findAll()).thenReturn(List.of(
                DeliveryRequest.builder().id("dr1").deliveryPartnerId("d1").status(DeliveryStatus.DELIVERED).estimatedEarning(30.0).build()
        ));
        when(helpComplaintRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(
                HelpComplaint.builder().id("hc1").status(ComplaintStatus.OPEN).build(),
                HelpComplaint.builder().id("hc2").status(ComplaintStatus.RESOLVED).build()
        ));
        when(riderBookingRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(
                RiderBooking.builder().id("rb1").durationHours(2).totalPrice(400.0).bulkOrdersDispatched(10).status(RiderBookingStatus.COMPLETED).build()
        ));

        AdminDashboardResponse metrics = adminService.getDashboardMetrics();

        assertEquals(3, metrics.getTotalUsers());
        assertEquals(1, metrics.getDeletedProfilesCount());
        assertEquals(3, metrics.getTotalOrders());
        assertEquals(1, metrics.getCompletedOrders());
        assertEquals(1, metrics.getFailedOrders());
        assertEquals(1, metrics.getPendingOrders());
        assertEquals(550.0, metrics.getGrossGmv());
        assertEquals(300.0, metrics.getCompletedRevenue());
        assertEquals(150.0, metrics.getFailedOrderValue());
        assertEquals(1, metrics.getLowStockProducts());
        assertEquals(1, metrics.getOutOfStockProducts());
        assertEquals(1, metrics.getOpenComplaints());
        assertEquals(1, metrics.getResolvedComplaints());
        assertEquals(1, metrics.getTotalRiderBookings());
        assertEquals(2, metrics.getTotalBookedRiderHours());
        assertEquals(400.0, metrics.getRiderBookingRevenue());
        assertEquals(5.0, metrics.getAverageOrdersPerBookedHour());
    }

    @Test
    void filtersOrdersByOutcomeAndProductsByLowStock() {
        when(userRepository.findAll()).thenReturn(List.of());
        when(orderRepository.findAll()).thenReturn(List.of(
                Order.builder().id("o-ok").status(OrderStatus.DELIVERED).total(100.0).build(),
                Order.builder().id("o-fail").status(OrderStatus.CANCELLED).total(80.0).build(),
                Order.builder().id("o-pend").status(OrderStatus.PACKED).total(120.0).build()
        ));

        List<AdminOrderItem> failures = adminService.getAllOrders("FAILURE", null, null, null);
        assertEquals(1, failures.size());
        assertEquals("o-fail", failures.get(0).getId());
        assertEquals("FAILURE", failures.get(0).getOutcomeCategory());

        when(storeRepository.findAll()).thenReturn(List.of(Store.builder().id("s1").name("Store A").build()));
        when(categoryRepository.findAll()).thenReturn(List.of());
        when(productRepository.findAll()).thenReturn(List.of(
                Product.builder().id("p-low").storeId("s1").name("Atta").price(200.0).stock(2).isAvailable(true).build(),
                Product.builder().id("p-ok").storeId("s1").name("Rice").price(100.0).stock(40).isAvailable(true).build()
        ));

        List<AdminProductItem> lowStock = adminService.getAllProducts("LOW_STOCK", null, null);
        assertEquals(1, lowStock.size());
        assertEquals("p-low", lowStock.get(0).getId());
    }

    @Test
    void preventsAdminSelfDeleteAndDelegatesUserArchive() {
        User admin = User.builder().id("adm-1").email("admin@advayy.com").role(UserRole.ADMIN).build();
        User target = User.builder().id("u-2").email("user@advayy.com").role(UserRole.USER).build();

        assertThrows(IllegalStateException.class, () -> adminService.deleteUserByAdmin("adm-1", "test", admin));

        when(userRepository.findById("u-2")).thenReturn(Optional.of(target));
        adminService.deleteUserByAdmin("u-2", "Duplicate spam", admin);
        verify(authService).archiveAndDeleteUser(eq(target), eq("ADMIN:admin@advayy.com"), eq("Duplicate spam"));
    }

    @Test
    void updatesStoreOpenStatusAndRejectsNegativeProductStock() {
        Store store = Store.builder().id("s1").isOpen(false).pausedUntil(Instant.now().plusSeconds(600)).build();
        when(storeRepository.findById("s1")).thenReturn(Optional.of(store));
        when(storeRepository.save(any(Store.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminStoreStatusRequest req = new AdminStoreStatusRequest();
        req.setOpen(true);
        Store updated = adminService.updateStoreStatusByAdmin("s1", req);

        assertTrue(updated.getIsOpen());
        assertNull(updated.getPausedUntil());

        when(productRepository.findById("p1")).thenReturn(Optional.of(Product.builder().id("p1").stock(5).build()));
        AdminProductUpdateRequest badProduct = new AdminProductUpdateRequest();
        badProduct.setStock(-1);
        assertThrows(IllegalArgumentException.class, () -> adminService.updateProductByAdmin("p1", badProduct));
    }
}

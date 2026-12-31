package com.advayy.backend.service;

import com.advayy.backend.dto.request.AdminStoreStatusRequest;
import com.advayy.backend.dto.request.OrderRequest;
import com.advayy.backend.dto.request.PromoCouponRequest;
import com.advayy.backend.dto.request.SubstituteOrderItemRequest;
import com.advayy.backend.dto.request.UpdateComplaintStatusRequest;
import com.advayy.backend.model.AdminAuditLog;
import com.advayy.backend.model.ComplaintStatus;
import com.advayy.backend.model.HelpComplaint;
import com.advayy.backend.model.NotificationType;
import com.advayy.backend.model.Order;
import com.advayy.backend.model.OrderItem;
import com.advayy.backend.model.OrderStatus;
import com.advayy.backend.model.PaymentMethod;
import com.advayy.backend.model.PaymentStatus;
import com.advayy.backend.model.Product;
import com.advayy.backend.model.PromoCoupon;
import com.advayy.backend.model.Store;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.repository.AdminAuditLogRepository;
import com.advayy.backend.repository.HelpComplaintRepository;
import com.advayy.backend.repository.HelpGuideRepository;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.ProductRepository;
import com.advayy.backend.repository.PromoCouponRepository;
import com.advayy.backend.repository.StoreRepository;
import com.advayy.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UxPlatformUpgradesTest {

    @Mock
    private PromoCouponRepository promoCouponRepository;
    @Mock
    private AdminAuditLogRepository adminAuditLogRepository;
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private StoreRepository storeRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private HelpGuideRepository helpGuideRepository;
    @Mock
    private HelpComplaintRepository helpComplaintRepository;
    @Mock
    private StoreService storeService;
    @Mock
    private DeliveryService deliveryService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private SocketIOService socketIOService;
    @Mock
    private PromoCouponService mockPromoCouponService;

    @InjectMocks
    private PromoCouponService promoCouponService;

    @InjectMocks
    private OrderService orderService;

    @InjectMocks
    private HelpService helpService;

    @InjectMocks
    private AdminService adminService;

    @Test
    void createsCouponAndCalculatesPercentDiscountCappedCleanly() {
        User admin = User.builder().id("adm-1").email("admin@advayy.com").role(UserRole.ADMIN).build();
        PromoCouponRequest req = new PromoCouponRequest();
        req.setCode("fresh20");
        req.setDiscountType("PERCENT");
        req.setDiscountValue(20.0);
        req.setMinOrderAmount(100.0);

        when(promoCouponRepository.findByCodeIgnoreCase("FRESH20")).thenReturn(Optional.empty());
        when(promoCouponRepository.save(any(PromoCoupon.class))).thenAnswer(inv -> {
            PromoCoupon c = inv.getArgument(0);
            c.setId("cp-1");
            return c;
        });

        PromoCoupon created = promoCouponService.createCoupon(req, admin);
        assertEquals("FRESH20", created.getCode());
        assertEquals("PERCENT", created.getDiscountType());
        verify(adminAuditLogRepository).save(any(AdminAuditLog.class));

        when(promoCouponRepository.findByCodeIgnoreCase("FRESH20")).thenReturn(Optional.of(created));
        double discount = promoCouponService.calculateDiscount("fresh20", "st-1", 250.0);
        assertEquals(50.0, discount);
    }

    @Test
    void placesOrderWithSlotCouponAndWalletAndRefundsWalletOnCancel() {
        Store store = Store.builder().id("st-1").managerId("mgr-1").name("Advayy Mart").build();
        Product milk = Product.builder()
                .id("p-1")
                .storeId("st-1")
                .name("Toned Milk")
                .price(60.0)
                .stock(10)
                .isAvailable(true)
                .build();
        User buyer = User.builder().id("u-1").walletBalance(40.0).build();

        OrderRequest.OrderItemRequest itemReq = new OrderRequest.OrderItemRequest();
        itemReq.setProductId("p-1");
        itemReq.setQuantity(2);

        OrderRequest orderRequest = new OrderRequest();
        orderRequest.setStoreId("st-1");
        orderRequest.setItems(List.of(itemReq));
        orderRequest.setSelfPickup(true);
        orderRequest.setPaymentMethod(PaymentMethod.UPI);
        orderRequest.setDeliverySlot("MORNING_7_9");
        orderRequest.setSubstitutionPreference("SUGGEST_SUBSTITUTE");
        orderRequest.setCouponCode("SAVE20");
        orderRequest.setUseWalletCredit(true);

        when(storeService.getStoreById("st-1")).thenReturn(store);
        when(productRepository.findById("p-1")).thenReturn(Optional.of(milk));
        when(mockPromoCouponService.calculateDiscount("SAVE20", "st-1", 120.0)).thenReturn(20.0);
        when(userRepository.findById("u-1")).thenReturn(Optional.of(buyer));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            if (o.getId() == null) {
                o.setId("ord-1");
            }
            return o;
        });

        Order placed = orderService.placeOrder(orderRequest, "u-1");
        assertEquals("MORNING_7_9", placed.getDeliverySlot());
        assertEquals("SUGGEST_SUBSTITUTE", placed.getSubstitutionPreference());
        assertEquals("SAVE20", placed.getCouponCode());
        assertEquals(20.0, placed.getDiscountAmount());
        assertEquals(40.0, placed.getWalletAmountUsed());
        assertEquals(60.0, placed.getTotal());
        assertEquals(0.0, buyer.getWalletBalance());

        when(orderRepository.findById("ord-1")).thenReturn(Optional.of(placed));
        Order cancelled = orderService.updateOrderStatus("ord-1", OrderStatus.CANCELLED, "u-1", "USER", null);
        assertEquals(OrderStatus.CANCELLED, cancelled.getStatus());
        assertEquals(PaymentStatus.REFUNDED, cancelled.getPaymentStatus());
        assertEquals(40.0, buyer.getWalletBalance());
    }

    @Test
    void substitutesOutOfStockOrderItemAndRecalculatesTotal() {
        Store store = Store.builder().id("st-1").managerId("mgr-1").name("Advayy Mart").build();
        Product oldSku = Product.builder().id("p-old").storeId("st-1").name("Brand A Dal").price(100.0).stock(0).isAvailable(false).build();
        Product newSku = Product.builder().id("p-new").storeId("st-1").name("Brand B Dal").price(80.0).stock(5).isAvailable(true).build();

        Order existing = Order.builder()
                .id("ord-2")
                .userId("u-1")
                .storeId("st-1")
                .storeName("Advayy Mart")
                .status(OrderStatus.PLACED)
                .deliveryFee(30.0)
                .subtotal(150.0)
                .total(180.0)
                .items(List.of(
                        OrderItem.builder().productId("p-old").productName("Brand A Dal").quantity(1).price(100.0).total(100.0).build(),
                        OrderItem.builder().productId("p-rice").productName("Rice").quantity(1).price(50.0).total(50.0).build()
                ))
                .build();

        SubstituteOrderItemRequest req = new SubstituteOrderItemRequest();
        req.setRemoveProductId("p-old");
        req.setReplacementProductId("p-new");
        req.setReplacementQuantity(1);

        when(orderRepository.findById("ord-2")).thenReturn(Optional.of(existing));
        when(storeService.getStoreById("st-1")).thenReturn(store);
        when(productRepository.findById("p-old")).thenReturn(Optional.of(oldSku));
        when(productRepository.findById("p-new")).thenReturn(Optional.of(newSku));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order updated = orderService.substituteOrRemoveItem("ord-2", req, "mgr-1");
        assertEquals(130.0, updated.getSubtotal());
        assertEquals(160.0, updated.getTotal());
        assertTrue(updated.getSubstitutionNote().contains("Brand B Dal"));
        assertEquals(1, oldSku.getStock());
        assertEquals(4, newSku.getStock());
        verify(notificationService).sendNotification(eq("u-1"), eq(NotificationType.STATUS_UPDATE), anyString(), anyString(), anyMap());
    }

    @Test
    void issuesGoodwillWalletCreditWhenResolvingComplaintAndTogglesStoreVerification() {
        User admin = User.builder().id("adm-1").email("admin@advayy.com").role(UserRole.ADMIN).build();
        User complainant = User.builder().id("u-1").walletBalance(10.0).build();
        HelpComplaint complaint = HelpComplaint.builder()
                .id("c-1")
                .ticketNumber("TKT-1001")
                .userId("u-1")
                .subject("Missing item")
                .status(ComplaintStatus.OPEN)
                .build();

        UpdateComplaintStatusRequest ticketReq = new UpdateComplaintStatusRequest();
        ticketReq.setStatus(ComplaintStatus.RESOLVED);
        ticketReq.setAdminNote("Refunded missing yogurt.");
        ticketReq.setCreditAmount(50.0);

        when(helpComplaintRepository.findById("c-1")).thenReturn(Optional.of(complaint));
        when(userRepository.findById("u-1")).thenReturn(Optional.of(complainant));
        when(helpComplaintRepository.save(any(HelpComplaint.class))).thenAnswer(inv -> inv.getArgument(0));

        HelpComplaint resolved = helpService.updateComplaintStatus("c-1", ticketReq, admin);
        assertEquals(ComplaintStatus.RESOLVED, resolved.getStatus());
        assertEquals(60.0, complainant.getWalletBalance());
        verify(adminAuditLogRepository).save(any(AdminAuditLog.class));

        Store store = Store.builder().id("st-1").name("Advayy Mart").isOpen(true).verified(true).build();
        AdminStoreStatusRequest storeReq = new AdminStoreStatusRequest();
        storeReq.setVerified(false);
        when(storeRepository.findById("st-1")).thenReturn(Optional.of(store));
        when(storeRepository.save(any(Store.class))).thenAnswer(inv -> inv.getArgument(0));

        Store updatedStore = adminService.updateStoreStatusByAdmin("st-1", storeReq);
        assertEquals(false, updatedStore.getVerified());
    }
}

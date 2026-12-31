package com.advayy.backend.controller;

import com.advayy.backend.dto.request.CreateAdminRequest;
import com.advayy.backend.dto.request.ReviewRequest;
import com.advayy.backend.dto.response.JwtResponse;
import com.advayy.backend.dto.response.ManagerAnalyticsResponse;
import com.advayy.backend.dto.response.UserPreferencesResponse;
import com.advayy.backend.model.Address;
import com.advayy.backend.model.DeliveryRequest;
import com.advayy.backend.model.DeliveryStatus;
import com.advayy.backend.model.Review;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.service.AuthService;
import com.advayy.backend.service.DeliveryService;
import com.advayy.backend.service.ReviewService;
import com.advayy.backend.service.StoreService;
import com.advayy.backend.service.UserPreferencesService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class NewEndpointsControllerTest {

    @Mock
    private AuthService authService;
    @Mock
    private ReviewService reviewService;
    @Mock
    private DeliveryService deliveryService;
    @Mock
    private UserPreferencesService userPreferencesService;
    @Mock
    private StoreService storeService;

    @InjectMocks
    private AuthController authController;
    @InjectMocks
    private ReviewController reviewController;
    @InjectMocks
    private DeliveryController deliveryController;
    @InjectMocks
    private UserPreferencesController userPreferencesController;
    @InjectMocks
    private StoreController storeController;

    @Test
    void validatesReviewPayloadAndListsStoreReviews() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(reviewController).build();
        mvc.perform(post("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"ord-1\",\"rating\":8}"))
                .andExpect(status().isBadRequest());

        User user = User.builder().id("u-1").role(UserRole.USER).build();
        when(authService.getCurrentUser()).thenReturn(user);
        when(reviewService.submitReview(any(ReviewRequest.class), eq("u-1")))
                .thenReturn(Review.builder().id("rev-1").rating(5).userName("Asha").build());

        mvc.perform(post("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"ord-1\",\"rating\":5,\"comment\":\"Great!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.rating").value(5));

        when(reviewService.getStoreReviews("s-1")).thenReturn(List.of());
        mvc.perform(get("/api/stores/s-1/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    void returnsDeliveryHistoryAndUpdatesLiveLocation() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(deliveryController).build();
        User driver = User.builder().id("d-1").role(UserRole.DELIVERY_PARTNER).build();
        when(authService.getCurrentUser()).thenReturn(driver);

        DeliveryRequest trip = DeliveryRequest.builder()
                .id("del-1")
                .orderId("ord-1")
                .storeId("s-1")
                .storeName("Fresh Mart")
                .pickupLocation(new GeoJsonPoint(77.59, 12.97))
                .deliveryLocation(new GeoJsonPoint(77.60, 12.98))
                .estimatedDistance(2.5)
                .estimatedEarning(45.0)
                .status(DeliveryStatus.DELIVERED)
                .build();
        when(deliveryService.getDeliveryHistory("d-1", 7)).thenReturn(List.of(trip));

        mvc.perform(get("/api/deliveries/history").param("days", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalDeliveries").value(1))
                .andExpect(jsonPath("$.data.totalEarnings").value(45.0));

        DeliveryRequest updated = DeliveryRequest.builder()
                .id("del-1")
                .orderId("ord-1")
                .storeId("s-1")
                .storeName("Fresh Mart")
                .pickupLocation(new GeoJsonPoint(77.59, 12.97))
                .deliveryLocation(new GeoJsonPoint(77.60, 12.98))
                .status(DeliveryStatus.IN_TRANSIT)
                .driverLatitude(12.975)
                .driverLongitude(77.595)
                .build();
        when(deliveryService.updateDeliveryLocation("del-1", 12.975, 77.595, "d-1")).thenReturn(updated);

        mvc.perform(patch("/api/deliveries/del-1/location")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"latitude\":12.975,\"longitude\":77.595}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.driverLatitude").value(12.975));
    }

    @Test
    void handlesPreferencesAnalyticsDeleteStoreAndPasswordResetRoutes() throws Exception {
        MockMvc prefsMvc = MockMvcBuilders.standaloneSetup(userPreferencesController).build();
        MockMvc storeMvc = MockMvcBuilders.standaloneSetup(storeController).build();
        MockMvc authMvc = MockMvcBuilders.standaloneSetup(authController).build();

        User user = User.builder().id("u-1").role(UserRole.STORE_MANAGER).build();
        when(authService.getCurrentUser()).thenReturn(user);
        when(userPreferencesService.getPreferences("u-1"))
                .thenReturn(new UserPreferencesResponse(List.of("s-1"), List.of()));
        when(userPreferencesService.saveAddress(eq("u-1"), any(Address.class)))
                .thenReturn(List.of(Address.builder().id("addr-1").city("Bengaluru").build()));

        prefsMvc.perform(get("/api/users/preferences"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.favoriteStoreIds[0]").value("s-1"));

        prefsMvc.perform(post("/api/users/addresses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"Home\",\"line1\":\"MG Rd\",\"city\":\"Bengaluru\",\"state\":\"Karnataka\",\"pincode\":\"560001\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value("addr-1"));

        when(storeService.getManagerAnalytics("u-1", 7))
                .thenReturn(ManagerAnalyticsResponse.builder().totalStores(1).totalOrders(4).build());
        storeMvc.perform(get("/api/stores/manager/analytics").param("days", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalOrders").value(4));

        storeMvc.perform(delete("/api/stores/s-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        verify(storeService).deleteStore("s-1", "u-1");

        authMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"manager@advayy.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        authMvc.perform(post("/api/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"oldPass123\",\"newPassword\":\"short\"}"))
                .andExpect(status().isBadRequest());

        when(authService.createAdminUser(any(CreateAdminRequest.class), eq("key-1")))
                .thenReturn(JwtResponse.builder().id("adm-1").email("admin@advayy.com").role("ADMIN").token("adm-jwt").build());
        authMvc.perform(post("/api/auth/create-admin")
                        .header("X-Admin-Setup-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Admin\",\"email\":\"admin@advayy.com\",\"password\":\"password123\",\"phone\":\"+919876543210\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ADMIN"));

        when(authService.createAdminUser(any(CreateAdminRequest.class), eq(null)))
                .thenThrow(new SecurityException("Admin creation requires an ADMIN Bearer token or a valid X-Admin-Setup-Key."));
        authMvc.perform(post("/api/auth/create-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Admin\",\"email\":\"admin@advayy.com\",\"password\":\"password123\",\"phone\":\"+919876543210\"}"))
                .andExpect(status().isForbidden());
    }
}

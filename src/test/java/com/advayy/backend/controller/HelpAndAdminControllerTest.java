package com.advayy.backend.controller;

import com.advayy.backend.dto.response.AdminDashboardResponse;
import com.advayy.backend.dto.response.HelpCenterResponse;
import com.advayy.backend.model.ComplaintStatus;
import com.advayy.backend.model.DeletedProfile;
import com.advayy.backend.model.HelpComplaint;
import com.advayy.backend.model.HelpGuide;
import com.advayy.backend.model.HelpItemType;
import com.advayy.backend.model.RiderBooking;
import com.advayy.backend.model.RiderBookingStatus;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.service.AdminService;
import com.advayy.backend.service.AuthService;
import com.advayy.backend.service.HelpService;
import com.advayy.backend.service.RiderBookingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class HelpAndAdminControllerTest {

    @Mock
    private HelpService helpService;

    @Mock
    private AdminService adminService;

    @Mock
    private AuthService authService;

    @Mock
    private RiderBookingService riderBookingService;

    @InjectMocks
    private HelpController helpController;

    @InjectMocks
    private AdminController adminController;

    @InjectMocks
    private RiderBookingController riderBookingController;

    @Test
    void helpEndpointsServeRoleGuidesAddShortcutAndSubmitComplaint() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(helpController).build();
        User admin = User.builder().id("adm-1").role(UserRole.ADMIN).build();
        when(authService.getCurrentUser()).thenReturn(admin);

        when(helpService.getHelpForRole(UserRole.ADMIN, null)).thenReturn(
                HelpCenterResponse.builder()
                        .role(UserRole.ADMIN)
                        .shortcuts(List.of(HelpGuide.builder().id("g1").title("Orders").type(HelpItemType.SHORTCUT).build()))
                        .instructions(List.of())
                        .build()
        );
        mvc.perform(get("/api/help"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.shortcuts[0].title").value("Orders"));

        when(helpService.addHelpShortcutOrInstruction(any(), eq(admin))).thenReturn(
                HelpGuide.builder().id("g2").title("Quick Cart").targetRole(UserRole.USER).type(HelpItemType.SHORTCUT).build()
        );
        mvc.perform(post("/api/help/shortcuts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetRole\":\"USER\",\"type\":\"SHORTCUT\",\"title\":\"Quick Cart\",\"summary\":\"Open cart\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Quick Cart"));

        when(helpService.submitComplaint(any(), eq(admin))).thenReturn(
                HelpComplaint.builder().id("c1").ticketNumber("ADV-123456").status(ComplaintStatus.OPEN).build()
        );
        mvc.perform(post("/api/help/complaints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Payment issue\",\"description\":\"Amount deducted but order failed.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ticketNumber").value("ADV-123456"));
    }

    @Test
    void adminEndpointsExposeDashboardDeletedProfilesAndComplaints() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(adminController).build();
        User admin = User.builder().id("adm-1").role(UserRole.ADMIN).build();

        when(adminService.getDashboardMetrics()).thenReturn(
                AdminDashboardResponse.builder().totalUsers(12).totalOrders(40).completedOrders(32).failedOrders(3).pendingOrders(5).build()
        );
        mvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalOrders").value(40))
                .andExpect(jsonPath("$.data.failedOrders").value(3));

        when(adminService.getDeletedProfiles(null)).thenReturn(
                List.of(DeletedProfile.builder().id("dp1").email("gone@advayy.com").role(UserRole.USER).build())
        );
        mvc.perform(get("/api/admin/deleted-profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].email").value("gone@advayy.com"));

        when(authService.getCurrentUser()).thenReturn(admin);
        when(helpService.updateComplaintStatus(eq("c1"), any(), eq(admin))).thenReturn(
                HelpComplaint.builder().id("c1").status(ComplaintStatus.RESOLVED).adminNote("Handled").build()
        );
        mvc.perform(patch("/api/admin/complaints/c1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\",\"adminNote\":\"Handled\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"));

        when(adminService.getAllRiderBookings(null, null)).thenReturn(
                List.of(RiderBooking.builder().id("rb1").bookingCode("RB-111222").durationHours(2).totalPrice(400.0).status(RiderBookingStatus.REQUESTED).build())
        );
        mvc.perform(get("/api/admin/rider-bookings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].totalPrice").value(400.0));
    }

    @Test
    void riderBookingEndpointsCreateAndExtendShifts() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(riderBookingController).build();
        User manager = User.builder().id("mgr-1").role(UserRole.STORE_MANAGER).build();
        when(authService.getCurrentUser()).thenReturn(manager);
        when(riderBookingService.createBooking(any(), eq(manager))).thenReturn(
                RiderBooking.builder().id("rb-1").bookingCode("RB-500600").durationHours(2).hourlyRate(200.0).totalPrice(400.0).status(RiderBookingStatus.REQUESTED).build()
        );

        mvc.perform(post("/api/rider-bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"storeId\":\"s1\",\"durationHours\":2,\"estimatedBulkOrders\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalPrice").value(400.0));

        when(riderBookingService.extendBooking("rb-1", 1, manager)).thenReturn(
                RiderBooking.builder().id("rb-1").durationHours(3).totalPrice(600.0).build()
        );
        mvc.perform(patch("/api/rider-bookings/rb-1/extend")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"extraHours\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalPrice").value(600.0));
    }
}

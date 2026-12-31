package com.advayy.backend.service;

import com.advayy.backend.dto.request.HelpComplaintRequest;
import com.advayy.backend.dto.request.HelpGuideRequest;
import com.advayy.backend.dto.request.UpdateComplaintStatusRequest;
import com.advayy.backend.dto.response.HelpCenterResponse;
import com.advayy.backend.model.ComplaintCategory;
import com.advayy.backend.model.ComplaintPriority;
import com.advayy.backend.model.ComplaintStatus;
import com.advayy.backend.model.HelpComplaint;
import com.advayy.backend.model.HelpGuide;
import com.advayy.backend.model.HelpItemType;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.repository.HelpComplaintRepository;
import com.advayy.backend.repository.HelpGuideRepository;
import com.advayy.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HelpServiceTest {

    @Mock
    private HelpGuideRepository helpGuideRepository;

    @Mock
    private HelpComplaintRepository helpComplaintRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private HelpService helpService;

    @Test
    void returnsRoleSpecificShortcutsInstructionsAndChatbotRoadmap() {
        when(helpGuideRepository.count()).thenReturn(2L);
        when(helpGuideRepository.findByTargetRoleAndActiveTrueOrderBySortOrderAscCreatedAtAsc(UserRole.USER))
                .thenReturn(List.of(
                        HelpGuide.builder()
                                .id("h1")
                                .targetRole(UserRole.USER)
                                .type(HelpItemType.SHORTCUT)
                                .title("Track Orders")
                                .shortcutLabel("My Orders")
                                .shortcutAction("CustomerOrders")
                                .active(true)
                                .build(),
                        HelpGuide.builder()
                                .id("h2")
                                .targetRole(UserRole.USER)
                                .type(HelpItemType.INSTRUCTION)
                                .title("Pickup Code Guide")
                                .steps(List.of("Show 4-digit code"))
                                .active(true)
                                .build()
                ));

        HelpCenterResponse response = helpService.getHelpForRole(UserRole.USER, UserRole.ADMIN);

        assertEquals(UserRole.USER, response.getRole());
        assertEquals(1, response.getShortcuts().size());
        assertEquals(1, response.getInstructions().size());
        assertFalse(response.getChatbotRoadmap().isEnabled());
        assertEquals(3, response.getChatbotRoadmap().getPhases().size());
    }

    @Test
    void restrictsStoreManagerFromCreatingDeliveryPartnerShortcuts() {
        User manager = User.builder().id("mgr-1").role(UserRole.STORE_MANAGER).build();
        HelpGuideRequest request = new HelpGuideRequest();
        request.setTargetRole(UserRole.DELIVERY_PARTNER);
        request.setTitle("Rider Shortcut");
        request.setSummary("Quick navigation");

        assertThrows(SecurityException.class, () -> helpService.addHelpShortcutOrInstruction(request, manager));
    }

    @Test
    void allowsAdminToAddHelpShortcutInstruction() {
        User admin = User.builder().id("adm-1").role(UserRole.ADMIN).build();
        HelpGuideRequest request = new HelpGuideRequest();
        request.setTargetRole(UserRole.DELIVERY_PARTNER);
        request.setType(HelpItemType.SHORTCUT);
        request.setTitle("Gate Alert Shortcut");
        request.setSummary("Notify buyer quickly at gate.");
        request.setShortcutLabel("Track Trip");
        request.setShortcutAction("TrackDelivery");
        when(helpGuideRepository.save(any(HelpGuide.class))).thenAnswer(inv -> inv.getArgument(0));

        HelpGuide saved = helpService.addHelpShortcutOrInstruction(request, admin);

        assertEquals(UserRole.DELIVERY_PARTNER, saved.getTargetRole());
        assertEquals(HelpItemType.SHORTCUT, saved.getType());
        assertEquals("TrackDelivery", saved.getShortcutAction());
        assertTrue(saved.getActive());
    }

    @Test
    void submitsComplaintNotifiesAdminsAndResolvesTicket() {
        User customer = User.builder()
                .id("u-1")
                .name("Lokesh")
                .email("user@advayy.com")
                .phone("+919876543210")
                .role(UserRole.USER)
                .build();
        User admin = User.builder().id("adm-1").role(UserRole.ADMIN).build();
        when(userRepository.findAll()).thenReturn(List.of(customer, admin));
        when(helpComplaintRepository.save(any(HelpComplaint.class))).thenAnswer(inv -> {
            HelpComplaint c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId("cmp-1");
            }
            return c;
        });

        HelpComplaintRequest request = new HelpComplaintRequest();
        request.setCategory(ComplaintCategory.ORDER_ISSUE);
        request.setPriority(ComplaintPriority.HIGH);
        request.setSubject("Missing milk pack");
        request.setDescription("Delivered order was missing 1 litre milk pack.");
        request.setRelatedOrderId("ord-123");

        HelpComplaint created = helpService.submitComplaint(request, customer);

        assertTrue(created.getTicketNumber().startsWith("ADV-"));
        assertEquals(ComplaintStatus.OPEN, created.getStatus());
        verify(notificationService).sendNotification(eq("adm-1"), any(), any(), any(), anyMap());

        when(helpComplaintRepository.findById("cmp-1")).thenReturn(Optional.of(created));
        UpdateComplaintStatusRequest resolveReq = new UpdateComplaintStatusRequest();
        resolveReq.setStatus(ComplaintStatus.RESOLVED);
        resolveReq.setAdminNote("Refunded ₹60 to UPI.");

        HelpComplaint resolved = helpService.updateComplaintStatus("cmp-1", resolveReq, admin);

        assertEquals(ComplaintStatus.RESOLVED, resolved.getStatus());
        assertEquals("adm-1", resolved.getResolvedBy());
        assertNotNull(resolved.getResolvedAt());
        verify(notificationService).sendNotification(eq("u-1"), any(), any(), any(), anyMap());
    }
}

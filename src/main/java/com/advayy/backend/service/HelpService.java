package com.advayy.backend.service;

import com.advayy.backend.dto.request.HelpComplaintRequest;
import com.advayy.backend.dto.request.HelpGuideRequest;
import com.advayy.backend.dto.request.UpdateComplaintStatusRequest;
import com.advayy.backend.dto.response.HelpCenterResponse;
import com.advayy.backend.model.AdminAuditLog;
import com.advayy.backend.model.ComplaintCategory;
import com.advayy.backend.model.ComplaintPriority;
import com.advayy.backend.model.ComplaintStatus;
import com.advayy.backend.model.HelpComplaint;
import com.advayy.backend.model.HelpGuide;
import com.advayy.backend.model.HelpItemType;
import com.advayy.backend.model.NotificationType;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.repository.AdminAuditLogRepository;
import com.advayy.backend.repository.HelpComplaintRepository;
import com.advayy.backend.repository.HelpGuideRepository;
import com.advayy.backend.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Service
public class HelpService {

    private static final SecureRandom TICKET_RANDOM = new SecureRandom();

    @Autowired
    private HelpGuideRepository helpGuideRepository;

    @Autowired
    private HelpComplaintRepository helpComplaintRepository;

    @Autowired(required = false)
    private UserRepository userRepository;

    @Autowired(required = false)
    private NotificationService notificationService;

    @Autowired(required = false)
    private AdminAuditLogRepository adminAuditLogRepository;

    /**
     * Returns active role-tailored shortcut and instruction guides plus the planned chatbot roadmap.
     */
    public HelpCenterResponse getHelpForRole(UserRole callerRole, UserRole requestedRole) {
        ensureDefaultHelpGuides();
        UserRole effectiveRole = (callerRole == UserRole.ADMIN && requestedRole != null)
                ? requestedRole
                : callerRole;

        List<HelpGuide> guides = helpGuideRepository
                .findByTargetRoleAndActiveTrueOrderBySortOrderAscCreatedAtAsc(effectiveRole);

        List<HelpGuide> shortcuts = guides.stream()
                .filter(g -> g.getType() == HelpItemType.SHORTCUT)
                .collect(Collectors.toList());

        List<HelpGuide> instructions = guides.stream()
                .filter(g -> g.getType() != HelpItemType.SHORTCUT)
                .collect(Collectors.toList());

        return HelpCenterResponse.builder()
                .role(effectiveRole)
                .shortcuts(shortcuts)
                .instructions(instructions)
                .chatbotRoadmap(buildChatbotRoadmap())
                .build();
    }

    public List<HelpGuide> getAllHelpGuides() {
        ensureDefaultHelpGuides();
        return helpGuideRepository.findAllByOrderByTargetRoleAscSortOrderAscCreatedAtAsc();
    }

    public HelpGuide addHelpShortcutOrInstruction(HelpGuideRequest request, User actor) {
        if (actor.getRole() != UserRole.ADMIN && actor.getRole() != UserRole.STORE_MANAGER) {
            throw new SecurityException("Only admins or store managers can add help instructions.");
        }
        if (actor.getRole() == UserRole.STORE_MANAGER
                && request.getTargetRole() != UserRole.USER
                && request.getTargetRole() != UserRole.STORE_MANAGER) {
            throw new SecurityException("Store managers can only add customer or store manager help items.");
        }

        HelpItemType type = request.getType() != null ? request.getType() : HelpItemType.SHORTCUT;
        List<String> normalizedSteps = normalizeSteps(request.getSteps());

        HelpGuide guide = HelpGuide.builder()
                .targetRole(request.getTargetRole())
                .type(type)
                .category(trimOrDefault(request.getCategory(), "General"))
                .title(request.getTitle().trim())
                .summary(request.getSummary().trim())
                .steps(normalizedSteps)
                .shortcutLabel(trimOrNull(request.getShortcutLabel()))
                .shortcutAction(trimOrNull(request.getShortcutAction()))
                .sortOrder(request.getSortOrder() != null ? request.getSortOrder() : 100)
                .active(request.getActive() == null || request.getActive())
                .createdBy(actor.getId())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        return helpGuideRepository.save(guide);
    }

    public HelpGuide updateHelpGuide(String id, HelpGuideRequest request, User actor) {
        if (actor.getRole() != UserRole.ADMIN) {
            throw new SecurityException("Only admins can modify help instructions.");
        }
        HelpGuide guide = helpGuideRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Help guide not found."));

        if (request.getTargetRole() != null) {
            guide.setTargetRole(request.getTargetRole());
        }
        if (request.getType() != null) {
            guide.setType(request.getType());
        }
        if (request.getCategory() != null) {
            guide.setCategory(trimOrDefault(request.getCategory(), "General"));
        }
        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            guide.setTitle(request.getTitle().trim());
        }
        if (request.getSummary() != null && !request.getSummary().isBlank()) {
            guide.setSummary(request.getSummary().trim());
        }
        if (request.getSteps() != null) {
            guide.setSteps(normalizeSteps(request.getSteps()));
        }
        if (request.getShortcutLabel() != null) {
            guide.setShortcutLabel(trimOrNull(request.getShortcutLabel()));
        }
        if (request.getShortcutAction() != null) {
            guide.setShortcutAction(trimOrNull(request.getShortcutAction()));
        }
        if (request.getSortOrder() != null) {
            guide.setSortOrder(request.getSortOrder());
        }
        if (request.getActive() != null) {
            guide.setActive(request.getActive());
        }
        guide.setUpdatedAt(Instant.now());
        return helpGuideRepository.save(guide);
    }

    public void deleteHelpGuide(String id, User actor) {
        if (actor.getRole() != UserRole.ADMIN) {
            throw new SecurityException("Only admins can delete help instructions.");
        }
        HelpGuide guide = helpGuideRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Help guide not found."));
        helpGuideRepository.delete(guide);
    }

    /**
     * Raises a support complaint on behalf of any authenticated role and notifies admins.
     */
    public HelpComplaint submitComplaint(HelpComplaintRequest request, User actor) {
        String subject = request.getSubject() == null ? "" : request.getSubject().trim();
        String description = request.getDescription() == null ? "" : request.getDescription().trim();
        if (subject.length() < 4) {
            throw new IllegalArgumentException("Please enter a subject of at least 4 characters.");
        }
        if (description.length() < 10) {
            throw new IllegalArgumentException("Please describe the issue with at least 10 characters.");
        }

        ComplaintCategory category = request.getCategory() != null ? request.getCategory() : ComplaintCategory.OTHER;
        ComplaintPriority priority = request.getPriority() != null ? request.getPriority() : ComplaintPriority.MEDIUM;

        HelpComplaint complaint = HelpComplaint.builder()
                .ticketNumber("ADV-" + (100000 + TICKET_RANDOM.nextInt(900000)))
                .userId(actor.getId())
                .userName(actor.getName())
                .userEmail(actor.getEmail())
                .userPhone(actor.getPhone())
                .userRole(actor.getRole())
                .category(category)
                .priority(priority)
                .subject(subject)
                .description(description)
                .relatedOrderId(trimOrNull(request.getRelatedOrderId()))
                .relatedStoreId(trimOrNull(request.getRelatedStoreId()))
                .status(ComplaintStatus.OPEN)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        HelpComplaint saved = helpComplaintRepository.save(complaint);
        notifyAdminsOfNewComplaint(saved);
        return saved;
    }

    public List<HelpComplaint> getMyComplaints(String userId) {
        return helpComplaintRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<HelpComplaint> getAllComplaints(ComplaintStatus status, ComplaintPriority priority, UserRole role) {
        return helpComplaintRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(c -> status == null || c.getStatus() == status)
                .filter(c -> priority == null || c.getPriority() == priority)
                .filter(c -> role == null || c.getUserRole() == role)
                .collect(Collectors.toList());
    }

    public HelpComplaint updateComplaintStatus(String complaintId, UpdateComplaintStatusRequest request, User admin) {
        if (admin.getRole() != UserRole.ADMIN) {
            throw new SecurityException("Only admins can update complaint status.");
        }
        HelpComplaint complaint = helpComplaintRepository.findById(complaintId)
                .orElseThrow(() -> new IllegalArgumentException("Complaint ticket not found."));

        if (request.getStatus() != null) {
            complaint.setStatus(request.getStatus());
            if (request.getStatus() == ComplaintStatus.RESOLVED || request.getStatus() == ComplaintStatus.CLOSED) {
                complaint.setResolvedBy(admin.getId());
                complaint.setResolvedAt(Instant.now());
            }
        }
        if (request.getPriority() != null) {
            complaint.setPriority(request.getPriority());
        }
        if (request.getAdminNote() != null) {
            complaint.setAdminNote(trimOrNull(request.getAdminNote()));
        }
        String creditNotice = "";
        if (request.getCreditAmount() != null && request.getCreditAmount() > 0 && userRepository != null && complaint.getUserId() != null) {
            double credit = Math.round(request.getCreditAmount() * 100.0) / 100.0;
            userRepository.findById(complaint.getUserId()).ifPresent(targetUser -> {
                double existing = targetUser.getWalletBalance() != null ? targetUser.getWalletBalance() : 0.0;
                targetUser.setWalletBalance(Math.round((existing + credit) * 100.0) / 100.0);
                userRepository.save(targetUser);
            });
            creditNotice = " ₹" + credit + " wallet credit issued.";
            String existingNote = complaint.getAdminNote();
            complaint.setAdminNote(existingNote != null && !existingNote.isBlank()
                    ? existingNote + " (₹" + credit + " wallet credit issued)"
                    : "₹" + credit + " goodwill wallet credit issued.");
        }
        complaint.setUpdatedAt(Instant.now());

        HelpComplaint saved = helpComplaintRepository.save(complaint);
        if (adminAuditLogRepository != null) {
            adminAuditLogRepository.save(AdminAuditLog.builder()
                    .actorId(admin.getId())
                    .actorEmail(admin.getEmail())
                    .action("UPDATE_COMPLAINT")
                    .targetType("COMPLAINT")
                    .targetId(saved.getTicketNumber())
                    .details("Status -> " + saved.getStatus().name() + creditNotice)
                    .createdAt(Instant.now())
                    .build());
        }
        if (notificationService != null && saved.getUserId() != null) {
            try {
                notificationService.sendNotification(
                        saved.getUserId(),
                        NotificationType.STATUS_UPDATE,
                        "Support Ticket " + saved.getTicketNumber() + " Updated",
                        "Your complaint \"" + saved.getSubject() + "\" is now " + saved.getStatus().name() + "." + creditNotice,
                        Map.of("ticketId", saved.getId(), "ticketNumber", saved.getTicketNumber(), "status", saved.getStatus().name())
                );
            } catch (Exception ex) {
                log.warn("Could not send ticket status notification: {}", ex.getMessage());
            }
        }
        return saved;
    }

    public void ensureDefaultHelpGuides() {
        if (helpGuideRepository.count() > 0) {
            return;
        }
        List<HelpGuide> defaults = new ArrayList<>();
        Instant now = Instant.now();

        // USER (Customer) shortcuts & instructions
        defaults.add(buildDefault(UserRole.USER, HelpItemType.SHORTCUT, "Orders", "Track My Orders", "Jump straight to active orders, live maps, and delivery PINs.", List.of("Open My Orders from the shortcut below.", "Tap Track Live Map or check your 4-digit delivery/pickup PIN."), "My Orders", "CustomerOrders", 1, now));
        defaults.add(buildDefault(UserRole.USER, HelpItemType.SHORTCUT, "Discovery", "Search Nearby Products", "Find stocked items across local stores within 2–20 km.", List.of("Tap Search Products.", "Enter item name to compare local store stock and discounts."), "Search Deals", "ProductSearch", 2, now));
        defaults.add(buildDefault(UserRole.USER, HelpItemType.SHORTCUT, "Account", "Saved Addresses & Radius", "Manage your home/work GPS pins and store search radius.", List.of("Open Profile.", "Select 2 km, 5 km, 10 km, or 20 km range or save delivery pins."), "Profile & Radius", "Profile", 3, now));
        defaults.add(buildDefault(UserRole.USER, HelpItemType.INSTRUCTION, "Fulfillment", "Self-Pickup Pass vs Home Delivery", "Avoid delivery fees with ₹0 Self-Pickup or verify doorstep handoffs safely.", List.of("In your Cart, toggle Self-Pickup (₹0 fee) or Doorstep Delivery.", "Show your 4-digit Pickup Code at the store counter or share your Delivery PIN only when the rider arrives.", "You can cancel active orders prior to dispatch from My Orders to restore store inventory."), null, null, 4, now));
        defaults.add(buildDefault(UserRole.USER, HelpItemType.INSTRUCTION, "Complaints", "Raising an Order or Payment Complaint", "Report missing items, late deliveries, or payment mismatches.", List.of("Tap Raise a Complaint on this Help screen.", "Select category (Order, Delivery, Payment) and include your Order ID.", "Track admin resolution updates directly inside My Complaints below."), null, null, 5, now));

        // STORE_MANAGER shortcuts & instructions
        defaults.add(buildDefault(UserRole.STORE_MANAGER, HelpItemType.SHORTCUT, "Catalog", "Manage Inventory & Starter SKUs", "Add products, apply discounts, or load 1-tap kirana starter batches.", List.of("Open Manage Products from your Store Dashboard.", "Use Starter SKU Batch to populate common staples in one tap."), "Manage Products", "ManageProducts", 1, now));
        defaults.add(buildDefault(UserRole.STORE_MANAGER, HelpItemType.SHORTCUT, "Orders", "Incoming Order Queue", "Confirm, pack, verify pickup codes, or hand off to delivery riders.", List.of("Open Order Management.", "Move orders from PLACED -> CONFIRMED -> PACKED -> READY_FOR_PICKUP."), "Store Orders", "OrderManagement", 2, now));
        defaults.add(buildDefault(UserRole.STORE_MANAGER, HelpItemType.SHORTCUT, "Store Setup", "Add or Update Store Location", "Update GPS coordinates, India state/city, or upload multiple store photos.", List.of("Open Store Registration from dashboard.", "Pin location using GPS or address lookup and upload up to multiple gallery images."), "Register Store", "StoreRegistration", 3, now));
        defaults.add(buildDefault(UserRole.STORE_MANAGER, HelpItemType.INSTRUCTION, "Operations", "Temporary Break Pause & Analytics", "Pause storefront availability briefly without losing your catalog.", List.of("Use Pause Store on the Store Dashboard to set a timed break.", "Switch between Today, 7d, and All analytics tabs to track revenue, completion rates, and low-stock SKUs."), null, null, 4, now));

        // DELIVERY_PARTNER shortcuts & instructions
        defaults.add(buildDefault(UserRole.DELIVERY_PARTNER, HelpItemType.SHORTCUT, "Dispatch", "Pending Queue & On-Duty Switch", "Go On Duty to accept deliveries or skip requests fairly.", List.of("Toggle On Duty at the top of Delivery Dashboard.", "Tap Accept to lock a trip or Skip to leave it open for other riders."), "Delivery Queue", "DeliveryDashboard", 1, now));
        defaults.add(buildDefault(UserRole.DELIVERY_PARTNER, HelpItemType.SHORTCUT, "Alerts", "Trip Alerts & Notifications", "Review dispatch alerts and customer notifications.", List.of("Open Alerts from the header bell.", "Use 1-tap At Store / At Gate presets inside active delivery tracking."), "View Alerts", "Notifications", 2, now));
        defaults.add(buildDefault(UserRole.DELIVERY_PARTNER, HelpItemType.INSTRUCTION, "Handoff", "Dual-Pin Navigation & 4-Digit Delivery PIN", "Complete store pickups and verified customer drop-offs without disputes.", List.of("Follow the Store -> Customer dual-pin polyline on Track Delivery.", "Keep GPS active so the customer sees live arrival updates.", "Enter the customer's 4-digit Delivery PIN on arrival to credit your earnings ledger."), null, null, 3, now));

        // ADMIN guide
        defaults.add(buildDefault(UserRole.ADMIN, HelpItemType.INSTRUCTION, "Governance", "Managing Role Help Shortcuts & Complaints", "Add mobile shortcuts and resolve support tickets from Advayy Command.", List.of("Use Help & Shortcuts in Advayy Command to publish role-scoped instructions.", "Monitor Complaints to assign priorities, add resolution notes, and close tickets."), null, null, 1, now));

        helpGuideRepository.saveAll(defaults);
    }

    private HelpGuide buildDefault(
            UserRole role,
            HelpItemType type,
            String category,
            String title,
            String summary,
            List<String> steps,
            String shortcutLabel,
            String shortcutAction,
            int sortOrder,
            Instant now) {
        return HelpGuide.builder()
                .targetRole(role)
                .type(type)
                .category(category)
                .title(title)
                .summary(summary)
                .steps(steps)
                .shortcutLabel(shortcutLabel)
                .shortcutAction(shortcutAction)
                .sortOrder(sortOrder)
                .active(true)
                .createdBy("system")
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private HelpCenterResponse.ChatbotEffortInfo buildChatbotRoadmap() {
        return HelpCenterResponse.ChatbotEffortInfo.builder()
                .enabled(false)
                .status("PLANNED — Guided Help & Complaint Tickets Active Now")
                .estimatedTotalEffort("8–11 engineering days")
                .phases(List.of(
                        HelpCenterResponse.ChatbotPhase.builder()
                                .phase("Phase 1: Rule-Based Intent Search & Order Status Cards")
                                .estimate("2–3 days")
                                .scope("Keyword intent matching over backend help guides + instant read-only order/delivery lookup.")
                                .build(),
                        HelpCenterResponse.ChatbotPhase.builder()
                                .phase("Phase 2: Role-Scoped LLM + RAG Assistant")
                                .estimate("4–5 days")
                                .scope("Grounded tool-calling assistant scoped strictly to caller role/records with PII masking and rate limits.")
                                .build(),
                        HelpCenterResponse.ChatbotPhase.builder()
                                .phase("Phase 3: Ticket Escalation & Regional Languages")
                                .estimate("2–3 days")
                                .scope("One-tap chat-to-complaint handoff, unresolved-query metrics in Advayy Command, and Hindi/regional support.")
                                .build()
                ))
                .build();
    }

    private void notifyAdminsOfNewComplaint(HelpComplaint complaint) {
        if (notificationService == null || userRepository == null) {
            return;
        }
        try {
            userRepository.findAll().stream()
                    .filter(u -> u.getRole() == UserRole.ADMIN)
                    .forEach(admin -> notificationService.sendNotification(
                            admin.getId(),
                            NotificationType.STATUS_UPDATE,
                            "New " + complaint.getPriority().name() + " Complaint (" + complaint.getTicketNumber() + ")",
                            complaint.getUserName() + " (" + complaint.getUserRole() + "): " + complaint.getSubject(),
                            Map.of("ticketId", complaint.getId(), "ticketNumber", complaint.getTicketNumber())
                    ));
        } catch (Exception ex) {
            log.warn("Could not notify admins of complaint {}: {}", complaint.getTicketNumber(), ex.getMessage());
        }
    }

    private List<String> normalizeSteps(List<String> steps) {
        if (steps == null) {
            return List.of();
        }
        return steps.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String trimOrDefault(String value, String fallback) {
        String trimmed = trimOrNull(value);
        return trimmed != null ? trimmed : fallback;
    }
}

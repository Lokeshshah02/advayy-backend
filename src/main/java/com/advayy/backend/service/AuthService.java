package com.advayy.backend.service;

import com.advayy.backend.dto.request.ChangePasswordRequest;
import com.advayy.backend.dto.request.CreateAdminRequest;
import com.advayy.backend.dto.request.LoginRequest;
import com.advayy.backend.dto.request.ResetPasswordRequest;
import com.advayy.backend.dto.request.SignUpRequest;
import com.advayy.backend.dto.request.UpdateProfileRequest;
import com.advayy.backend.dto.response.JwtResponse;
import com.advayy.backend.dto.response.UserProfileResponse;
import com.advayy.backend.model.Address;
import com.advayy.backend.model.DeletedProfile;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.repository.DeletedProfileRepository;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.StoreRepository;
import com.advayy.backend.repository.UserRepository;
import com.advayy.backend.security.JwtTokenProvider;
import com.advayy.backend.security.UserPrincipal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
public class AuthService {

    private static final SecureRandom RESET_CODE_RANDOM = new SecureRandom();

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired(required = false)
    private DeletedProfileRepository deletedProfileRepository;

    @Autowired(required = false)
    private StoreRepository storeRepository;

    @Autowired(required = false)
    private OrderRepository orderRepository;

    @Value("${advayy.admin.setup-key:}")
    private String adminSetupKey;

    public JwtResponse registerUser(SignUpRequest request) {
        if (request.getRole() == UserRole.ADMIN) {
            throw new IllegalArgumentException("Admin registration is restricted.");
        }
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new IllegalArgumentException("Email address already in use!");
        }

        // Map location coordinates
        GeoJsonPoint location = null;
        if (request.getLatitude() != null && request.getLongitude() != null) {
            location = new GeoJsonPoint(request.getLongitude(), request.getLatitude()); // GeoJSON Point uses (longitude, latitude) order!
        }

        // Map address
        Address address = null;
        if (request.getLine1() != null) {
            address = Address.builder()
                    .line1(request.getLine1())
                    .line2(request.getLine2())
                    .city(request.getCity())
                    .state(request.getState())
                    .pincode(request.getPincode())
                    .build();
        }

        User user = User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .phone(request.getPhone())
                .role(request.getRole())
                .address(address)
                .location(location)
                .createdAt(Instant.now())
                .build();

        User savedUser = userRepository.save(user);

        // Generate token immediately
        String token = tokenProvider.generateTokenFromUserId(savedUser.getId());

        return mapUserToJwtResponse(savedUser, token);
    }

    /**
     * Creates an ADMIN account when invoked by an existing ADMIN, with a matching X-Admin-Setup-Key,
     * or during one-time bootstrap when no ADMIN account exists in the database yet.
     */
    public JwtResponse createAdminUser(CreateAdminRequest request, String providedSetupKey) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean isAuthenticatedAdmin = authentication != null
                && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getPrincipal())
                && authentication.getAuthorities().stream()
                        .anyMatch(auth -> "ROLE_ADMIN".equals(auth.getAuthority()));

        boolean matchesSetupKey = adminSetupKey != null
                && !adminSetupKey.isBlank()
                && providedSetupKey != null
                && MessageDigest.isEqual(
                        adminSetupKey.trim().getBytes(StandardCharsets.UTF_8),
                        providedSetupKey.trim().getBytes(StandardCharsets.UTF_8));

        boolean isFirstAdminBootstrap = userRepository.countByRole(UserRole.ADMIN) == 0L;

        if (!isAuthenticatedAdmin && !matchesSetupKey && !isFirstAdminBootstrap) {
            throw new SecurityException(
                    "Admin creation requires an ADMIN Bearer token or a valid X-Admin-Setup-Key.");
        }

        String normalizedEmail = request.getEmail().trim();
        if (userRepository.findByEmail(normalizedEmail).isPresent()) {
            throw new IllegalArgumentException("Email address already in use!");
        }

        User admin = User.builder()
                .name(request.getName().trim())
                .email(normalizedEmail)
                .password(passwordEncoder.encode(request.getPassword()))
                .phone(request.getPhone().trim())
                .role(UserRole.ADMIN)
                .createdAt(Instant.now())
                .build();

        User savedAdmin = userRepository.save(admin);
        String token = tokenProvider.generateTokenFromUserId(savedAdmin.getId());
        return mapUserToJwtResponse(savedAdmin, token);
    }

    public JwtResponse authenticateUser(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = tokenProvider.generateToken(authentication);
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();

        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        return mapUserToJwtResponse(user, jwt);
    }

    public User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || "anonymousUser".equals(authentication.getPrincipal())) {
            throw new IllegalStateException("No authenticated user session found!");
        }
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        return userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new UsernameNotFoundException("User session is valid, but user document was not found!"));
    }

    public UserProfileResponse getCurrentUserProfile() {
        return toProfileResponse(getCurrentUser());
    }

    public UserProfileResponse updateCurrentUserProfile(UpdateProfileRequest request) {
        User user = getCurrentUser();
        String trimmedName = request.getName() == null ? "" : request.getName().trim();
        if (trimmedName.length() < 2 || trimmedName.length() > 100) {
            throw new IllegalArgumentException("Name must be between 2 and 100 characters.");
        }
        user.setName(trimmedName);

        if (request.getAvatar() != null) {
            String trimmedAvatar = request.getAvatar().trim();
            if (trimmedAvatar.isEmpty()) {
                user.setAvatar(null);
            } else {
                validateAvatarUrl(trimmedAvatar);
                user.setAvatar(trimmedAvatar);
            }
        }

        if (request.getPhone() != null) {
            String trimmedPhone = request.getPhone().trim();
            if (trimmedPhone.length() < 7) {
                throw new IllegalArgumentException("Phone number must be at least 7 digits.");
            }
            user.setPhone(trimmedPhone);
        }

        if (request.getLatitude() != null && request.getLongitude() != null) {
            double lat = request.getLatitude();
            double lon = request.getLongitude();
            if (!Double.isFinite(lat) || !Double.isFinite(lon)
                    || lat < -90.0 || lat > 90.0 || lon < -180.0 || lon > 180.0) {
                throw new IllegalArgumentException("Valid GPS coordinates are required.");
            }
            user.setLocation(new GeoJsonPoint(lon, lat));
        }

        User savedUser = userRepository.save(user);
        return toProfileResponse(savedUser);
    }

    public void changePassword(ChangePasswordRequest request) {
        User user = getCurrentUser();
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        String newPassword = request.getNewPassword() == null ? "" : request.getNewPassword();
        if (newPassword.length() < 8) {
            throw new IllegalArgumentException("New password must be at least 8 characters.");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    public void requestPasswordReset(String email) {
        String normalizedEmail = email == null ? "" : email.trim();
        userRepository.findByEmail(normalizedEmail).ifPresent(user -> {
            String code = String.format("%06d", 100000 + RESET_CODE_RANDOM.nextInt(900000));
            user.setPasswordResetCode(code);
            user.setPasswordResetExpiresAt(Instant.now().plus(Duration.ofMinutes(15)));
            userRepository.save(user);
            log.info("Generated password reset code for userId={}", user.getId());
        });
    }

    public void resetPassword(ResetPasswordRequest request) {
        String normalizedEmail = request.getEmail() == null ? "" : request.getEmail().trim();
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or reset code."));

        if (user.getPasswordResetCode() == null
                || user.getPasswordResetExpiresAt() == null
                || user.getPasswordResetExpiresAt().isBefore(Instant.now())
                || !user.getPasswordResetCode().equals(request.getCode().trim())) {
            throw new IllegalArgumentException("Invalid or expired password reset code.");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setPasswordResetCode(null);
        user.setPasswordResetExpiresAt(null);
        userRepository.save(user);
    }

    public void deleteCurrentAccount() {
        User user = getCurrentUser();
        archiveAndDeleteUser(user, "SELF", "User deleted account from mobile profile");
    }

    /**
     * Snapshots key user metrics into deleted_profiles before removing the active user document.
     */
    public void archiveAndDeleteUser(User user, String deletedBy, String reason) {
        if (deletedProfileRepository != null) {
            long ownedStoresCount = storeRepository != null
                    ? storeRepository.findAllByManagerId(user.getId()).size()
                    : 0L;
            long ordersCount = orderRepository != null
                    ? orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).size()
                    : 0L;

            DeletedProfile archived = DeletedProfile.builder()
                    .originalUserId(user.getId())
                    .name(user.getName())
                    .email(user.getEmail())
                    .phone(user.getPhone())
                    .role(user.getRole())
                    .avatar(user.getAvatar())
                    .address(user.getAddress())
                    .ownedStoresCount(ownedStoresCount)
                    .ordersCount(ordersCount)
                    .deletedBy(deletedBy != null ? deletedBy : "SYSTEM")
                    .reason(reason)
                    .accountCreatedAt(user.getCreatedAt())
                    .deletedAt(Instant.now())
                    .build();
            deletedProfileRepository.save(archived);
        }
        userRepository.delete(user);
    }

    private void validateAvatarUrl(String avatarUrl) {
        if (avatarUrl.startsWith("/api/files/")) {
            return;
        }
        try {
            URI uri = URI.create(avatarUrl);
            String scheme = uri.getScheme();
            if (uri.getHost() != null && ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
                return;
            }
        } catch (IllegalArgumentException ignored) {
            // Handled below with a clear validation message.
        }
        throw new IllegalArgumentException("Avatar must be a valid image URL.");
    }

    private UserProfileResponse toProfileResponse(User user) {
        Double latitude = user.getLocation() != null ? user.getLocation().getY() : null;
        Double longitude = user.getLocation() != null ? user.getLocation().getX() : null;

        return UserProfileResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .role(user.getRole())
                .avatar(user.getAvatar())
                .address(user.getAddress())
                .latitude(latitude)
                .longitude(longitude)
                .walletBalance(user.getWalletBalance() != null ? user.getWalletBalance() : 0.0)
                .build();
    }

    private JwtResponse mapUserToJwtResponse(User user, String token) {
        Double lat = user.getLocation() != null ? user.getLocation().getY() : null;
        Double lon = user.getLocation() != null ? user.getLocation().getX() : null;

        return JwtResponse.builder()
                .token(token)
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .role(user.getRole().name())
                .avatar(user.getAvatar())
                .address(user.getAddress())
                .latitude(lat)
                .longitude(lon)
                .walletBalance(user.getWalletBalance() != null ? user.getWalletBalance() : 0.0)
                .build();
    }
}

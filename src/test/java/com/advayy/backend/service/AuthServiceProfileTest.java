package com.advayy.backend.service;

import com.advayy.backend.dto.request.ChangePasswordRequest;
import com.advayy.backend.dto.request.CreateAdminRequest;
import com.advayy.backend.dto.request.ResetPasswordRequest;
import com.advayy.backend.dto.request.SignUpRequest;
import com.advayy.backend.dto.request.UpdateProfileRequest;
import com.advayy.backend.dto.response.JwtResponse;
import com.advayy.backend.dto.response.UserProfileResponse;
import com.advayy.backend.model.DeletedProfile;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.repository.DeletedProfileRepository;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.StoreRepository;
import com.advayy.backend.repository.UserRepository;
import com.advayy.backend.security.JwtTokenProvider;
import com.advayy.backend.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceProfileTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private DeletedProfileRepository deletedProfileRepository;

    @Mock
    private StoreRepository storeRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private JwtTokenProvider tokenProvider;

    @InjectMocks
    private AuthService authService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(User user) {
        UserPrincipal principal = UserPrincipal.create(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    }

    @Test
    void updatesNameAndAvatarForAnyRoleWithoutExposingPassword() {
        User user = User.builder()
                .id("u-manager")
                .name("Old Manager")
                .email("manager@advayy.com")
                .phone("+919999999999")
                .password("hashed-secret")
                .role(UserRole.STORE_MANAGER)
                .build();
        authenticateAs(user);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setName("  New Manager  ");
        request.setAvatar("http://10.0.2.2:8080/api/files/507f1f77bcf86cd799439011");
        request.setPhone("+919888888888");

        UserProfileResponse response = authService.updateCurrentUserProfile(request);

        assertEquals("New Manager", response.getName());
        assertEquals("+919888888888", response.getPhone());
        assertEquals("http://10.0.2.2:8080/api/files/507f1f77bcf86cd799439011", response.getAvatar());
        assertEquals(UserRole.STORE_MANAGER, response.getRole());
        verify(userRepository).save(user);
    }

    @Test
    void rejectsShortTrimmedName() {
        User user = User.builder()
                .id("u-delivery")
                .name("Partner")
                .email("delivery@advayy.com")
                .password("hashed-secret")
                .role(UserRole.DELIVERY_PARTNER)
                .build();
        authenticateAs(user);

        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setName("  A  ");

        assertThrows(IllegalArgumentException.class, () -> authService.updateCurrentUserProfile(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void rejectsUnsafeAvatarScheme() {
        User user = User.builder()
                .id("u-customer")
                .name("Customer")
                .email("user@advayy.com")
                .password("hashed-secret")
                .role(UserRole.USER)
                .build();
        authenticateAs(user);

        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setName("Customer Updated");
        request.setAvatar("javascript:alert(1)");

        assertThrows(IllegalArgumentException.class, () -> authService.updateCurrentUserProfile(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void clearsAvatarWhenBlankStringIsSubmitted() {
        User user = User.builder()
                .id("u-customer")
                .name("Customer")
                .email("user@advayy.com")
                .password("hashed-secret")
                .avatar("http://10.0.2.2:8080/api/files/507f1f77bcf86cd799439011")
                .role(UserRole.USER)
                .build();
        authenticateAs(user);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setName("Customer");
        request.setAvatar("   ");

        UserProfileResponse response = authService.updateCurrentUserProfile(request);

        assertNull(response.getAvatar());
        verify(userRepository).save(user);
    }

    @Test
    void changesAndResetsPasswordSafely() {
        User user = User.builder()
                .id("u-customer")
                .email("user@advayy.com")
                .password("encoded-old")
                .role(UserRole.USER)
                .build();
        authenticateAs(user);
        when(passwordEncoder.matches("oldPass123", "encoded-old")).thenReturn(true);
        when(passwordEncoder.encode("newPass123")).thenReturn("encoded-new");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        ChangePasswordRequest changeReq = new ChangePasswordRequest();
        changeReq.setCurrentPassword("oldPass123");
        changeReq.setNewPassword("newPass123");
        authService.changePassword(changeReq);
        assertEquals("encoded-new", user.getPassword());

        user.setPasswordResetCode("654321");
        user.setPasswordResetExpiresAt(Instant.now().plusSeconds(300));
        when(userRepository.findByEmail("user@advayy.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("resetPass99")).thenReturn("encoded-reset");

        ResetPasswordRequest resetReq = new ResetPasswordRequest();
        resetReq.setEmail("user@advayy.com");
        resetReq.setCode("654321");
        resetReq.setNewPassword("resetPass99");
        authService.resetPassword(resetReq);
        assertEquals("encoded-reset", user.getPassword());
        assertNull(user.getPasswordResetCode());
    }

    @Test
    void rejectsPublicAdminSignupAndArchivesDeletedProfile() {
        SignUpRequest adminReq = new SignUpRequest();
        adminReq.setEmail("bad@advayy.com");
        adminReq.setPassword("password123");
        adminReq.setRole(UserRole.ADMIN);
        assertThrows(IllegalArgumentException.class, () -> authService.registerUser(adminReq));

        User user = User.builder()
                .id("u-del")
                .name("Leaving User")
                .email("leave@advayy.com")
                .phone("+919876500000")
                .role(UserRole.USER)
                .createdAt(Instant.now().minusSeconds(3600))
                .build();
        authenticateAs(user);
        when(storeRepository.findAllByManagerId("u-del")).thenReturn(java.util.List.of());
        when(orderRepository.findByUserIdOrderByCreatedAtDesc("u-del")).thenReturn(java.util.List.of());

        authService.deleteCurrentAccount();

        verify(deletedProfileRepository).save(any(DeletedProfile.class));
        verify(userRepository).delete(user);
    }

    @Test
    void createsAdminForFirstBootstrapSetupKeyOrAuthenticatedAdminAndBlocksOtherwise() {
        CreateAdminRequest request = new CreateAdminRequest();
        request.setName("Ops Admin");
        request.setEmail("ops@advayy.com");
        request.setPassword("secretPass123");
        request.setPhone("+919800000000");

        when(passwordEncoder.encode("secretPass123")).thenReturn("hashed-pass");
        when(userRepository.findByEmail("ops@advayy.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId("adm-new");
            return u;
        });
        when(tokenProvider.generateTokenFromUserId("adm-new")).thenReturn("jwt-admin");

        // 1. First admin bootstrap allowed when 0 admins exist
        when(userRepository.countByRole(UserRole.ADMIN)).thenReturn(0L);
        JwtResponse first = authService.createAdminUser(request, null);
        assertEquals("ADMIN", first.getRole());
        assertEquals("jwt-admin", first.getToken());

        // 2. Subsequent unauthenticated attempt rejected when admin already exists
        when(userRepository.countByRole(UserRole.ADMIN)).thenReturn(1L);
        assertThrows(SecurityException.class, () -> authService.createAdminUser(request, null));

        // 3. Valid X-Admin-Setup-Key allowed
        ReflectionTestUtils.setField(authService, "adminSetupKey", "super-secret-setup");
        JwtResponse withKey = authService.createAdminUser(request, "super-secret-setup");
        assertEquals("ADMIN", withKey.getRole());
    }
}

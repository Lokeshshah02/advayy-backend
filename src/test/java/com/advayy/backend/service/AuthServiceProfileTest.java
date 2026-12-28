package com.advayy.backend.service;

import com.advayy.backend.dto.request.UpdateProfileRequest;
import com.advayy.backend.dto.response.UserProfileResponse;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.repository.UserRepository;
import com.advayy.backend.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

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

        UserProfileResponse response = authService.updateCurrentUserProfile(request);

        assertEquals("New Manager", response.getName());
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
}

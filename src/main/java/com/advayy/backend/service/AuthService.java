package com.advayy.backend.service;

import com.advayy.backend.dto.request.LoginRequest;
import com.advayy.backend.dto.request.SignUpRequest;
import com.advayy.backend.dto.request.UpdateProfileRequest;
import com.advayy.backend.dto.response.JwtResponse;
import com.advayy.backend.dto.response.UserProfileResponse;
import com.advayy.backend.model.Address;
import com.advayy.backend.model.User;
import com.advayy.backend.repository.UserRepository;
import com.advayy.backend.security.JwtTokenProvider;
import com.advayy.backend.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Instant;

@Service
public class AuthService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtTokenProvider tokenProvider;

    public JwtResponse registerUser(SignUpRequest request) {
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

        User savedUser = userRepository.save(user);
        return toProfileResponse(savedUser);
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
                .build();
    }
}

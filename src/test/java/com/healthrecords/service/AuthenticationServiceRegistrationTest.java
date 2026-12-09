package com.healthrecords.service;

import com.healthrecords.dto.RegisterRequest;
import com.healthrecords.model.User;
import com.healthrecords.model.UserRole;
import com.healthrecords.repository.UserRepository;
import com.healthrecords.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthenticationServiceRegistrationTest {

    @Test
    void publicRegistrationAlwaysCreatesPatientEvenIfRequestContainsAdminRole() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        JwtService jwtService = mock(JwtService.class);
        AuthenticationManager authenticationManager = mock(AuthenticationManager.class);

        when(userRepository.findByEmail("new.user@example.test")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("test-password")).thenReturn("encoded-password");
        when(jwtService.generateToken(any(User.class))).thenReturn("test-token");

        AuthenticationService service = new AuthenticationService(
                userRepository, passwordEncoder, jwtService, authenticationManager);

        RegisterRequest request = RegisterRequest.builder()
                .firstName("New")
                .lastName("User")
                .email("new.user@example.test")
                .password("test-password")
                .role(UserRole.ROLE_ADMIN)
                .build();

        service.register(request);

        org.mockito.ArgumentCaptor<User> captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals(UserRole.ROLE_PATIENT, captor.getValue().getRole());
    }
}

package com.payroll.reconciliation.service;

import com.payroll.reconciliation.dto.AuthDtos.AuthResponse;
import com.payroll.reconciliation.dto.AuthDtos.LoginRequest;
import com.payroll.reconciliation.dto.AuthDtos.RegisterRequest;
import com.payroll.reconciliation.entity.AppUser;
import com.payroll.reconciliation.entity.UserRole;
import com.payroll.reconciliation.repository.AppUserRepository;
import com.payroll.reconciliation.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AppUserRepository users;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, passwordEncoder, authenticationManager, jwtService);
    }

    @Test
    void registerSavesUserWithEncodedPasswordAndStandardRole() {
        when(users.existsByEmail("user@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret")).thenReturn("encoded-secret");
        when(users.save(any(AppUser.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken("user@example.com", UserRole.ROLE_USER.name())).thenReturn("jwt-token");

        AuthResponse response = service.register(new RegisterRequest("Test User", "user@example.com", "secret"));

        ArgumentCaptor<AppUser> savedUser = ArgumentCaptor.forClass(AppUser.class);
        verify(users).save(savedUser.capture());
        assertThat(savedUser.getValue().getFullName()).isEqualTo("Test User");
        assertThat(savedUser.getValue().getEmail()).isEqualTo("user@example.com");
        assertThat(savedUser.getValue().getPasswordHash()).isEqualTo("encoded-secret");
        assertThat(savedUser.getValue().getRole()).isEqualTo(UserRole.ROLE_USER);
        assertThat(response).isEqualTo(new AuthResponse("jwt-token", "user@example.com", "Test User", "ROLE_USER"));
    }

    @Test
    void registerRejectsAnEmailThatAlreadyExists() {
        when(users.existsByEmail("user@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterRequest("Test User", "user@example.com", "secret")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Email is already registered");

        verify(passwordEncoder, never()).encode(any());
        verify(users, never()).save(any(AppUser.class));
    }

    @Test
    void loginAuthenticatesCredentialsAndReturnsUserToken() {
        AppUser user = new AppUser();
        user.setFullName("Test User");
        user.setEmail("user@example.com");
        user.setRole(UserRole.ROLE_ADMIN);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(null);
        when(users.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(jwtService.generateToken("user@example.com", UserRole.ROLE_ADMIN.name())).thenReturn("admin-token");

        AuthResponse response = service.login(new LoginRequest("user@example.com", "secret"));

        assertThat(response).isEqualTo(new AuthResponse("admin-token", "user@example.com", "Test User", "ROLE_ADMIN"));
        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
    }
}
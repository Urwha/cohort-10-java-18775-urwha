package com.tenpearls.contactmanagement.auth;

import com.tenpearls.contactmanagement.auth.dto.RegisterRequest;
import com.tenpearls.contactmanagement.auth.service.AuthService;
import com.tenpearls.contactmanagement.common.exception.ConflictException;
import com.tenpearls.contactmanagement.user.dto.UserResponse;
import com.tenpearls.contactmanagement.user.entity.User;
import com.tenpearls.contactmanagement.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerStoresNormalizedInputAndHashedPassword() {
        when(passwordEncoder.encode("secret123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = authService.register(
                new RegisterRequest("  Urwha ", " Nisar", "  Urwha@Example.COM ", "", "secret123"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        User user = saved.getValue();
        assertThat(user.getFirstName()).isEqualTo("Urwha");
        assertThat(user.getLastName()).isEqualTo("Nisar");
        assertThat(user.getEmail()).isEqualTo("urwha@example.com");
        assertThat(user.getPhone()).isNull();
        assertThat(user.getPasswordHash()).isEqualTo("hashed");
        assertThat(response.email()).isEqualTo("urwha@example.com");
    }

    @Test
    void registerWithPhoneOnlySkipsEmailCheck() {
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = authService.register(
                new RegisterRequest("Urwha", "Nisar", null, "+923001234567", "secret123"));

        assertThat(response.phone()).isEqualTo("+923001234567");
        assertThat(response.email()).isNull();
        verify(userRepository, never()).existsByEmail(any());
    }

    @Test
    void duplicateEmailIsRejected() {
        when(userRepository.existsByEmail("taken@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Urwha", "Nisar", "Taken@example.com", null, "secret123")))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Email is already registered");
        verify(userRepository, never()).save(any());
    }

    @Test
    void duplicatePhoneIsRejected() {
        when(userRepository.existsByPhone("03001234567")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Urwha", "Nisar", null, "03001234567", "secret123")))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Phone number is already registered");
        verify(userRepository, never()).save(any());
    }
}

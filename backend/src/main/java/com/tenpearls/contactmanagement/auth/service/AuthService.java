package com.tenpearls.contactmanagement.auth.service;

import com.tenpearls.contactmanagement.auth.dto.RegisterRequest;
import com.tenpearls.contactmanagement.common.exception.ConflictException;
import com.tenpearls.contactmanagement.user.dto.UserResponse;
import com.tenpearls.contactmanagement.user.entity.User;
import com.tenpearls.contactmanagement.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * Creates an account. Duplicate email or phone gives a 409; the unique indexes on {@code users}
     * still catch two identical sign-ups racing each other.
     */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = request.email();
        String phone = request.phone();

        if (email != null && userRepository.existsByEmail(email)) {
            throw new ConflictException("Email is already registered");
        }
        if (phone != null && userRepository.existsByPhone(phone)) {
            throw new ConflictException("Phone number is already registered");
        }

        User user = userRepository.save(new User(request.firstName(), request.lastName(),
                email, phone, passwordEncoder.encode(request.password())));
        log.info("User registered, id={}", user.getId());
        return UserResponse.from(user);
    }
}

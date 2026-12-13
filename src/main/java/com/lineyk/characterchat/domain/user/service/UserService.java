package com.lineyk.characterchat.domain.user.service;

import com.lineyk.characterchat.domain.user.dto.LoginRequest;
import com.lineyk.characterchat.domain.user.dto.LoginResponse;
import com.lineyk.characterchat.domain.user.dto.NicknameChangeRequest;
import com.lineyk.characterchat.domain.user.dto.PasswordChangeRequest;
import com.lineyk.characterchat.domain.user.dto.SignupRequest;
import com.lineyk.characterchat.domain.user.dto.UserResponse;
import com.lineyk.characterchat.domain.user.entity.User;
import com.lineyk.characterchat.domain.user.event.UserSignedUpEvent;
import com.lineyk.characterchat.domain.user.repository.UserRepository;
import com.lineyk.characterchat.global.auth.jwt.JwtTokenProvider;
import com.lineyk.characterchat.global.error.CustomException;
import com.lineyk.characterchat.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher; 
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    @Transactional
    public UserResponse signup(SignupRequest request) {
        validDuplicatedEmail(request.email());
        User savedUser = userRepository.save(request.toEntity(passwordEncoder));
        eventPublisher.publishEvent(new UserSignedUpEvent(savedUser.getId(), savedUser.getEmail()));
        return UserResponse.from(savedUser);
    }

    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email()).orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new CustomException(ErrorCode.INVALID_PASSWORD);
        }

        JwtTokenProvider.TokenInfo tokenInfo = jwtTokenProvider.generateToken(user.getEmail());

        return LoginResponse.of(tokenInfo.accessToken(), user, tokenInfo.expirationDate());
    }

    public void validDuplicatedEmail(String email) {
        boolean isDuplicateEmail = userRepository.existsByEmail(email);
        if (isDuplicateEmail) throw new CustomException(ErrorCode.DUPLICATE_EMAIL);
    }

    @Transactional
    public UserResponse changeNickname(UUID userId, NicknameChangeRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));
        user.changeNickname(request.nickname());
        return UserResponse.from(user);
    }

    @Transactional
    public void changePassword(UUID userId, PasswordChangeRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new CustomException(ErrorCode.INVALID_PASSWORD);
        }

        user.changePassword(passwordEncoder.encode(request.newPassword()));
    }
}

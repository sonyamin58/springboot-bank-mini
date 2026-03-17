package com.sonyamin58.bankmini.api.service;

import com.sonyamin58.bankmini.api.controller.AuthController;
import com.sonyamin58.bankmini.api.dto.request.LoginRequest;
import com.sonyamin58.bankmini.api.dto.request.RegisterRequest;
import com.sonyamin58.bankmini.api.dto.response.AuthResponse;
import com.sonyamin58.bankmini.api.dto.response.JwtResponse;
import com.sonyamin58.bankmini.api.exception.UserAlreadyExistsException;
import com.sonyamin58.bankmini.api.model.Account;
import com.sonyamin58.bankmini.api.model.Transaction;
import com.sonyamin58.bankmini.api.model.User;
import com.sonyamin58.bankmini.api.repository.AccountRepository;
import com.sonyamin58.bankmini.api.repository.TransactionRepository;
import com.sonyamin58.bankmini.api.repository.UserRepository;
import com.sonyamin58.bankmini.api.service.pubsub.EmailProducerService;
import com.sonyamin58.bankmini.api.utils.Generator;
import com.sonyamin58.bankmini.api.utils.JwtUtil;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
public class AuthService {
    private static final Logger LOGGER = LoggerFactory.getLogger(AuthController.class);

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final UserDetailsService userDetailsService;
    private final Generator generator;
    private final EmailProducerService emailProducerService;
    private final LoginRateLimiter loginRateLimiter;

    public AuthService(UserRepository userRepository, AccountRepository accountRepository,
                       TransactionRepository transactionRepository, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager, JwtUtil jwtUtil,
                       UserDetailsService userDetailsService,
                       Generator generator, EmailProducerService emailProducerService,
                       LoginRateLimiter loginRateLimiter) {
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
        this.userDetailsService = userDetailsService;
        this.generator = generator;
        this.emailProducerService = emailProducerService;
        this.loginRateLimiter = loginRateLimiter;
    }

    @Transactional
    public AuthResponse register(RegisterRequest registerRequest) {
        if (userRepository.existsByUsername(registerRequest.getUsername())) {
            throw new UserAlreadyExistsException("Username already taken.");
        }
        if (userRepository.existsByEmail(registerRequest.getEmail())) {
            throw new UserAlreadyExistsException("Email already registered.");
        }

        User user = new User();
        user.setUsername(registerRequest.getUsername());
        user.setPassword(passwordEncoder.encode(registerRequest.getPassword()));
        user.setEmail(registerRequest.getEmail());
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);

        Account account = new Account();
        account.setUser(user);
        account.setAccountNumber(generator.generateUniqueAccountNumber());
        account.setBalance(BigDecimal.ZERO);
        account.setCurrency("IDR");
        account.setCreatedAt(LocalDateTime.now());
        account.setUpdatedAt(LocalDateTime.now());
        accountRepository.save(account);

        // Link account to user (important for UserDetails lookup)
        user.setAccount(account);
        userRepository.save(user);

        Transaction transaction = new Transaction();
        transaction.setAccount(account);
        transaction.setAmount(BigDecimal.ZERO);
        transaction.setType(Transaction.TransactionType.CREDIT);
        transaction.setInfo(Transaction.TransactionInfo.REGISTER);
        transaction.setStatus(Transaction.TransactionStatus.SUCCESS);
        transaction.setTransactionDate(LocalDateTime.now());
        transaction.setDescription("Account created.");
        transactionRepository.save(transaction);

        // --- NEW: Send registration email asynchronously ---
        emailProducerService.sendRegistrationEmail(registerRequest.getEmail(), registerRequest.getUsername());

        return new AuthResponse(
                user.getUsername(),
                user.getIsVerified(),
                user.getCreatedAt(),
                user.getUpdatedAt(),
                "Registration successful"
        );
    }

    public JwtResponse login(LoginRequest loginRequest) {
        LOGGER.info("AuthService login request: {}", loginRequest);
        loginRateLimiter.checkAndConsume(loginRequest.getUsername());
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        loginRequest.getUsername(),
                        loginRequest.getPassword()
                )
        );
        final UserDetails userDetails = userDetailsService.loadUserByUsername(loginRequest.getUsername());
        LOGGER.info("AuthService login userDetails: {}", userDetails);

        User user = userRepository.findByUsername(loginRequest.getUsername())
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + loginRequest.getUsername()));

        final String accessToken = jwtUtil.generateAccessToken(userDetails, user.getId().toString());
        LOGGER.info("AuthService login accessToken: {}", accessToken);
        final String refreshToken = jwtUtil.generateRefreshToken(userDetails, user.getId().toString());
        LOGGER.info("AuthService login refreshToken: {}", refreshToken);
        final Long expiresIn = jwtUtil.getJwtExpiryInMillis(accessToken);
        return new JwtResponse(
                accessToken,
                refreshToken,
                expiresIn
        );
    }

    public JwtResponse refresh(String refreshToken) {
        String username = jwtUtil.extractUsername(refreshToken);
        UserDetails userDetails = userDetailsService.loadUserByUsername(username);
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

        if (jwtUtil.validateToken(refreshToken, userDetails)) {
            final String newAccessToken = jwtUtil.generateAccessToken(userDetails, user.getId().toString());
            final Long expiresIn = jwtUtil.getJwtExpiryInMillis(newAccessToken);

            return new JwtResponse(
                    newAccessToken,
                    refreshToken,
                    expiresIn
                    );
        } else {
            throw new RuntimeException("Invalid or expired refresh token");
        }
    }
}

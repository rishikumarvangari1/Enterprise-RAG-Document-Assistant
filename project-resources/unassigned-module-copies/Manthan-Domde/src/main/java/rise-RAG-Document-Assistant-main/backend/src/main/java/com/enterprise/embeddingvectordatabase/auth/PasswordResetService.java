package com.enterprise.embeddingvectordatabase.auth;

import com.enterprise.embeddingvectordatabase.repository.PasswordResetTokenRepository;
import com.enterprise.embeddingvectordatabase.repository.PasswordResetTokenRepository.ResetToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class PasswordResetService {

    private static final Logger logger =
            LoggerFactory.getLogger(PasswordResetService.class);

    private static final String GENERIC_MESSAGE =
            "If an account exists for that email, password recovery instructions will be sent.";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final JdbcTemplate jdbcTemplate;
    private final String frontendBaseUrl;
    private final String senderAddress;

    @Autowired
    public PasswordResetService(
            UserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            ObjectProvider<JavaMailSender> mailSenderProvider,
            JdbcTemplate jdbcTemplate,
            @Value("${app.frontend.base-url:http://localhost:3000}") String frontendBaseUrl,
            @Value("${app.mail.from:}") String senderAddress) {
        this(
                userRepository,
                tokenRepository,
                passwordEncoder,
                mailSenderProvider != null ? mailSenderProvider.getIfAvailable() : null,
                jdbcTemplate,
                frontendBaseUrl,
                senderAddress
        );
    }

    public PasswordResetService(
            UserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            JavaMailSender mailSender,
            JdbcTemplate jdbcTemplate,
            @Value("${app.frontend.base-url:http://localhost:3000}") String frontendBaseUrl,
            @Value("${app.mail.from:}") String senderAddress) {

        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        this.jdbcTemplate = jdbcTemplate;
        this.frontendBaseUrl = frontendBaseUrl.replaceAll("/+$", "");
        this.senderAddress = senderAddress;
    }

    @Transactional
    public PasswordResetResponse requestPasswordReset(String suppliedEmail) {

        if (suppliedEmail == null || suppliedEmail.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Email is required.");
        }

        String email = suppliedEmail.trim().toLowerCase(Locale.ROOT);
        var optionalUser = userRepository.findByEmail(email);

        if (optionalUser.isEmpty() || !optionalUser.get().enabled()) {
            return new PasswordResetResponse(true, GENERIC_MESSAGE);
        }

        AppUser user = optionalUser.get();

        if (tokenRepository.hasRecentRequest(user.id())) {
            return new PasswordResetResponse(true, GENERIC_MESSAGE);
        }

        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);

        String rawToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        String tokenHash = sha256(rawToken);

        tokenRepository.invalidateOutstandingTokens(user.id());
        tokenRepository.create(user.id(), tokenHash);

        String resetUrl = frontendBaseUrl
                + "/reset-password?token=" + rawToken;

        if (mailSender == null) {
            tokenRepository.invalidateOutstandingTokens(user.id());
            logger.info("Optional SMTP mail sender is not configured; password reset email skipped for user {}", user.id());
            return new PasswordResetResponse(true, GENERIC_MESSAGE);
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(user.email());
            message.setSubject("Password reset - Enterprise RAG Document Assistant");

            if (senderAddress != null && !senderAddress.isBlank()) {
                message.setFrom(senderAddress);
            }

            message.setText(
                    "A password reset was requested for your account.\n\n"
                    + "Open this link to choose a new password:\n"
                    + resetUrl
                    + "\n\nThis link expires in 15 minutes and can only be used once.\n"
                    + "If you did not request this, ignore this email."
            );

            mailSender.send(message);

        } catch (MailException exception) {
            tokenRepository.invalidateOutstandingTokens(user.id());
            logger.warn(
                    "Password reset email delivery failed for internal user id {}",
                    user.id()
            );
        }

        return new PasswordResetResponse(true, GENERIC_MESSAGE);
    }

    @Transactional
    public PasswordResetResponse resetPassword(
            String rawToken, String newPassword) {

        validateNewPassword(newPassword);

        if (rawToken == null || rawToken.isBlank()
                || rawToken.length() > 256) {
            throw invalidToken();
        }

        String tokenHash = sha256(rawToken);

        ResetToken resetToken = tokenRepository
                .findValidForUpdate(tokenHash)
                .orElseThrow(this::invalidToken);

        String passwordHash = passwordEncoder.encode(newPassword);

        int updated = jdbcTemplate.update(
                """
                UPDATE app_users
                SET password_hash = ?
                WHERE id = ? AND enabled = TRUE
                """,
                passwordHash,
                resetToken.userId()
        );

        if (updated != 1) {
            throw invalidToken();
        }

        tokenRepository.markUsed(resetToken.id());
        tokenRepository.invalidateOtherTokens(
                resetToken.userId(), resetToken.id());

        return new PasswordResetResponse(
                true,
                "Password reset successfully. You can now log in with your new password."
        );
    }

    private void validateNewPassword(String password) {
        if (password == null
                || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must contain at least 12 characters and no more than 72 UTF-8 bytes."
            );
        }
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 is unavailable.", exception);
        }
    }

    private ResponseStatusException invalidToken() {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "The password reset link is invalid, expired, or already used."
        );
    }
}
package com.problemspace.auth;

import java.nio.charset.StandardCharsets;

import com.problemspace.common.InvalidFieldException;
import com.problemspace.user.User;
import com.problemspace.user.UserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class SignupService {

    /** bcrypt can't hash more than this. One emoji or accented letter takes several bytes. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public SignupService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Saves first and lets the unique indexes object, instead of asking "is this name taken?" beforehand.
     * Two people signing up at the same moment could both be told "no" by such a check.
     */
    public User signUp(SignupRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "password", "is too long");
        }
        var user = new User(request.email(), request.username(), passwordEncoder.encode(request.password()));
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            if (e.getCause() instanceof ConstraintViolationException violation) {
                if ("users_email_key".equals(violation.getConstraintName())) {
                    throw new InvalidFieldException(HttpStatus.CONFLICT, "email", "already has an account");
                }
                if ("users_username_key".equals(violation.getConstraintName())) {
                    throw new InvalidFieldException(HttpStatus.CONFLICT, "username", "is already taken");
                }
            }
            throw e;
        }
    }
}

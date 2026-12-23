package com.problemspace.user;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One row of the users table. */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String email;

    private String username;

    private String passwordHash;

    /** Stored as the text "USER" or "MODERATOR", not as a number that breaks if the enum is reordered. */
    @Enumerated(EnumType.STRING)
    private Role role;

    /** Null while the account is active. */
    private Instant disabledAt;

    protected User() {
    }

    /** Everyone starts as an ordinary user. Nothing in a sign-up request can change that. */
    public User(String email, String username, String passwordHash) {
        this.email = email;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = Role.USER;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public boolean isDisabled() {
        return disabledAt != null;
    }
}

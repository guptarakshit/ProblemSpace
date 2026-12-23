package com.problemspace.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The body of POST /api/auth/signup. It has no role field, so nobody can ask to be a moderator. */
public record SignupRequest(
        @NotBlank @Email @Size(max = 254)
        String email,

        @NotNull
        @Pattern(regexp = "[A-Za-z0-9_]{3,30}", message = "must be 3 to 30 letters, digits or underscores")
        String username,

        @NotNull @Size(min = 8, message = "must be at least 8 characters")
        String password) {

    /** Keeps the password out of logs: a record's default toString would print it. */
    @Override
    public String toString() {
        return "SignupRequest[username=" + username + "]";
    }
}

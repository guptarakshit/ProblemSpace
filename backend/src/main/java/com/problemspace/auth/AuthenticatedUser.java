package com.problemspace.auth;

import com.problemspace.user.Role;
import com.problemspace.user.User;
import org.springframework.security.core.authority.AuthorityUtils;

/**
 * The logged-in person, as Spring Security remembers them in the session.
 * Controllers receive it with @AuthenticationPrincipal.
 */
public class AuthenticatedUser extends org.springframework.security.core.userdetails.User {

    private final Long id;
    private final Role role;

    public AuthenticatedUser(User user) {
        super(user.getUsername(), user.getPasswordHash(),
                !user.isDisabled(), // enabled: Spring refuses the login when this is false
                true, true, true,   // account not expired, password not expired, account not locked
                // hasRole("MODERATOR") looks for an authority called "ROLE_MODERATOR".
                AuthorityUtils.createAuthorityList("ROLE_" + user.getRole()));
        this.id = user.getId();
        this.role = user.getRole();
    }

    public Long getId() {
        return id;
    }

    public Role getRole() {
        return role;
    }
}

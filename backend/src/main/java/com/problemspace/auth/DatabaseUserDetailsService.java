package com.problemspace.auth;

import com.problemspace.user.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Tells Spring Security where our users are. Spring compares the password itself. */
@Service
public class DatabaseUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public DatabaseUserDetailsService(UserRepository users) {
        this.users = users;
    }

    /** Spring calls the login name "username". Ours is the email address. */
    @Override
    public UserDetails loadUserByUsername(String email) {
        return users.findByEmail(email.strip())
                .map(AuthenticatedUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("No account with this email"));
    }
}

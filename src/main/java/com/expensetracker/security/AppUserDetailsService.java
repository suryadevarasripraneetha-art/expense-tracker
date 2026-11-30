package com.expensetracker.security;

import com.expensetracker.user.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Tells Spring Security how to load a user at login: by email, from our database.
 * DaoAuthenticationProvider calls this, then compares the password hash.
 */
@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public AppUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return userRepository.findByEmail(email)
                .map(AppUserDetails::new)
                // Spring turns this into a generic "bad credentials" error, so attackers
                // can't tell whether an email is registered (no "user enumeration").
                .orElseThrow(() -> new UsernameNotFoundException("No account for " + email));
    }
}

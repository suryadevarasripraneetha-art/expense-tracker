package com.expensetracker.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * Database access for users. Spring Data generates the implementation at startup.
 * JpaRepository already gives us: save, findById, findAll, deleteById, count, ...
 */
public interface UserRepository extends JpaRepository<User, Long> {

    /** Login: find the account for an email, ignoring upper/lower case. */
    @Query("select u from User u where lower(u.email) = lower(:email)")
    Optional<User> findByEmail(@Param("email") String email);

    /** Signup: is this email already registered? */
    @Query("select count(u) > 0 from User u where lower(u.email) = lower(:email)")
    boolean existsByEmail(@Param("email") String email);
}
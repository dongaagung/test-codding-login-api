package com.example.loginapi.user;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    Optional<User> findByEmail(String email);

    /**
     * Counts a failed login in one atomic UPDATE, so parallel requests cannot lose increments.
     * When the count reaches {@code maxAttempts}, the account is locked and the counter starts over.
     * SQL evaluates every right-hand side against the row's old values.
     */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("""
            update User u set
                u.failedLoginAttempts = case when u.failedLoginAttempts + 1 >= :maxAttempts then 0
                                             else u.failedLoginAttempts + 1 end,
                u.lockedUntil = case when u.failedLoginAttempts + 1 >= :maxAttempts then :lockUntil
                                     else u.lockedUntil end
            where u.id = :id
            """)
    void recordFailedLogin(@Param("id") Long id,
                           @Param("maxAttempts") int maxAttempts,
                           @Param("lockUntil") Instant lockUntil);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update User u set u.failedLoginAttempts = 0, u.lockedUntil = null where u.id = :id")
    void resetFailedLogins(@Param("id") Long id);
}

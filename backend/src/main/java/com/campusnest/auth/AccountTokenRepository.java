package com.campusnest.auth;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountTokenRepository extends JpaRepository<AccountToken, Long> {

    Optional<AccountToken> findByTokenHashAndPurpose(String tokenHash, AccountToken.Purpose purpose);

    long countByUserIdAndPurposeAndCreatedAtAfter(Long userId, AccountToken.Purpose purpose, Instant after);

    List<AccountToken> findByUserIdAndPurposeAndUsedAtIsNull(Long userId, AccountToken.Purpose purpose);
}

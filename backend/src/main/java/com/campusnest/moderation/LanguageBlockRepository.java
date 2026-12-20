package com.campusnest.moderation;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LanguageBlockRepository extends JpaRepository<LanguageBlock, Long> {

    List<LanguageBlock> findByUserIdInAndCreatedAtAfterOrderByCreatedAtDesc(Collection<Long> userIds, Instant since);

    /** Users with refused texts since the given time, most refusals first: [userId, count]. */
    @Query("""
            select b.userId, count(b) from LanguageBlock b
            where b.createdAt > :since
            group by b.userId
            order by count(b) desc, max(b.createdAt) desc
            """)
    List<Object[]> countByUserSince(Instant since);

    long countByUserIdAndCreatedAtAfter(Long userId, Instant since);
}

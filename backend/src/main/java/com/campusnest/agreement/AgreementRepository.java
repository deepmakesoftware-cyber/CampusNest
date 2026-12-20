package com.campusnest.agreement;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AgreementRepository extends JpaRepository<Agreement, Long> {

    Optional<Agreement> findByHouseholdId(Long householdId);

    /** The agreement between exactly these two students that is not tied to a household. */
    @Query("""
            select a from Agreement a join a.parties p1 join a.parties p2
            where a.household is null and p1.id = :a and p2.id = :b and size(a.parties) = 2
            """)
    Optional<Agreement> findPair(Long a, Long b);

    @Query("select a from Agreement a join a.parties p where p.id = :userId order by a.updatedAt desc")
    List<Agreement> findByParty(Long userId);
}

package com.coworkhub.persistence.repository;

import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.enums.MemberStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<Member, Long> {

    @Override
    @EntityGraph(attributePaths = {"plan", "userAccount"})
    Optional<Member> findById(Long id);

    @EntityGraph(attributePaths = {"plan", "userAccount"})
    @Query("""
            SELECT m FROM Member m
            WHERE (:name IS NULL OR LOWER(m.fullName) LIKE LOWER(CONCAT('%', :name, '%')))
              AND (:status IS NULL OR m.status = :status)
            ORDER BY m.id ASC
            """)
    List<Member> findByFilters(@Param("name") String name, @Param("status") MemberStatus status);

    boolean existsByDocumentNumber(String documentNumber);

    boolean existsByDocumentNumberIgnoreCase(String documentNumber);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByPlanId(Long planId);
}

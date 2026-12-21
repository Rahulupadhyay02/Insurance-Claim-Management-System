package com.rahul.insurance.repository;

import com.rahul.insurance.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    /** Demo data only: give seeded history realistic timestamps. */
    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE AuditLog a SET a.createdAt = :when WHERE a.entityType = 'Claim' AND a.entityId = :id AND a.action = :action")
    void backdate(@Param("id") Long id, @Param("action") String action, @Param("when") java.time.LocalDateTime when);

    List<AuditLog> findByEntityTypeAndEntityIdOrderByCreatedAtAsc(String entityType, Long entityId);

    @Query("""
        SELECT a FROM AuditLog a
        WHERE (:action IS NULL OR a.action = :action)
          AND (:actor IS NULL OR LOWER(a.actor) LIKE LOWER(CONCAT('%', :actor, '%')))
        ORDER BY a.createdAt DESC
        """)
    Page<AuditLog> search(@Param("action") String action, @Param("actor") String actor, Pageable pageable);
}

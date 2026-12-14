package com.pharmastock.repository;

import com.pharmastock.entity.ActivityLog;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {
    List<ActivityLog> findTop8ByOrderByIdDesc();

    @Query("select a from ActivityLog a where a.createdAt >= :from and a.createdAt < :to "
            + "and (lower(a.description) like lower(concat('%', :q, '%')) or lower(coalesce(a.username,'')) like lower(concat('%', :q, '%')) "
            + "or lower(a.action) like lower(concat('%', :q, '%'))) order by a.id desc")
    List<ActivityLog> search(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                             @Param("q") String q, Pageable pageable);
}

package com.sarthi.mapping.repository;

import com.sarthi.mapping.entity.MappingAudit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MappingAuditRepository extends JpaRepository<MappingAudit, Long> {

    /** Filters are optional: blank category / entity match everything. */
    @Query("""
        SELECT a FROM MappingAudit a
        WHERE (:category = '' OR a.category = :category)
          AND (:entity = '' OR a.entityA = :entity OR a.entityB = :entity)
        ORDER BY a.changedAt DESC, a.id DESC
    """)
    Page<MappingAudit> search(@Param("category") String category, @Param("entity") String entity, Pageable pageable);

    /** Change marker: every mapping save / deactivate adds an audit row, so a new max id means the data changed. */
    @Query("SELECT COALESCE(MAX(a.id), 0) FROM MappingAudit a")
    long latestId();

    /** History of one entity in one category, newest first (e.g. all CM changes of IE user 123). */
    List<MappingAudit> findTop50ByCategoryAndEntityBOrderByChangedAtDescIdDesc(String category, String entityB);
}

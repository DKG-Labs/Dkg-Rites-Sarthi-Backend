package com.sarthi.repository.processmaterial;

import com.sarthi.entity.processmaterial.ProcessIcEdit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface ProcessIcEditRepository extends JpaRepository<ProcessIcEdit, Long> {
    @org.springframework.data.jpa.repository.Query(value = """
            SELECT * FROM process_ic_edit
            WHERE ic_number = :icNumber
               OR REGEXP_SUBSTR(ic_number, '(ER|EP|EF|SF|RPP|RPF|RDP|RDF)-[0-9]+') = :icNumber
               OR ic_number LIKE CONCAT('%/', :icNumber, '/%')
               OR ic_number LIKE CONCAT('%', :icNumber, '%')
               OR :icNumber LIKE CONCAT('%', ic_number, '%')
            ORDER BY id DESC LIMIT 1
            """, nativeQuery = true)
    Optional<ProcessIcEdit> findByIcNumber(@org.springframework.data.repository.query.Param("icNumber") String icNumber);

    @Modifying
    @Query(value = """
            UPDATE process_ic_edit
            SET created_at = :newDateTime
            WHERE ic_number = :callNo OR ic_number LIKE CONCAT('%/', :callNo, '/%')
            """, nativeQuery = true)
    int updateCreatedAtByCallNo(
            @Param("callNo") String callNo,
            @Param("newDateTime") LocalDateTime newDateTime);

    @Query(value = """
            SELECT ic_number, created_at FROM process_ic_edit
            WHERE ic_number = :callNo OR ic_number LIKE CONCAT('%/', :callNo, '/%')
            ORDER BY id DESC LIMIT 1
            """, nativeQuery = true)
    java.util.List<Object[]> findIcNumberAndCreatedAtByCallNo(@Param("callNo") String callNo);

    /** Move rows saved under an old IC number to the new one (IC number follows the reassigned IE). */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("UPDATE ProcessIcEdit e SET e.icNumber = :newNo WHERE e.icNumber = :oldNo")
    int renameIcNumber(@org.springframework.data.repository.query.Param("oldNo") String oldNo,
                       @org.springframework.data.repository.query.Param("newNo") String newNo);
}

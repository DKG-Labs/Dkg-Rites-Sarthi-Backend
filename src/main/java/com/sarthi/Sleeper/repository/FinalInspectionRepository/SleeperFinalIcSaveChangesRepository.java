package com.sarthi.Sleeper.repository.FinalInspectionRepository;

import com.sarthi.Sleeper.entity.FinalInspection.SleeperFinalIcSaveChanges;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SleeperFinalIcSaveChangesRepository extends JpaRepository<SleeperFinalIcSaveChanges, Long> {

    @Query(value = """
            SELECT * FROM sleeper_final_ic_save_changes
            WHERE ic_number = :icNumber
               OR REGEXP_SUBSTR(ic_number, '(ER|EP|EF|SF|RPP|RPF|RDP|RDF)-[0-9]+') = :icNumber
               OR ic_number LIKE CONCAT('%/', :icNumber, '/%')
               OR ic_number LIKE CONCAT('%', :icNumber, '%')
               OR :icNumber LIKE CONCAT('%', ic_number, '%')
            ORDER BY id DESC
            """, nativeQuery = true)
    List<SleeperFinalIcSaveChanges> findAllByIcNumberFlexible(@Param("icNumber") String icNumber);

    default Optional<SleeperFinalIcSaveChanges> findByIcNumber(String icNumber) {
        if (icNumber == null || icNumber.trim().isEmpty()) {
            return Optional.empty();
        }
        List<SleeperFinalIcSaveChanges> list = findAllByIcNumberFlexible(icNumber);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    /** Move rows saved under an old IC number to the new one (IC number follows the reassigned IE). */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("UPDATE SleeperFinalIcSaveChanges e SET e.icNumber = :newNo WHERE e.icNumber = :oldNo")
    int renameIcNumber(@org.springframework.data.repository.query.Param("oldNo") String oldNo,
                       @org.springframework.data.repository.query.Param("newNo") String newNo);
}

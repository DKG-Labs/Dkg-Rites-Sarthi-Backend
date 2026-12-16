package com.sarthi.SRailPad.repository.inspectionCall;

import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionBatch;
import com.sarthi.SRailPad.util.RailPadDrawingNo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

@Repository
public interface RailInspectionBatchRepository extends JpaRepository<RailInspectionBatch, Long> {

    @Query("SELECT SUM(b.quantity) FROM RailInspectionBatch b WHERE b.batchNo = :batchNo AND b.productionDate = :productionDate")
    Integer findTotalOfferedByBatchAndDate(@Param("batchNo") String batchNo, @Param("productionDate") LocalDate productionDate);

    @Query("SELECT COALESCE(SUM(COALESCE(b.qtyToUse, b.quantity)), 0) FROM RailInspectionBatch b " +
           "WHERE b.batchNo = :batchNo " +
           "AND (:drawingNo IS NULL OR :drawingNo = '' OR " + RailPadDrawingNo.SQL_KEY_OF_BATCH + " = " + RailPadDrawingNo.SQL_KEY_OF_PARAM + ")")
    Integer findTotalOfferedByBatchAndDrawing(@Param("batchNo") String batchNo, @Param("drawingNo") String drawingNo);

    @Query("SELECT COALESCE(SUM(COALESCE(b.qtyToUse, b.quantity)), 0) FROM RailInspectionBatch b " +
           "JOIN b.lot l JOIN l.inspectionCall c " +
           "WHERE b.batchNo = :batchNo " +
           "AND (:drawingNo IS NULL OR :drawingNo = '' OR " + RailPadDrawingNo.SQL_KEY_OF_BATCH + " = " + RailPadDrawingNo.SQL_KEY_OF_PARAM + ") " +
           "AND (:processIcNo IS NULL OR c.processIcNo LIKE CONCAT('%', :processIcNo, '%'))")
    Integer findTotalOfferedByBatchDrawingAndProcessIc(
            @Param("batchNo") String batchNo, 
            @Param("drawingNo") String drawingNo, 
            @Param("processIcNo") String processIcNo);

    @Query("SELECT COALESCE(SUM(COALESCE(b.qtyToUse, b.quantity)), 0) FROM RailInspectionBatch b WHERE b.batchNo = :batchNo")
    Integer findTotalOfferedByBatchNo(@Param("batchNo") String batchNo);

    // [3] = production date: batch numbers repeat across days, so offered qty is tracked per batch + day
    @Query("SELECT b.batchNo, b.drawingNo, COALESCE(SUM(COALESCE(b.qtyToUse, b.quantity)), 0), b.productionDate " +
           "FROM RailInspectionBatch b " +
           "JOIN b.lot l " +
           "JOIN l.inspectionCall c " +
           "WHERE ( " +
           "   (:batchNos IS NOT NULL AND (b.batchNo IN :batchNos OR UPPER(TRIM(b.batchNo)) IN :batchNos)) " +
           "   OR (:processIcNo IS NOT NULL AND :processIcNo != '' AND (" +
           "       UPPER(c.processIcNo) LIKE CONCAT('%', UPPER(:processIcNo), '%') " +
           "       OR UPPER(REPLACE(COALESCE(c.processIcNo, ''), '-', '')) LIKE CONCAT('%', UPPER(REPLACE(:processIcNo, '-', '')), '%')" +
           "   )) " +
           ") " +
           "AND (:processIcNo IS NULL OR :processIcNo = '' OR UPPER(c.processIcNo) LIKE CONCAT('%', UPPER(:processIcNo), '%') OR UPPER(REPLACE(COALESCE(c.processIcNo, ''), '-', '')) LIKE CONCAT('%', UPPER(REPLACE(:processIcNo, '-', '')), '%')) " +
           "AND (UPPER(COALESCE(c.status, '')) NOT IN ('WITHDRAW', 'WITHDRAWN', 'CANCEL', 'CANCELLED')) " +
           "AND (:excludeCallNo IS NULL OR :excludeCallNo = '' OR c.callNo != :excludeCallNo) " +
           "GROUP BY b.batchNo, b.drawingNo, b.productionDate")
    java.util.List<Object[]> findOfferedSummaryByBatchNosExcludingCall(
            @Param("batchNos") java.util.List<String> batchNos,
            @Param("processIcNo") String processIcNo,
            @Param("excludeCallNo") String excludeCallNo);

    @Query("SELECT b.batchNo, b.drawingNo, COALESCE(SUM(COALESCE(b.qtyToUse, b.quantity)), 0), b.productionDate " +
           "FROM RailInspectionBatch b " +
           "JOIN b.lot l " +
           "JOIN l.inspectionCall c " +
           "WHERE ( " +
           "   (:batchNos IS NOT NULL AND (b.batchNo IN :batchNos OR UPPER(TRIM(b.batchNo)) IN :batchNos)) " +
           "   OR (:processIcNo IS NOT NULL AND :processIcNo != '' AND (" +
           "       UPPER(c.processIcNo) LIKE CONCAT('%', UPPER(:processIcNo), '%') " +
           "       OR UPPER(REPLACE(COALESCE(c.processIcNo, ''), '-', '')) LIKE CONCAT('%', UPPER(REPLACE(:processIcNo, '-', '')), '%')" +
           "   )) " +
           ") " +
           "AND (:processIcNo IS NULL OR :processIcNo = '' OR UPPER(c.processIcNo) LIKE CONCAT('%', UPPER(:processIcNo), '%') OR UPPER(REPLACE(COALESCE(c.processIcNo, ''), '-', '')) LIKE CONCAT('%', UPPER(REPLACE(:processIcNo, '-', '')), '%')) " +
           "AND (UPPER(COALESCE(c.status, '')) NOT IN ('WITHDRAW', 'WITHDRAWN', 'CANCEL', 'CANCELLED')) " +
           "GROUP BY b.batchNo, b.drawingNo, b.productionDate")
    java.util.List<Object[]> findOfferedSummaryByBatchNos(
            @Param("batchNos") java.util.List<String> batchNos,
            @Param("processIcNo") String processIcNo);
}

package com.sarthi.SRailPad.rawmaterial.repository;

import com.sarthi.SRailPad.rawmaterial.entity.RailRmTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RailRmTransactionRepository extends JpaRepository<RailRmTransaction, Long> {

    List<RailRmTransaction> findByDeletedFalseOrderByTxnDateDescIdDesc();

    List<RailRmTransaction> findByDeletedFalseAndVendorCodeIgnoreCaseOrderByTxnDateDescIdDesc(String vendorCode);

    List<RailRmTransaction> findByDeletedFalseAndMaterialCategoryOrderByTxnDateDescIdDesc(String materialCategory);

    List<RailRmTransaction> findByDeletedFalseAndVendorCodeIgnoreCaseAndMaterialCategoryOrderByTxnDateDescIdDesc(String vendorCode, String materialCategory);

    boolean existsByDeletedFalseAndTxnTypeAndInvoiceNumberIgnoreCaseAndIdNot(String txnType, String invoiceNumber, Long id);

    boolean existsByDeletedFalseAndTxnTypeAndEwayBillNumberIgnoreCaseAndIdNot(String txnType, String ewayBillNumber, Long id);
}

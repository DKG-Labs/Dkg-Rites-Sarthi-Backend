package com.sarthi.rejectioncharge.repository;

import com.sarthi.rejectioncharge.entity.CallRejectionTestCharge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CallRejectionTestChargeRepository extends JpaRepository<CallRejectionTestCharge, Long> {

    Optional<CallRejectionTestCharge> findByCallNumber(String callNumber);

    List<CallRejectionTestCharge> findByCallNumberIn(Collection<String> callNumbers);
}

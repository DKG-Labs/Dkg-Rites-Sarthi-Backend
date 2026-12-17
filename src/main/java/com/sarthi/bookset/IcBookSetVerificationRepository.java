package com.sarthi.bookset;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IcBookSetVerificationRepository extends JpaRepository<IcBookSetVerification, Long> {

    Optional<IcBookSetVerification> findByBookNoAndSetNo(String bookNo, String setNo);

    boolean existsByBookNoAndSetNo(String bookNo, String setNo);
}

package com.sarthi.bookset;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** A Book No + Set No pair that passed IBS validation ("Verify Book &amp; Set"). One row per pair. */
@Entity
@Table(name = "ic_book_set_verification")
@Getter
@Setter
public class IcBookSetVerification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "book_no", nullable = false, length = 50)
    private String bookNo;

    @Column(name = "set_no", nullable = false, length = 20)
    private String setNo;

    @Column(name = "ic_number", length = 150)
    private String icNumber;

    @Column(name = "emp_no", length = 50)
    private String empNo;

    @Column(name = "verified_at", nullable = false)
    private LocalDateTime verifiedAt;
}

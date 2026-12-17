-- Book No + Set No pairs that passed IBS "Verify Book & Set" (written by /api/ibs-validation/validate-book-set).
-- Sleeper Final IC Save Changes, IC edit save and IC generation (e-sign) are refused for a pair not in this table.
-- Pairs verified before this release are not back-filled: such ICs must click "Verify Book & Set No." again.

CREATE TABLE ic_book_set_verification (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    book_no     VARCHAR(50)  NOT NULL,
    set_no      VARCHAR(20)  NOT NULL,
    ic_number   VARCHAR(150) NULL,
    emp_no      VARCHAR(50)  NULL,
    verified_at DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ic_book_set_verification_pair (book_no, set_no)
);

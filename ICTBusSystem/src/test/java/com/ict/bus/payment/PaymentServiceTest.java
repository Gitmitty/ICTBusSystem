package com.ict.bus.payment;

import com.ict.bus.TestFixture;
import com.ict.bus.subscription.BusSubscription;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static com.ict.bus.TestFixture.OFFICER;
import static com.ict.bus.TestFixture.d;
import static org.junit.jupiter.api.Assertions.*;

class PaymentServiceTest {

    @TempDir
    Path dir;
    TestFixture f;
    BusSubscription sub;

    @BeforeEach
    void setUp() {
        f = new TestFixture(dir, d("2026-12-04"));
        sub = f.sub("ICT001", 1);
    }

    private PaymentTransaction register(String matricule, int amount, String date, String reference) {
        return f.payments.register(matricule, sub.getId(), BigDecimal.valueOf(amount), d(date),
                PaymentMethod.BANK_TRANSFER, reference, "", "", OFFICER);
    }

    @Test
    void validTransactionIsRecordedAsPending() {
        PaymentTransaction tx = register("ict001", 20000, "2026-11-01", "ref-0001");
        assertEquals("PAY-0001", tx.getId());
        assertEquals("ICT001", tx.getMatricule());
        assertEquals("REF-0001", tx.getReference());
        assertEquals(TransactionStatus.PENDING_VERIFICATION, tx.getStatus());
        assertEquals("XAF", tx.getCurrency());
        assertNull(tx.getVerificationDate());
    }

    @Test
    void zeroAndNegativeAmountsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> register("ICT001", 0, "2026-11-01", "REF-0002"));
        assertThrows(IllegalArgumentException.class, () -> register("ICT001", -5000, "2026-11-01", "REF-0003"));
        assertTrue(f.paymentRepository.findAll().isEmpty());
    }

    @Test
    void amountWithDecimalsIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> f.payments.register("ICT001", sub.getId(),
                new BigDecimal("10000.50"), d("2026-11-01"), PaymentMethod.BANK_TRANSFER, "REF-0004", "", "", OFFICER));
    }

    @Test
    void invalidOrEmptyMatriculeIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> register("", 20000, "2026-11-01", "REF-0005"));
        assertThrows(IllegalArgumentException.class, () -> register("   ", 20000, "2026-11-01", "REF-0005"));
        assertThrows(IllegalArgumentException.class, () -> register("IC T!", 20000, "2026-11-01", "REF-0005"));
        assertThrows(IllegalArgumentException.class, () -> register(null, 20000, "2026-11-01", "REF-0005"));
    }

    @Test
    void malformedReferenceIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> register("ICT001", 20000, "2026-11-01", ""));
        assertThrows(IllegalArgumentException.class, () -> register("ICT001", 20000, "2026-11-01", "AB"));
        assertThrows(IllegalArgumentException.class, () -> register("ICT001", 20000, "2026-11-01", "REF 0001"));
        assertThrows(IllegalArgumentException.class, () -> register("ICT001", 20000, "2026-11-01", "REF;DROP"));
    }

    @Test
    void duplicateReferenceIsRefusedEvenInDifferentCase() {
        register("ICT001", 10000, "2026-11-01", "REF-0006");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> register("ICT001", 10000, "2026-11-02", "ref-0006"));
        assertTrue(e.getMessage().contains("Duplicate"));
        assertEquals(1, f.paymentRepository.findAll().size());
    }

    @Test
    void futureBankDateIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> register("ICT001", 20000, "2026-12-05", "REF-0007"));
    }

    @Test
    void paymentMustTargetASubscriptionOfTheSameStudent() {
        assertThrows(IllegalArgumentException.class, () -> register("ICT002", 20000, "2026-11-01", "REF-0008"));
        assertThrows(IllegalArgumentException.class, () -> f.payments.register("ICT001", "SUB-9999",
                BigDecimal.valueOf(20000), d("2026-11-01"), PaymentMethod.BANK_TRANSFER, "REF-0009", "", "", OFFICER));
    }

    @Test
    void verificationRecordsOfficerAndDate() {
        PaymentTransaction tx = register("ICT001", 20000, "2026-11-01", "REF-0010");
        f.payments.verify(tx.getId(), d("2026-11-03"), "Officer A");
        assertEquals(TransactionStatus.VERIFIED, tx.getStatus());
        assertEquals(d("2026-11-03"), tx.getVerificationDate());
        assertEquals("Officer A", tx.getVerifiedBy());
    }

    @Test
    void verificationCannotPrecedeTheBankDateOrLieInTheFuture() {
        PaymentTransaction tx = register("ICT001", 20000, "2026-11-10", "REF-0011");
        assertThrows(IllegalArgumentException.class, () -> f.payments.verify(tx.getId(), d("2026-11-05"), OFFICER));
        assertThrows(IllegalArgumentException.class, () -> f.payments.verify(tx.getId(), d("2026-12-20"), OFFICER));
        assertEquals(TransactionStatus.PENDING_VERIFICATION, tx.getStatus());
    }

    @Test
    void verificationNeedsAnOfficerName() {
        PaymentTransaction tx = register("ICT001", 20000, "2026-11-01", "REF-0012");
        assertThrows(IllegalArgumentException.class, () -> f.payments.verify(tx.getId(), d("2026-11-03"), " "));
    }

    @Test
    void rejectedTransactionStaysInTheRecordsWithItsReason() {
        PaymentTransaction tx = register("ICT001", 20000, "2026-11-01", "REF-0013");
        f.payments.reject(tx.getId(), d("2026-11-03"), "Reference not found on statement", OFFICER);
        assertEquals(TransactionStatus.REJECTED, tx.getStatus());
        assertTrue(tx.getNote().contains("Reference not found"));
        assertEquals(1, f.paymentRepository.findAll().size());
        assertThrows(IllegalArgumentException.class, () -> f.payments.reject(tx.getId(), d("2026-11-03"), " ", OFFICER));
    }

    @Test
    void reversedTransactionKeepsItsVerificationHistory() {
        PaymentTransaction tx = register("ICT001", 20000, "2026-11-01", "REF-0014");
        f.payments.verify(tx.getId(), d("2026-11-03"), "Officer A");
        f.payments.reverse(tx.getId(), d("2026-11-10"), "Verified by mistake", "Officer B");
        assertEquals(TransactionStatus.REVERSED, tx.getStatus());
        assertEquals(d("2026-11-03"), tx.getVerificationDate());
        assertEquals("Officer A", tx.getVerifiedBy());
        assertTrue(tx.getNote().contains("Verified by mistake"));
        assertEquals(1, f.paymentRepository.findAll().size());
    }

    @Test
    void invalidStateChangesAreRefused() {
        PaymentTransaction tx = register("ICT001", 20000, "2026-11-01", "REF-0015");
        assertThrows(IllegalStateException.class, () -> f.payments.reverse(tx.getId(), d("2026-11-03"), "x", OFFICER));
        f.payments.verify(tx.getId(), d("2026-11-03"), OFFICER);
        assertThrows(IllegalStateException.class, () -> f.payments.verify(tx.getId(), d("2026-11-04"), OFFICER));
        assertThrows(IllegalStateException.class, () -> f.payments.reject(tx.getId(), d("2026-11-04"), "x", OFFICER));
        assertThrows(IllegalArgumentException.class, () -> f.payments.verify("PAY-9999", d("2026-11-04"), OFFICER));
    }

    @Test
    void absoluteReceiptPathsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> f.payments.register("ICT001", sub.getId(),
                BigDecimal.valueOf(20000), d("2026-11-01"), PaymentMethod.BANK_TRANSFER, "REF-0016",
                "/home/someone/Downloads/receipt.jpg", "", OFFICER));
        assertThrows(IllegalArgumentException.class, () -> f.payments.register("ICT001", sub.getId(),
                BigDecimal.valueOf(20000), d("2026-11-01"), PaymentMethod.BANK_TRANSFER, "REF-0016",
                "C:\\Users\\x\\receipt.jpg", "", OFFICER));
    }

    @Test
    void receiptFileIsCopiedUnderTheDataFolderWithARelativePath() throws IOException {
        Path source = Files.createFile(dir.resolve("photo.JPG"));
        Files.writeString(source, "fake image bytes");
        PaymentTransaction tx = f.payments.registerWithReceipt("ICT001", sub.getId(), BigDecimal.valueOf(20000),
                d("2026-11-01"), PaymentMethod.CASH_DEPOSIT, "SLIP-0017", source, "", OFFICER);
        assertEquals("receipts/receipt-PAY-0001.jpg", tx.getReceiptPath());
        assertTrue(Files.exists(f.receipts.resolve(tx.getReceiptPath())));
        assertEquals(TransactionStatus.PENDING_VERIFICATION, tx.getStatus());
    }

    @Test
    void badReceiptFileLeavesNoRecord() throws IOException {
        Path text = Files.createFile(dir.resolve("notes.txt"));
        assertThrows(IllegalArgumentException.class, () -> f.payments.registerWithReceipt("ICT001", sub.getId(),
                BigDecimal.valueOf(20000), d("2026-11-01"), PaymentMethod.BANK_TRANSFER, "REF-0018", text, "", OFFICER));
        assertThrows(IllegalArgumentException.class, () -> f.payments.registerWithReceipt("ICT001", sub.getId(),
                BigDecimal.valueOf(20000), d("2026-11-01"), PaymentMethod.BANK_TRANSFER, "REF-0018",
                dir.resolve("missing.jpg"), "", OFFICER));
        assertTrue(f.paymentRepository.findAll().isEmpty());
    }

    @Test
    void similarPaymentIsFlaggedAsPossibleDuplicate() {
        register("ICT001", 10000, "2026-11-01", "REF-0019");
        List<PaymentTransaction> similar = f.payments.possibleDuplicates("ICT001", BigDecimal.valueOf(10000), d("2026-11-01"));
        assertEquals(1, similar.size());
        assertTrue(f.payments.possibleDuplicates("ICT001", BigDecimal.valueOf(10000), d("2026-11-02")).isEmpty());
    }

    @Test
    void everyActionIsWrittenToTheAuditLog() throws IOException {
        PaymentTransaction tx = register("ICT001", 20000, "2026-11-01", "REF-0020");
        f.payments.verify(tx.getId(), d("2026-11-03"), "Officer A");
        List<String> lines = Files.readAllLines(dir.resolve("audit.csv"));
        assertTrue(lines.stream().anyMatch(l -> l.contains("PAYMENT_RECORDED") && l.contains("PAY-0001")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("PAYMENT_VERIFIED") && l.contains("Officer A")));
    }
}

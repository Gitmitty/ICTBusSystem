package com.ict.bus.payment;

import com.ict.bus.TestFixture;
import com.ict.bus.subscription.BusSubscription;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.ict.bus.TestFixture.OFFICER;
import static com.ict.bus.TestFixture.d;
import static org.junit.jupiter.api.Assertions.*;

/** "Restarting" the application means building a second fixture over the same folder. */
class PersistenceTest {

    @TempDir
    Path dir;

    @Test
    void recordsSurviveARestartWithReferenceReceiptAndVerificationIntact() throws IOException {
        TestFixture first = new TestFixture(dir, d("2026-12-04"));
        BusSubscription sub = first.sub("ICT001", 2);
        Path photo = Files.writeString(dir.resolve("slip.png"), "bytes");
        PaymentTransaction tx = first.payments.registerWithReceipt("ICT001", sub.getId(), BigDecimal.valueOf(20000),
                d("2026-11-01"), PaymentMethod.CASH_DEPOSIT, "SLIP-4455", photo, "paid at the counter", OFFICER);
        first.payments.verify(tx.getId(), d("2026-11-03"), "Officer A");

        TestFixture second = new TestFixture(dir, d("2026-12-04"));
        PaymentTransaction loaded = second.paymentRepository.findById("PAY-0001").orElseThrow();
        assertEquals("SLIP-4455", loaded.getReference());
        assertEquals("receipts/receipt-PAY-0001.png", loaded.getReceiptPath());
        assertEquals(TransactionStatus.VERIFIED, loaded.getStatus());
        assertEquals(d("2026-11-03"), loaded.getVerificationDate());
        assertEquals("Officer A", loaded.getVerifiedBy());
        assertEquals(PaymentMethod.CASH_DEPOSIT, loaded.getMethod());
        assertEquals(new BigDecimal("20000"), loaded.getAmount());
        assertEquals(d("2026-11-01"), loaded.getPaymentDate());
        assertEquals(sub.getId(), loaded.getSubscriptionId());
        assertTrue(Files.exists(second.receipts.resolve(loaded.getReceiptPath())));
    }

    @Test
    void subscriptionsAndTheirActivationSurviveARestart() {
        TestFixture first = new TestFixture(dir, d("2026-11-20"));
        BusSubscription sub = first.sub("ICT001", 1);
        first.payVerified(sub, 20000, "2026-11-02", "REF-3001", "2026-11-02");
        first.subscriptions.activate(sub.getId(), null, OFFICER);

        TestFixture second = new TestFixture(dir, d("2026-11-20"));
        BusSubscription loaded = second.subscriptions.getRequired(sub.getId());
        assertEquals(d("2026-11-02"), loaded.getActivationDate());
        assertEquals(d("2026-12-02"), loaded.getExpirationDate());
        assertEquals(d("2026-11-02"), loaded.getAnchorDate());
        assertEquals(new BigDecimal("20000"), loaded.getMonthlyRate());
        assertEquals(OFFICER, loaded.getActivatedBy());
        assertEquals(com.ict.bus.subscription.AccessStatus.ACTIVE, second.subscriptions.accessStatus(loaded));
    }

    @Test
    void identifiersKeepCountingAfterARestart() {
        TestFixture first = new TestFixture(dir, d("2026-12-04"));
        BusSubscription sub = first.sub("ICT001", 3);
        first.pay(sub, 10000, "2026-11-01", "REF-3002");
        TestFixture second = new TestFixture(dir, d("2026-12-04"));
        PaymentTransaction next = second.pay(sub, 10000, "2026-11-02", "REF-3003");
        assertEquals("PAY-0002", next.getId());
        assertEquals("SUB-0002", second.sub("ICT002", 1).getId());
    }

    @Test
    void duplicateReferencesAreStillRefusedAfterARestart() {
        TestFixture first = new TestFixture(dir, d("2026-12-04"));
        BusSubscription sub = first.sub("ICT001", 3);
        first.pay(sub, 10000, "2026-11-01", "REF-3004");
        TestFixture second = new TestFixture(dir, d("2026-12-04"));
        assertThrows(IllegalArgumentException.class, () -> second.pay(sub, 10000, "2026-11-02", "REF-3004"));
    }

    @Test
    void commasQuotesAndAccentsInNotesSurviveTheCsvFile() {
        TestFixture first = new TestFixture(dir, d("2026-12-04"));
        BusSubscription sub = first.sub("ICT001", 1);
        String note = "Paid by \"Mr. X\", cousin, at agence Mvog-Mbi, Yaoundé";
        first.payments.register("ICT001", sub.getId(), BigDecimal.valueOf(20000), d("2026-11-01"),
                PaymentMethod.OTHER, "REF-3005", "", note, OFFICER);
        TestFixture second = new TestFixture(dir, d("2026-12-04"));
        assertEquals(note, second.paymentRepository.findById("PAY-0001").orElseThrow().getNote());
    }

    @Test
    void anUnfinishedSaveNeverLeavesATemporaryFileBehind() {
        TestFixture f = new TestFixture(dir, d("2026-12-04"));
        BusSubscription sub = f.sub("ICT001", 1);
        f.pay(sub, 10000, "2026-11-01", "REF-3006");
        assertFalse(Files.exists(dir.resolve("payments.csv.tmp")));
        assertFalse(Files.exists(dir.resolve("subscriptions.csv.tmp")));
    }

    @Test
    void aCorruptedFileIsReportedInsteadOfBeingSilentlyIgnored() throws IOException {
        Files.writeString(dir.resolve("payments.csv"), "id,matricule\nPAY-0001,ICT001\n");
        assertThrows(IllegalStateException.class, () -> new CsvPaymentRepository(dir.resolve("payments.csv")));
    }

    @Test
    void historicalRecordsAreNotOverwrittenWhenANewPaymentIsAdded() {
        TestFixture f = new TestFixture(dir, d("2026-12-04"));
        BusSubscription sub = f.sub("ICT001", 3);
        PaymentTransaction a = f.payVerified(sub, 20000, "2026-11-01", "REF-3007", "2026-11-02");
        f.payVerified(sub, 20000, "2026-11-10", "REF-3008", "2026-11-11");
        TestFixture reopened = new TestFixture(dir, d("2026-12-04"));
        assertEquals(2, reopened.paymentRepository.findAll().size());
        assertEquals(TransactionStatus.VERIFIED, reopened.paymentRepository.findById(a.getId()).orElseThrow().getStatus());
        assertEquals("REF-3007", reopened.paymentRepository.findById(a.getId()).orElseThrow().getReference());
    }
}

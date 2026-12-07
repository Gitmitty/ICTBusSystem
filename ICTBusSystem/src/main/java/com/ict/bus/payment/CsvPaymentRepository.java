package com.ict.bus.payment;

import com.ict.bus.shared.CsvUtil;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Payment storage in {@code data/payments.csv}.
 *
 * <p>This is an academic prototype storage choice: the file is read once at start-up and rewritten
 * safely after each change. It is not meant to replace a production accounting database.
 */
public final class CsvPaymentRepository implements PaymentRepository {

    private static final List<String> HEADER = List.of("id", "matricule", "subscriptionId", "amount", "currency",
            "paymentDate", "method", "reference", "receiptPath", "status", "verificationDate", "verifiedBy",
            "recordedOn", "recordedBy", "note");

    private final Path file;
    private final List<PaymentTransaction> transactions = new ArrayList<>();

    /**
     * Opens the repository and loads existing records.
     *
     * @param file the CSV file; created on the first save if it does not exist
     */
    public CsvPaymentRepository(Path file) {
        this.file = file;
        for (List<String> row : CsvUtil.readRows(file)) {
            transactions.add(fromRow(row));
        }
    }

    @Override
    public String nextId() {
        int max = 0;
        for (PaymentTransaction t : transactions) {
            max = Math.max(max, Integer.parseInt(t.getId().substring(4)));
        }
        return String.format("PAY-%04d", max + 1);
    }

    @Override
    public void add(PaymentTransaction transaction) {
        if (findById(transaction.getId()).isPresent()) {
            throw new IllegalArgumentException("Payment id already exists: " + transaction.getId());
        }
        transactions.add(transaction);
        save();
    }

    @Override
    public void update(PaymentTransaction transaction) {
        if (findById(transaction.getId()).isEmpty()) {
            throw new IllegalArgumentException("Unknown payment id: " + transaction.getId());
        }
        save();
    }

    @Override
    public Optional<PaymentTransaction> findById(String id) {
        return transactions.stream().filter(t -> t.getId().equals(id)).findFirst();
    }

    @Override
    public Optional<PaymentTransaction> findByReference(String reference) {
        return transactions.stream().filter(t -> t.getReference().equals(reference)).findFirst();
    }

    @Override
    public List<PaymentTransaction> findBySubscription(String subscriptionId) {
        return transactions.stream().filter(t -> t.getSubscriptionId().equals(subscriptionId)).toList();
    }

    @Override
    public List<PaymentTransaction> findByMatricule(String matricule) {
        return transactions.stream().filter(t -> t.getMatricule().equals(matricule)).toList();
    }

    @Override
    public List<PaymentTransaction> findAll() {
        return List.copyOf(transactions);
    }

    private void save() {
        List<List<String>> rows = new ArrayList<>();
        for (PaymentTransaction t : transactions) {
            rows.add(toRow(t));
        }
        CsvUtil.writeRows(file, HEADER, rows);
    }

    private static List<String> toRow(PaymentTransaction t) {
        return List.of(t.getId(), t.getMatricule(), t.getSubscriptionId(), t.getAmount().toPlainString(),
                t.getCurrency(), t.getPaymentDate().toString(), t.getMethod().name(), t.getReference(),
                t.getReceiptPath(), t.getStatus().name(),
                t.getVerificationDate() == null ? "" : t.getVerificationDate().toString(),
                t.getVerifiedBy(), t.getRecordedOn().toString(), t.getRecordedBy(), t.getNote());
    }

    private static PaymentTransaction fromRow(List<String> r) {
        if (r.size() != HEADER.size()) {
            throw new IllegalStateException("Corrupted payments file: expected " + HEADER.size()
                    + " columns but found " + r.size() + ".");
        }
        return new PaymentTransaction(r.get(0), r.get(1), r.get(2), new BigDecimal(r.get(3)), r.get(4),
                LocalDate.parse(r.get(5)), PaymentMethod.valueOf(r.get(6)), r.get(7), r.get(8),
                LocalDate.parse(r.get(12)), r.get(13), TransactionStatus.valueOf(r.get(9)),
                r.get(10).isEmpty() ? null : LocalDate.parse(r.get(10)), r.get(11), r.get(14));
    }
}

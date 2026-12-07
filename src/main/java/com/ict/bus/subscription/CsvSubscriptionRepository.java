package com.ict.bus.subscription;

import com.ict.bus.shared.CsvUtil;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Subscription storage in {@code data/subscriptions.csv}, with the same prototype limits as
 * {@link com.ict.bus.payment.CsvPaymentRepository}.
 */
public final class CsvSubscriptionRepository implements SubscriptionRepository {

    private static final List<String> HEADER = List.of("id", "matricule", "months", "monthlyRate", "totalDue",
            "createdOn", "createdBy", "requestedStart", "activationDate", "expirationDate", "anchorDate",
            "startOffsetMonths", "activatedBy", "activationRecordedOn", "suspended", "note");

    private final Path file;
    private final List<BusSubscription> subscriptions = new ArrayList<>();

    /**
     * Opens the repository and loads existing records.
     *
     * @param file the CSV file; created on the first save if it does not exist
     */
    public CsvSubscriptionRepository(Path file) {
        this.file = file;
        for (List<String> row : CsvUtil.readRows(file)) {
            subscriptions.add(fromRow(row));
        }
    }

    @Override
    public String nextId() {
        int max = 0;
        for (BusSubscription s : subscriptions) {
            max = Math.max(max, Integer.parseInt(s.getId().substring(4)));
        }
        return String.format("SUB-%04d", max + 1);
    }

    @Override
    public void add(BusSubscription subscription) {
        if (findById(subscription.getId()).isPresent()) {
            throw new IllegalArgumentException("Subscription id already exists: " + subscription.getId());
        }
        subscriptions.add(subscription);
        save();
    }

    @Override
    public void update(BusSubscription subscription) {
        if (findById(subscription.getId()).isEmpty()) {
            throw new IllegalArgumentException("Unknown subscription id: " + subscription.getId());
        }
        save();
    }

    @Override
    public Optional<BusSubscription> findById(String id) {
        return subscriptions.stream().filter(s -> s.getId().equals(id)).findFirst();
    }

    @Override
    public List<BusSubscription> findByMatricule(String matricule) {
        return subscriptions.stream().filter(s -> s.getMatricule().equals(matricule)).toList();
    }

    @Override
    public List<BusSubscription> findAll() {
        return List.copyOf(subscriptions);
    }

    private void save() {
        List<List<String>> rows = new ArrayList<>();
        for (BusSubscription s : subscriptions) {
            rows.add(toRow(s));
        }
        CsvUtil.writeRows(file, HEADER, rows);
    }

    private static String date(LocalDate d) {
        return d == null ? "" : d.toString();
    }

    private static LocalDate parseDate(String text) {
        return text.isEmpty() ? null : LocalDate.parse(text);
    }

    private static List<String> toRow(BusSubscription s) {
        return List.of(s.getId(), s.getMatricule(), String.valueOf(s.getMonths()), s.getMonthlyRate().toPlainString(),
                s.getTotalDue().toPlainString(), date(s.getCreatedOn()), s.getCreatedBy(), date(s.getRequestedStart()),
                date(s.getActivationDate()), date(s.getExpirationDate()), date(s.getAnchorDate()),
                String.valueOf(s.getStartOffsetMonths()), s.getActivatedBy(), date(s.getActivationRecordedOn()),
                String.valueOf(s.isSuspended()), s.getNote());
    }

    private static BusSubscription fromRow(List<String> r) {
        if (r.size() != HEADER.size()) {
            throw new IllegalStateException("Corrupted subscriptions file: expected " + HEADER.size()
                    + " columns but found " + r.size() + ".");
        }
        return new BusSubscription(r.get(0), r.get(1), Integer.parseInt(r.get(2)), new BigDecimal(r.get(3)),
                new BigDecimal(r.get(4)), LocalDate.parse(r.get(5)), r.get(6), parseDate(r.get(7)),
                parseDate(r.get(8)), parseDate(r.get(9)), parseDate(r.get(10)), Integer.parseInt(r.get(11)),
                r.get(12), parseDate(r.get(13)), Boolean.parseBoolean(r.get(14)), r.get(15));
    }
}

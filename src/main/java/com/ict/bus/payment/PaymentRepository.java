package com.ict.bus.payment;

import java.util.List;
import java.util.Optional;

/**
 * Storage of payment transactions.
 *
 * <p>The CA uses a CSV file ({@link CsvPaymentRepository}). Because the services only know this
 * interface, a database can replace the file for the final application without touching the
 * accounting rules.
 */
public interface PaymentRepository {

    /**
     * Gives the identifier the next new transaction should use.
     *
     * @return an identifier such as PAY-0007
     */
    String nextId();

    /**
     * Stores a new transaction.
     *
     * @param transaction the transaction to add
     * @throws IllegalArgumentException if the identifier already exists
     */
    void add(PaymentTransaction transaction);

    /**
     * Saves the verification changes of an existing transaction.
     *
     * @param transaction a transaction previously added
     * @throws IllegalArgumentException if the transaction is unknown
     */
    void update(PaymentTransaction transaction);

    /**
     * Finds a transaction by identifier.
     *
     * @param id the internal identifier
     * @return the transaction, or empty
     */
    Optional<PaymentTransaction> findById(String id);

    /**
     * Finds a transaction by its bank reference, whatever its status.
     *
     * @param reference a normalized reference
     * @return the transaction, or empty
     */
    Optional<PaymentTransaction> findByReference(String reference);

    /**
     * Lists the transactions of one subscription.
     *
     * @param subscriptionId the subscription identifier
     * @return its transactions in recording order
     */
    List<PaymentTransaction> findBySubscription(String subscriptionId);

    /**
     * Lists the transactions of one student.
     *
     * @param matricule a normalized matricule
     * @return the student's transactions in recording order
     */
    List<PaymentTransaction> findByMatricule(String matricule);

    /**
     * Lists every transaction.
     *
     * @return all transactions in recording order
     */
    List<PaymentTransaction> findAll();
}

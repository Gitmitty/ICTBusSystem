package com.ict.bus.subscription;

import java.util.List;
import java.util.Optional;

/**
 * Storage of subscriptions. See {@link com.ict.bus.payment.PaymentRepository} for why storage is
 * hidden behind an interface.
 */
public interface SubscriptionRepository {

    /**
     * Gives the identifier the next new subscription should use.
     *
     * @return an identifier such as SUB-0003
     */
    String nextId();

    /**
     * Stores a new subscription.
     *
     * @param subscription the subscription to add
     * @throws IllegalArgumentException if the identifier already exists
     */
    void add(BusSubscription subscription);

    /**
     * Saves changes made to an existing subscription (activation, suspension).
     *
     * @param subscription a subscription previously added
     * @throws IllegalArgumentException if it is unknown
     */
    void update(BusSubscription subscription);

    /**
     * Finds a subscription by identifier.
     *
     * @param id the identifier
     * @return the subscription, or empty
     */
    Optional<BusSubscription> findById(String id);

    /**
     * Lists the subscriptions of one student.
     *
     * @param matricule a normalized matricule
     * @return the student's subscriptions in creation order
     */
    List<BusSubscription> findByMatricule(String matricule);

    /**
     * Lists every subscription.
     *
     * @return all subscriptions in creation order
     */
    List<BusSubscription> findAll();
}

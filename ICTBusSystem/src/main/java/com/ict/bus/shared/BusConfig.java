package com.ict.bus.shared;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Properties;

/**
 * Settings that can change without touching the code. They are read from {@code data/config.properties}:
 *
 * <pre>
 * monthly.fee=20000
 * fall.start.month=10
 * spring.start.month=2
 * summer.start.month=6
 * service.start.date=2026-11-02
 * </pre>
 *
 * <p>The fee lives here and nowhere else. Each subscription copies the fee that applied on the day it
 * was created, so a later tariff change never rewrites historical financial records.
 *
 * <p>{@code service.start.date} is the first day the bus is available in the current semester. In
 * Fall 2026 the bus only started running on 2 November 2026, so no subscription can start before that
 * day. Update this line at the beginning of each semester. Leave it out to remove the limit.
 */
public final class BusConfig {

    /** Official fee: 20,000 XAF per student per month. */
    public static final BigDecimal DEFAULT_MONTHLY_FEE = new BigDecimal("20000");

    /** Longest subscription that can be requested in one go. */
    public static final int MAX_MONTHS = 12;

    private final BigDecimal monthlyFee;
    private final AcademicCalendar calendar;
    private final LocalDate serviceStart;

    /**
     * Creates a configuration.
     *
     * @param monthlyFee   the fee for one month, a positive whole amount
     * @param calendar     the academic calendar used by period reports
     * @param serviceStart first day the bus is available, or null when there is no limit
     */
    public BusConfig(BigDecimal monthlyFee, AcademicCalendar calendar, LocalDate serviceStart) {
        this.monthlyFee = Money.requirePositiveWhole(monthlyFee);
        this.calendar = calendar;
        this.serviceStart = serviceStart;
    }

    /**
     * Creates a configuration without a service start date.
     *
     * @param monthlyFee the fee for one month
     * @param calendar   the academic calendar
     */
    public BusConfig(BigDecimal monthlyFee, AcademicCalendar calendar) {
        this(monthlyFee, calendar, null);
    }

    /**
     * Built-in settings: 20,000 XAF per month, the standard calendar and no service start limit.
     *
     * @return the default configuration
     */
    public static BusConfig defaults() {
        return new BusConfig(DEFAULT_MONTHLY_FEE, AcademicCalendar.standard(), null);
    }

    /**
     * Loads {@code config.properties}. When the file does not exist it is created with the values of
     * Fall 2026, so the team can see which settings are available.
     *
     * @param file the properties file
     * @return the loaded configuration
     * @throws IllegalArgumentException if a value in the file is invalid
     * @throws UncheckedIOException     if the file cannot be read or created
     */
    public static BusConfig load(Path file) {
        if (!Files.exists(file)) {
            writeDefaults(file);
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            props.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file, e);
        }
        BigDecimal fee = Money.parse(props.getProperty("monthly.fee", DEFAULT_MONTHLY_FEE.toPlainString()));
        int fall = Integer.parseInt(props.getProperty("fall.start.month", "10").trim());
        int spring = Integer.parseInt(props.getProperty("spring.start.month", "2").trim());
        int summer = Integer.parseInt(props.getProperty("summer.start.month", "6").trim());
        String start = props.getProperty("service.start.date", "").trim();
        LocalDate serviceStart = start.isEmpty() ? null : LocalDate.parse(start);
        return new BusConfig(fee, new AcademicCalendar(fall, spring, summer), serviceStart);
    }

    private static void writeDefaults(Path file) {
        Properties props = new Properties();
        props.setProperty("monthly.fee", DEFAULT_MONTHLY_FEE.toPlainString());
        props.setProperty("fall.start.month", "10");
        props.setProperty("spring.start.month", "2");
        props.setProperty("summer.start.month", "6");
        props.setProperty("service.start.date", "2026-11-02");
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            try (OutputStream out = Files.newOutputStream(file)) {
                props.store(out, "ICT bus accounting settings. Update service.start.date at the start of each semester.");
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create " + file, e);
        }
    }

    public BigDecimal getMonthlyFee() {
        return monthlyFee;
    }

    public AcademicCalendar getCalendar() {
        return calendar;
    }

    /**
     * First day the bus is available in the current semester.
     *
     * @return the date, or null when no limit is configured
     */
    public LocalDate getServiceStartDate() {
        return serviceStart;
    }
}

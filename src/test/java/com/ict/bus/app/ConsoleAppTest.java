package com.ict.bus.app;

import com.ict.bus.TestFixture;
import com.ict.bus.model.DemoStudentDirectory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Scanner;

import static com.ict.bus.TestFixture.d;
import static org.junit.jupiter.api.Assertions.*;

/** Drives the real menu with typed input, the way the operator would. */
class ConsoleAppTest {

    @TempDir
    Path dir;

    private String run(String... lines) {
        TestFixture f = new TestFixture(dir, d("2026-12-04"));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        ConsoleApp app = new ConsoleApp(new Scanner(String.join("\n", lines) + "\n"), out, dir, f.config, f.clock,
                new DemoStudentDirectory(), f.subscriptions, f.payments, f.revenue);
        app.run();
        return bytes.toString(StandardCharsets.UTF_8);
    }

    @Test
    void demoDataProducesTheExpectedNovemberReport() {
        String screen = run("Tester", "11", "y", "9", "8", "1", "2026", "11", "0");
        assertTrue(screen.contains("Demonstration data loaded"));
        assertTrue(screen.contains("Confirmed revenue (verified)   : 50,000 XAF"), screen);
        assertTrue(screen.contains("Pending verification (not revenue): 20,000 XAF"), screen);
        assertTrue(screen.contains("Rejected (not revenue)         : 20,000 XAF"), screen);
        assertTrue(screen.contains("DEMO002"), "pending subscription must be listed");
        assertTrue(screen.contains("Goodbye"));
    }

    @Test
    void badInputNeverCrashesTheProgram() {
        String screen = run("Tester", "abc", "99", "-3",
                "3", "!!", // invalid matricule in "record a payment"
                "2", "ICT001", "99", "0", "3", "", "n", // invalid month counts, then a valid one, no start date, then refuse
                "6", "", "ict001", // empty matricule is asked again
                "8", "1", "2026", "13", "11", // invalid month 13, then 11
                "0");
        assertTrue(screen.contains("Enter a number between"));
        assertTrue(screen.contains("Not done: Invalid matricule"));
        assertTrue(screen.contains("This field is required"));
        assertTrue(screen.contains("REVENUE REPORT"));
        assertTrue(screen.contains("Goodbye"));
    }

    @Test
    void cancelAbandonsTheCurrentActionAndReturnsToTheMenu() {
        String screen = run("Tester", "2", "ICT001", "cancel", "0");
        assertTrue(screen.contains("Cancelled."));
        assertTrue(screen.contains("Goodbye"));
    }

    @Test
    void endOfInputExitsCleanly() {
        String screen = run("Tester", "1");
        assertTrue(screen.contains("Input ended"));
    }

    @Test
    void invalidDatesAreAskedAgain() {
        String screen = run("Tester", "11", "y",
                "3", "DEMO003", "SUB-0004", "10000", "31/02/2026", "tomorrow", "02/11/2026",
                "1", "SLIP-9001", "", "", "0");
        assertEquals(2, screen.split("Invalid date", -1).length - 1, screen);
        assertTrue(screen.contains("Recorded PAY-0007"), screen);
    }

    @Test
    void aFutureBankDateIsRefusedByTheService() {
        String screen = run("Tester", "11", "y",
                "3", "DEMO003", "SUB-0004", "10000", "05/12/2026", "1", "SLIP-9003", "", "", "0");
        assertTrue(screen.contains("Not done: The payment date cannot be in the future"), screen);
    }

    @Test
    void aPaymentRecordedThroughTheMenuIsPendingAndCountsForNothingUntilVerified() {
        String screen = run("Tester", "11", "y",
                "3", "DEMO003", "SUB-0004", "10000", "02/11/2026", "1", "SLIP-9002", "", "", "0");
        assertTrue(screen.contains("Recorded PAY-0007 as PENDING_VERIFICATION"), screen);
    }
}

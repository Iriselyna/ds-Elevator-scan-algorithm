package elevator;

import java.util.*;

/**
 * Test harness for the SCAN elevator scheduling system.
 *
 * Configuration: modify the constants at the top of main() to change
 * the number of elevators, floors, and test scenario.
 *
 * Run: javac elevator/*.java && java elevator.ElevatorSimulation
 */
public class ElevatorSimulation {

    // ──────────────────────────────────────────────
    // Configurable parameters
    // ──────────────────────────────────────────────
    private static final int MIN_FLOOR = 1;
    private static final int MAX_FLOOR = 12;
    private static final int ELEVATOR_COUNT = 3;      // ← change this freely

    // Animation: print every N steps (0 = only final summary)
    private static final int VISUALIZE_EVERY = 0;

    public static void main(String[] args) {
        System.out.println("=== Elevator SCAN Scheduling Simulation ===");
        System.out.printf("Building: F%d - F%d | Elevators: %d%n%n",
                MIN_FLOOR, MAX_FLOOR, ELEVATOR_COUNT);

        // ── Deterministic test ──────────────────────
        System.out.println("--- Deterministic Test ---");
        runDeterministicTest();

        System.out.println();

        // ── Random test ─────────────────────────────
        System.out.println("--- Random Test ---");
        runRandomTest(20); // 20 random passengers
    }

    // ──────────────────────────────────────────────
    // Deterministic test — predictable, easy to verify
    // ──────────────────────────────────────────────

    private static void runDeterministicTest() {
        ElevatorController ctrl = createController();
        List<String> log = new ArrayList<>();

        // Submit requests at time 0
        int[][] trips = {
                {1, 10},   // P1: ground floor to top
                {5, 2},    // P2: mid to low
                {3, 8},    // P3: mid-low to high
                {10, 1},   // P4: top to ground
                {7, 4},    // P5: mid-high to mid-low
        };

        for (int[] t : trips) {
            ctrl.submitRequest(t[0], t[1]);
        }

        System.out.printf("Submitted %d requests:%n", trips.length);
        for (int[] t : trips) {
            System.out.printf("  F%d -> F%d%n", t[0], t[1]);
        }
        System.out.println();

        // Run until done
        boolean done = ctrl.runUntilIdle(500);
        System.out.println(ctrl.visualize());

        // Print statistics
        System.out.printf("%nAll done: %s%n", done);
        printStats(ctrl);
    }

    // ──────────────────────────────────────────────
    // Random test — stress test with many requests
    // ──────────────────────────────────────────────

    private static void runRandomTest(int passengerCount) {
        ElevatorController ctrl = createController();
        Random rng = new Random(42); // fixed seed for reproducibility

        // Generate random passengers
        int[][] trips = new int[passengerCount][2];
        for (int i = 0; i < passengerCount; i++) {
            int from, to;
            do {
                from = rng.nextInt(MIN_FLOOR, MAX_FLOOR + 1);
                to   = rng.nextInt(MIN_FLOOR, MAX_FLOOR + 1);
            } while (from == to);
            trips[i][0] = from;
            trips[i][1] = to;
            ctrl.submitRequest(from, to);
        }

        System.out.printf("Submitted %d random requests (seed=42)%n%n", passengerCount);

        // Step through with occasional visualization
        int step = 0;
        boolean done = false;
        while (step < 2000 && !done) {
            ctrl.step();
            step++;

            if (VISUALIZE_EVERY > 0 && step % VISUALIZE_EVERY == 0) {
                System.out.println("Step " + step + ":");
                System.out.println(ctrl.visualize());
                System.out.println();
            }

            done = ctrl.isAllIdle() && allServed(ctrl);
        }

        System.out.println(ctrl.visualize());
        System.out.printf("%nSteps taken: %d | Finished: %s%n", step, done);
        printStats(ctrl);
    }

    // ──────────────────────────────────────────────
    // Helpers
    // ──────────────────────────────────────────────

    private static ElevatorController createController() {
        return new ElevatorController(ELEVATOR_COUNT, MIN_FLOOR, MAX_FLOOR);
    }

    private static boolean allServed(ElevatorController ctrl) {
        for (ScanElevator e : ctrl.getElevators()) {
            if (e.getPassengerCount() > 0 || e.getWaitingCount() > 0) return false;
        }
        return true;
    }

    private static void printStats(ElevatorController ctrl) {
        int totalTraveled = 0;
        int totalDelivered = 0;
        for (ScanElevator e : ctrl.getElevators()) {
            totalTraveled += e.getFloorsTraveled();
            totalDelivered += e.getPassengersDelivered();
        }
        System.out.printf("Total floors traveled: %d%n", totalTraveled);
        System.out.printf("Total passengers delivered: %d%n", totalDelivered);
        System.out.println("Per elevator:");
        for (ScanElevator e : ctrl.getElevators()) {
            System.out.printf("  E%d: traveled=%d, delivered=%d%n",
                    e.getId(), e.getFloorsTraveled(), e.getPassengersDelivered());
        }
    }
}

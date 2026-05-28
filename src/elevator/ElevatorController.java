package elevator;

import java.util.*;

/**
 * Manages a group of SCAN-scheduled elevators and dispatches incoming requests
 * to the most suitable car.
 *
 * Dispatch strategy:
 *   For each external request the controller estimates every elevator's cost
 *   (steps to reach the request floor given its current direction and stops)
 *   and assigns the request to the lowest-cost elevator.
 */
public class ElevatorController {

    private final List<ScanElevator> elevators;
    private final int minFloor;
    private final int maxFloor;
    private final Deque<Request> pendingRequests;

    /** All requests ever submitted (for final statistics). */
    private final List<Request> allRequests;

    public ElevatorController(int elevatorCount, int minFloor, int maxFloor) {
        if (elevatorCount < 1) throw new IllegalArgumentException("Need at least 1 elevator");
        if (maxFloor <= minFloor) throw new IllegalArgumentException("maxFloor must be > minFloor");

        this.elevators = new ArrayList<>();
        this.minFloor = minFloor;
        this.maxFloor = maxFloor;
        this.pendingRequests = new ArrayDeque<>();
        this.allRequests = new ArrayList<>();

        // Distribute elevators evenly across the building as a starting position.
        // e.g. 3 elevators in a 1-10 building start at floors 2, 5, 8.
        if (elevatorCount == 1) {
            elevators.add(new ScanElevator(1, minFloor));
        } else {
            int span = maxFloor - minFloor;
            for (int i = 0; i < elevatorCount; i++) {
                int startFloor = minFloor + (span * i) / (elevatorCount - 1);
                elevators.add(new ScanElevator(i + 1, startFloor));
            }
        }
    }

    // -─────────────────────────────────────────────
    // Public API
    // -─────────────────────────────────────────────

    /**
     * Submit a passenger request (fromFloor -> toFloor).
     * The request is dispatched immediately to the best elevator.
     */
    public void submitRequest(int fromFloor, int toFloor) {
        if (fromFloor < minFloor || fromFloor > maxFloor)
            throw new IllegalArgumentException("fromFloor out of range");
        if (toFloor < minFloor || toFloor > maxFloor)
            throw new IllegalArgumentException("toFloor out of range");

        Request req = new Request(fromFloor, toFloor);
        allRequests.add(req);
        dispatch(req);
    }

    /**
     * Advance the entire system by one time step.
     * @return list of step results from every elevator that did something
     */
    public List<ScanElevator.StepResult> step() {
        List<ScanElevator.StepResult> results = new ArrayList<>();
        for (ScanElevator e : elevators) {
            ScanElevator.StepResult r = e.step();
            results.add(r);
        }
        return results;
    }

    /**
     * Run the simulation until all requests are fully served.
     *
     * @param maxSteps safety cap to prevent infinite loops
     * @return true if all requests were served, false if maxSteps was hit
     */
    public boolean runUntilIdle(int maxSteps) {
        int step = 0;
        while (step < maxSteps) {
            if (isAllIdle() && pendingRequests.isEmpty() && allPassengersDelivered()) {
                return true;
            }

            if (!pendingRequests.isEmpty()) {
                dispatchPending();
            }

            step();
            step++;
        }
        return false; // timed out
    }

    // -─────────────────────────────────────────────
    // Dispatch logic
    // -─────────────────────────────────────────────

    private void dispatch(Request request) {
        ScanElevator best = null;
        int bestCost = Integer.MAX_VALUE;

        for (ScanElevator e : elevators) {
            int cost = e.estimateCost(request.getFromFloor(), request.getDirection());
            // Tie-break on fewer stops
            if (cost < bestCost || (cost == bestCost && best != null && e.getStopCount() < best.getStopCount())) {
                bestCost = cost;
                best = e;
            }
        }

        if (best != null) {
            best.assignRequest(request);
        } else {
            pendingRequests.add(request);
        }
    }

    private void dispatchPending() {
        Request req;
        while ((req = pendingRequests.poll()) != null) {
            dispatch(req);
        }
    }

    // -─────────────────────────────────────────────
    // State queries
    // -─────────────────────────────────────────────

    public boolean isAllIdle() {
        for (ScanElevator e : elevators) {
            if (e.getCurrentDirection() != Direction.IDLE) return false;
        }
        return true;
    }

    private boolean allPassengersDelivered() {
        int totalDelivered = 0;
        for (ScanElevator e : elevators) {
            totalDelivered += e.getPassengersDelivered();
            if (e.getPassengerCount() > 0 || e.getWaitingCount() > 0) return false;
        }
        return totalDelivered == allRequests.size();
    }

    // -─────────────────────────────────────────────
    // Getters
    // -─────────────────────────────────────────────

    public List<ScanElevator> getElevators() { return Collections.unmodifiableList(elevators); }
    public int getMinFloor() { return minFloor; }
    public int getMaxFloor() { return maxFloor; }

    /**
     * Returns a multi-line text visualization of the building and all elevators.
     */
    public String visualize() {
        StringBuilder sb = new StringBuilder();
        sb.append("=".repeat(50)).append("\n");
        for (int f = maxFloor; f >= minFloor; f--) {
            sb.append(String.format("F%2d |", f));
            for (ScanElevator e : elevators) {
                if (e.getCurrentFloor() == f) {
                    String dir = switch (e.getCurrentDirection()) {
                        case UP -> "^ ";
                        case DOWN -> "v ";
                        case IDLE -> "- ";
                    };
                    sb.append(String.format(" E%-2d%-2s", e.getId(), dir));
                } else if (e.getStops().contains(f)) {
                    sb.append("  *  ");
                } else {
                    sb.append("     ");
                }
            }
            sb.append("\n");
        }
        sb.append("=".repeat(50)).append("\n");
        for (ScanElevator e : elevators) {
            sb.append(String.format("E%d: floor=%d, dir=%s, stops=%d, pax=%d, delivered=%d, traveled=%d\n",
                    e.getId(), e.getCurrentFloor(), e.getCurrentDirection(),
                    e.getStopCount(), e.getPassengerCount(), e.getPassengersDelivered(), e.getFloorsTraveled()));
        }
        sb.append("=".repeat(50));
        return sb.toString();
    }
}

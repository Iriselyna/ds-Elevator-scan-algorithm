package elevator;

import java.util.*;

/**
 * A single elevator car using the SCAN (elevator) scheduling algorithm.
 *
 * SCAN behavior:
 *   - The elevator moves in one direction, servicing all stops ahead in that
 *     direction before reversing.
 *   - When no stops remain in the current direction, it switches to the
 *     opposite direction and continues.
 *   - If both directions are empty, it goes IDLE.
 *
 * The stop set (TreeSet) is kept sorted; getNextStop() implements the SCAN
 * selection: smallest stop >= floor when UP, largest stop <= floor when DOWN.
 */
public class ScanElevator {

    private final int id;
    private int currentFloor;
    private Direction currentDirection;

    /** All scheduled stop floors (both pickups and drop-offs). */
    private final TreeSet<Integer> stops;

    /** Passengers currently on board, keyed by their target floor. */
    private final Map<Integer, List<Request>> onboard;

    /** Passengers waiting to be picked up, keyed by the pickup floor. */
    private final Map<Integer, List<Request>> waiting;

    /** Statistics. */
    private int floorsTraveled;
    private int passengersDelivered;

    // ----------------------------------------------
    // Construction & configuration
    // ----------------------------------------------

    public ScanElevator(int id, int startFloor) {
        this.id = id;
        this.currentFloor = startFloor;
        this.currentDirection = Direction.IDLE;
        this.stops = new TreeSet<>();
        this.onboard = new HashMap<>();
        this.waiting = new HashMap<>();
        this.floorsTraveled = 0;
        this.passengersDelivered = 0;
    }

    // -─────────────────────────────────────────────
    // Public API
    // -─────────────────────────────────────────────

    /**
     * Assign a new passenger request to this elevator.
     * Called by the controller during dispatch.
     */
    public void assignRequest(Request request) {
        waiting.computeIfAbsent(request.getFromFloor(), k -> new ArrayList<>()).add(request);
        addStop(request.getFromFloor());
    }

    /**
     * Advance the elevator by one time unit (one floor). Returns the action
     * taken this step so the outside world can observe it.
     */
    public StepResult step() {
        Integer target = getNextStop();

        if (target == null) {
            currentDirection = Direction.IDLE;
            return new StepResult(id, currentFloor, Direction.IDLE, false, Collections.emptyList(), Collections.emptyList());
        }

        // Move toward target
        boolean moved = false;
        if (currentFloor < target) {
            currentFloor++;
            currentDirection = Direction.UP;
            floorsTraveled++;
            moved = true;
        } else if (currentFloor > target) {
            currentFloor--;
            currentDirection = Direction.DOWN;
            floorsTraveled++;
            moved = true;
        }

        // Check if we're at a stop
        boolean stopped = stops.contains(currentFloor);
        List<Request> boarded = Collections.emptyList();
        List<Request> alighted = Collections.emptyList();

        if (stopped) {
            stops.remove(currentFloor);

            // Drop off passengers whose target is this floor
            List<Request> arriving = onboard.remove(currentFloor);
            if (arriving != null) {
                alighted = new ArrayList<>(arriving);
                passengersDelivered += alighted.size();
            }

            // Pick up waiting passengers at this floor going the right direction
            List<Request> waitingHere = waiting.remove(currentFloor);
            if (waitingHere != null) {
                List<Request> boardNow = new ArrayList<>();
                for (Request r : waitingHere) {
                    if (!r.isPickedUp()) {
                        r.setPickedUp(true);
                        boardNow.add(r);
                        onboard.computeIfAbsent(r.getToFloor(), k -> new ArrayList<>()).add(r);
                        addStop(r.getToFloor());
                    }
                }
                if (!boardNow.isEmpty()) {
                    boarded = boardNow;
                }
                // Re-queue any unboarded passengers (shouldn't happen, but safe)
                List<Request> remaining = waitingHere.stream().filter(r -> !r.isPickedUp()).toList();
                if (!remaining.isEmpty()) {
                    waiting.put(currentFloor, new ArrayList<>(remaining));
                }
            }
        }

        return new StepResult(id, currentFloor, currentDirection, stopped, boarded, alighted);
    }

    // -─────────────────────────────────────────────
    // SCAN core — next-stop selection
    // -─────────────────────────────────────────────

    /**
     * Implements the SCAN (LOOK variant) next-stop selection.
     *
     * UP:    return the lowest stop >= currentFloor. If none, switch to DOWN
     *        and return the highest stop.
     * DOWN:  return the highest stop <= currentFloor. If none, switch to UP
     *        and return the lowest stop.
     * IDLE:  pick the nearest stop and set direction accordingly.
     *
     * @return the next floor to visit, or null if no stops exist
     */
    private Integer getNextStop() {
        if (stops.isEmpty()) {
            currentDirection = Direction.IDLE;
            return null;
        }

        switch (currentDirection) {
            case UP: {
                Integer next = stops.ceiling(currentFloor);
                if (next != null) return next;
                // No stops above -- reverse direction
                currentDirection = Direction.DOWN;
                return stops.floor(currentFloor);
            }
            case DOWN: {
                Integer next = stops.floor(currentFloor);
                if (next != null) return next;
                // No stops below -- reverse direction
                currentDirection = Direction.UP;
                return stops.ceiling(currentFloor);
            }
            case IDLE: {
                // Choose nearest stop
                Integer up = stops.ceiling(currentFloor);
                Integer down = stops.floor(currentFloor);
                int upDist = up == null ? Integer.MAX_VALUE : up - currentFloor;
                int downDist = down == null ? Integer.MAX_VALUE : currentFloor - down;
                if (upDist <= downDist) {
                    currentDirection = Direction.UP;
                    return up;
                } else {
                    currentDirection = Direction.DOWN;
                    return down;
                }
            }
            default:
                return null;
        }
    }

    // -─────────────────────────────────────────────
    // Cost estimation (for controller dispatch)
    // -─────────────────────────────────────────────

    /**
     * Estimates how many steps this elevator needs to reach the given floor.
     * Used by the controller to choose the best elevator for a new request.
     */
    public int estimateCost(int requestFloor, Direction requestDir) {
        if (stops.isEmpty()) {
            return Math.abs(currentFloor - requestFloor);
        }

        switch (currentDirection) {
            case UP:
                if (requestDir == Direction.UP && requestFloor >= currentFloor) {
                    return requestFloor - currentFloor;
                }
                // Must go to highest stop first, then come back
                return (stops.last() - currentFloor) + Math.abs(stops.last() - requestFloor);

            case DOWN:
                if (requestDir == Direction.DOWN && requestFloor <= currentFloor) {
                    return currentFloor - requestFloor;
                }
                // Must go to lowest stop first, then go back up
                return (currentFloor - stops.first()) + Math.abs(stops.first() - requestFloor);

            case IDLE:
                return Math.abs(currentFloor - requestFloor);

            default:
                return Math.abs(currentFloor - requestFloor);
        }
    }

    // -─────────────────────────────────────────────
    // Internal helpers
    // -─────────────────────────────────────────────

    private void addStop(int floor) {
        stops.add(floor);
    }

    // -─────────────────────────────────────────────
    // Getters (for display / testing)
    // -─────────────────────────────────────────────

    public int getId() { return id; }
    public int getCurrentFloor() { return currentFloor; }
    public Direction getCurrentDirection() { return currentDirection; }
    public int getStopCount() { return stops.size(); }
    public int getPassengerCount() {
        return onboard.values().stream().mapToInt(List::size).sum();
    }
    public int getWaitingCount() {
        return waiting.values().stream().mapToInt(List::size).sum();
    }
    public int getFloorsTraveled() { return floorsTraveled; }
    public int getPassengersDelivered() { return passengersDelivered; }

    public Set<Integer> getStops() {
        return Collections.unmodifiableSet(stops);
    }

    @Override
    public String toString() {
        return String.format("[E%d @%d %s stops=%d pax=%d]",
                id, currentFloor, currentDirection, stops.size(), getPassengerCount());
    }

    // -─────────────────────────────────────────────
    // Step result record
    // -─────────────────────────────────────────────

    public record StepResult(
            int elevatorId,
            int floor,
            Direction direction,
            boolean stopped,
            List<Request> boarded,
            List<Request> alighted
    ) {}
}

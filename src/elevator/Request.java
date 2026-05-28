package elevator;

/**
 * Represents a passenger trip from one floor to another.
 * The controller uses the fromFloor + direction for dispatch;
 * the elevator uses the toFloor after boarding.
 */
public class Request {
    private final int id;
    private final int fromFloor;
    private final int toFloor;
    private final Direction direction;
    private boolean pickedUp;

    private static int nextId = 1;

    public Request(int fromFloor, int toFloor) {
        if (fromFloor == toFloor) {
            throw new IllegalArgumentException("fromFloor and toFloor must be different");
        }
        this.id = nextId++;
        this.fromFloor = fromFloor;
        this.toFloor = toFloor;
        this.direction = fromFloor < toFloor ? Direction.UP : Direction.DOWN;
        this.pickedUp = false;
    }

    public int getId() { return id; }
    public int getFromFloor() { return fromFloor; }
    public int getToFloor() { return toFloor; }
    public Direction getDirection() { return direction; }
    public boolean isPickedUp() { return pickedUp; }
    public void setPickedUp(boolean pickedUp) { this.pickedUp = pickedUp; }

    @Override
    public String toString() {
        return "P" + id + "(" + fromFloor + "->" + toFloor + ")";
    }
}

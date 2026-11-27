package restaurant;

public class Table {
    private final int id;
    private String name;
    private int seats;
    private boolean reserved;

    public Table(int id, String name, int seats) throws InvalidInputException {
        this.id = id;
        setName(name);
        setSeats(seats);
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public int getSeats() { return seats; }
    public boolean isReserved() { return reserved; }
    public void setReserved(boolean reserved) { this.reserved = reserved; }

    public void setName(String name) throws InvalidInputException {
        if (name == null || name.isBlank() || name.contains("|"))
            throw new InvalidInputException("Table name must not be blank or contain '|'.");
        this.name = name.trim();
    }

    public void setSeats(int seats) throws InvalidInputException {
        if (seats < 1) throw new InvalidInputException("A table needs at least 1 seat.");
        this.seats = seats;
    }

    public String toCsv() { return id + "|" + name + "|" + seats + "|" + reserved; }
    @Override public String toString() { return name + " (" + seats + " seats)"; }
}

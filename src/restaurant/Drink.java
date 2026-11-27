package restaurant;

public class Drink extends MenuItem {
    public Drink(int id, String name, double price) throws InvalidInputException { super(id, name, price); }
    @Override public String getCategory() { return "Drink"; }
    @Override public int getPrepMinutes() { return 3; }
}

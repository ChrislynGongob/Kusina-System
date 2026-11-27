package restaurant;

public class Dessert extends MenuItem {
    public Dessert(int id, String name, double price) throws InvalidInputException { super(id, name, price); }
    @Override public String getCategory() { return "Dessert"; }
    @Override public int getPrepMinutes() { return 8; }
}

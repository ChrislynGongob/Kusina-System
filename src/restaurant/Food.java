package restaurant;

public class Food extends MenuItem {
    public Food(int id, String name, double price) throws InvalidInputException { super(id, name, price); }
    @Override public String getCategory() { return "Food"; }
    @Override public int getPrepMinutes() { return 20; }
}

package restaurant;

/** Abstract base class for everything on the menu. Subclasses define category and prep time. */
public abstract class MenuItem {
    private final int id;
    private String name;
    private double price;
    private boolean available = true;
    private boolean archived;

    protected MenuItem(int id, String name, double price) throws InvalidInputException {
        this.id = id;
        setName(name);
        setPrice(price);
    }

    /** Factory: builds the right subclass from a category name. */
    public static MenuItem create(String category, int id, String name, double price) throws InvalidInputException {
        switch (category.trim().toLowerCase()) {
            case "food": return new Food(id, name, price);
            case "drink": return new Drink(id, name, price);
            case "dessert": return new Dessert(id, name, price);
            default: throw new InvalidInputException("Unknown category '" + category + "' (use Food, Drink or Dessert).");
        }
    }

    public abstract String getCategory();
    public abstract int getPrepMinutes();

    public int getId() { return id; }
    public String getName() { return name; }
    public double getPrice() { return price; }
    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }
    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; if (archived) available = false; }

    public void setName(String name) throws InvalidInputException {
        if (name == null || name.isBlank() || name.contains("|"))
            throw new InvalidInputException("Name must not be blank or contain '|'.");
        this.name = name.trim();
    }

    public void setPrice(double price) throws InvalidInputException {
        if (!Double.isFinite(price) || price < 0) throw new InvalidInputException("Price must be a finite number that is 0 or more.");
        this.price = price;
    }

    public String toCsv() { return getCategory() + "|" + id + "|" + name + "|" + price + "|" + available + "|" + archived; }

    @Override
    public String toString() {
        return String.format("%3d  %-22s %-8s PHP %8.2f  ~%d min%s", id, name, getCategory(), price,
                getPrepMinutes(), archived ? "  [ARCHIVED]" : available ? "" : "  [SOLD OUT]");
    }
}

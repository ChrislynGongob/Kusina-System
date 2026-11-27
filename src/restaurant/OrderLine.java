package restaurant;

public class OrderLine {
    private final MenuItem item;
    private final String itemName;
    private final double unitPrice;
    private int quantity;

    public OrderLine(MenuItem item, int quantity) throws InvalidInputException {
        this(item, item.getName(), item.getPrice(), quantity);
    }

    public OrderLine(MenuItem item, String itemName, double unitPrice, int quantity) throws InvalidInputException {
        if (item == null || itemName == null || !Double.isFinite(unitPrice) || unitPrice < 0) throw new InvalidInputException("Invalid order item or price.");
        this.item = item; this.itemName = itemName; this.unitPrice = unitPrice;
        setQuantity(quantity);
    }

    public MenuItem getItem() { return item; }
    public String getItemName() { return itemName; }
    public double getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
    public double getTotal() { return unitPrice * quantity; }

    public void setQuantity(int quantity) throws InvalidInputException {
        if (quantity < 1) throw new InvalidInputException("Quantity must be at least 1.");
        this.quantity = quantity;
    }
}

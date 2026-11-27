package restaurant;

import java.util.*;
import java.time.LocalDateTime;

/** One kitchen order. table == null means take-out. */
public class Order {
    private final int id;
    private final Table table;
    private final String customer;
    private final String pickup;
    private final double packaging;
    private final List<OrderLine> lines = new ArrayList<>();
    private OrderStatus status = OrderStatus.NEW;
    private boolean paid;
    private boolean cancelled;
    private boolean departed;
    private boolean released;
    private int customerCount;
    private final LocalDateTime createdAt;
    private double cashTendered, change;

    public Order(int id, Table table, String customer, String pickup, double packaging) throws InvalidInputException {
        this(id, table, customer, pickup, packaging, table == null ? 0 : 1, LocalDateTime.now());
    }

    public Order(int id, Table table, String customer, String pickup, double packaging, int customerCount, LocalDateTime createdAt) throws InvalidInputException {
        if (!Double.isFinite(packaging) || packaging < 0) throw new InvalidInputException("Packaging fee must be finite and cannot be negative.");
        if (table != null && (customerCount < 1 || customerCount > table.getSeats())) throw new InvalidInputException("Customer count must be between 1 and table capacity.");
        this.id = id;
        this.table = table;
        this.customer = customer == null ? "" : customer.replace("|", " ").trim();
        this.pickup = pickup == null ? "" : pickup.replace("|", " ").trim();
        this.packaging = packaging;
        this.customerCount = customerCount;
        this.createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
    }

    public void addLine(MenuItem item, int qty) throws InvalidInputException { lines.add(new OrderLine(item, qty)); }
    public void addLine(OrderLine line) { lines.add(line); }
    public void clearLines() { lines.clear(); }

    public int getId() { return id; }
    public Table getTable() { return table; }
    public boolean isTakeOut() { return table == null; }
    public String getPickup() { return pickup.isEmpty() ? "ASAP" : pickup; }
    public double getPackaging() { return packaging; }
    public List<OrderLine> getLines() { return Collections.unmodifiableList(lines); }
    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }
    public boolean isPaid() { return paid; }
    public void setPaid(boolean paid) { this.paid = paid; }
    public boolean isCancelled() { return cancelled; }
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
    public boolean isDeparted() { return departed; }
    public void setDeparted(boolean departed) { this.departed = departed; }
    public boolean isReleased() { return released; }
    public void setReleased(boolean released) { this.released = released; }
    public int getCustomerCount() { return customerCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public double getCashTendered() { return cashTendered; }
    public double getChange() { return change; }
    public void setPayment(double cashTendered, double change) { this.cashTendered = cashTendered; this.change = change; }
    public boolean isEditable() { return !paid && !cancelled && status == OrderStatus.NEW; }
    public double itemsTotal() { return lines.stream().mapToDouble(OrderLine::getTotal).sum(); }
    public double getTotal() { return itemsTotal() + packaging; }

    public String label() {
        return isTakeOut() ? "Take-out" + (customer.isEmpty() ? "" : " - " + customer) : table.getName();
    }

    public String toCsv() {
        StringBuilder sb = new StringBuilder();
        for (OrderLine l : lines) sb.append(sb.length() > 0 ? ";" : "").append(l.getItem().getId()).append(":").append(l.getQuantity()).append(":").append(l.getUnitPrice()).append(":").append(Base64.getEncoder().encodeToString(l.getItemName().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        return id + "|" + (table == null ? 0 : table.getId()) + "|" + customer + "|" + pickup + "|" + packaging
                + "|" + status + "|" + paid + "|" + sb + "|" + createdAt + "|" + cancelled + "|" + departed + "|" + customerCount + "|" + cashTendered + "|" + change + "|" + released;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(String.format("#%d  %s  [%s]%s%s%n", id, label(), status,
                paid ? " PAID" : "", isTakeOut() ? "  pickup: " + getPickup() : ""));
        for (OrderLine l : lines) sb.append(String.format("      %d x %s @ PHP %.2f%n", l.getQuantity(), l.getItemName(), l.getUnitPrice()));
        return sb.append(String.format("      Total: PHP %.2f", getTotal())).toString();
    }
}

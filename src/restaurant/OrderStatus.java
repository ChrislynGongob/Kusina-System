package restaurant;

public enum OrderStatus {
    NEW, PREPARING, READY, SERVED;

    public OrderStatus next() { return ordinal() < values().length - 1 ? values()[ordinal() + 1] : this; }
    public boolean canAdvanceTo(OrderStatus next) { return ordinal() + 1 == next.ordinal(); }
}

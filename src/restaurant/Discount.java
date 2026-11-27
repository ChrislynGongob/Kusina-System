package restaurant;

/** Strategy interface: each discount type computes its own amount (polymorphism). */
public interface Discount {
    double amount(double subtotal);
    String label();
    default boolean isVatExempt() { return false; }
}

class NoDiscount implements Discount {
    public double amount(double subtotal) { return 0; }
    public String label() { return "none"; }
}

class PercentDiscount implements Discount {
    private final double percent;
    private final String label;
    private final boolean vatExempt;

    PercentDiscount(double percent, String label) throws InvalidInputException { this(percent, label, false); }
    PercentDiscount(double percent, String label, boolean vatExempt) throws InvalidInputException {
        if (!Double.isFinite(percent) || percent < 0 || percent > 100) throw new InvalidInputException("Percent must be a finite number between 0 and 100.");
        this.percent = percent;
        this.label = label;
        this.vatExempt = vatExempt;
    }

    public double amount(double subtotal) { return subtotal * percent / 100; }
    public String label() { return label; }
    public boolean isVatExempt() { return vatExempt; }
}

class FixedDiscount implements Discount {
    private final double value;

    FixedDiscount(double value) throws InvalidInputException {
        if (!Double.isFinite(value) || value < 0) throw new InvalidInputException("Discount must be finite and cannot be negative.");
        this.value = value;
    }

    public double amount(double subtotal) { return Math.min(value, subtotal); }
    public String label() { return "PHP " + value + " off"; }
}

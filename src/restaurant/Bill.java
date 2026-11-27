package restaurant;

import java.time.LocalDateTime;
import java.util.*;

/** A paid transaction with immutable line descriptions for receipt/history. */
public class Bill {
    private final int id;
    private final String label, discountLabel;
    private final boolean takeOut;
    private final double subtotal, discount, packaging, total, vat, cash, change;
    private final LocalDateTime dateTime;
    private final List<String> itemizedLines;
    private final List<Integer> orderIds;

    public Bill(int id, String label, boolean takeOut, double subtotal, double discount, String discountLabel, double packaging) {
        this(id, label, takeOut, subtotal, discount, discountLabel, packaging, subtotal - discount + packaging,
                (subtotal - discount + packaging) / 1.12 * .12, 0, 0, LocalDateTime.now(), Collections.emptyList());
    }
    public Bill(int id, String label, boolean takeOut, double subtotal, double discount, String discountLabel, double packaging,
                double total, double vat, double cash, double change, LocalDateTime dateTime, List<String> lines) {
        this(id,label,takeOut,subtotal,discount,discountLabel,packaging,total,vat,cash,change,dateTime,lines,Collections.emptyList());
    }
    public Bill(int id, String label, boolean takeOut, double subtotal, double discount, String discountLabel, double packaging,
                double total, double vat, double cash, double change, LocalDateTime dateTime, List<String> lines, List<Integer> orderIds) {
        this.id=id; this.label=label; this.takeOut=takeOut; this.subtotal=subtotal; this.discount=discount;
        this.discountLabel=discountLabel; this.packaging=packaging; this.total=total; this.vat=vat; this.cash=cash; this.change=change;
        this.dateTime=dateTime == null ? LocalDateTime.now() : dateTime; this.itemizedLines=new ArrayList<>(lines); this.orderIds=new ArrayList<>(orderIds);
    }
    public int getId() { return id; }
    public boolean isTakeOut() { return takeOut; }
    public double getTotal() { return total; }
    public double getVat() { return vat; }
    public double getDiscount() { return discount; }
    public double getSubtotal() { return subtotal; }
    public double getPackaging() { return packaging; }
    public String getDiscountLabel() { return discountLabel; }
    public double getCash() { return cash; }
    public double getChange() { return change; }
    public LocalDateTime getDateTime() { return dateTime; }
    public String getLabel() { return label; }
    public List<String> getItemizedLines() { return Collections.unmodifiableList(itemizedLines); }
    public List<Integer> getOrderIds() { return Collections.unmodifiableList(orderIds); }
    public String toCsv() {
        String payload = Base64.getEncoder().encodeToString(String.join("\n", itemizedLines).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String ids=orderIds.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
        return id+"|"+label+"|"+takeOut+"|"+subtotal+"|"+discount+"|"+discountLabel+"|"+packaging+"|"+dateTime+"|"+cash+"|"+change+"|"+vat+"|"+total+"|"+payload+"|"+ids;
    }
    @Override public String toString() {
        StringBuilder s = new StringBuilder(String.format("---- Receipt #%d : %s ----%nDate: %s%n", id, label, dateTime));
        for (String line : itemizedLines) s.append("  ").append(line).append(System.lineSeparator());
        s.append(String.format("Subtotal: PHP %.2f%nDiscount (%s): -PHP %.2f%nPackaging: PHP %.2f%nVAT included: PHP %.2f%nTOTAL PAID: PHP %.2f%nCash: PHP %.2f%nChange: PHP %.2f",
                subtotal, discountLabel, discount, packaging, vat, total, cash, change));
        return s.toString();
    }
}

package restaurant;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

/** Business rules and in-memory data for the console restaurant system. */
public class RestaurantService {
    private final List<MenuItem> menu=new ArrayList<>(); private final Map<Integer,MenuItem> menuIndex=new HashMap<>();
    private final List<Table> tables=new ArrayList<>(); private final List<Order> orders=new ArrayList<>(); private final List<Bill> bills=new ArrayList<>();
    private int menuSeq=1, tableSeq=1, orderSeq=1, billSeq=1;
    public MenuItem addItem(String category,int id,String name,double price)throws InvalidInputException{
        validateCategory(category); if(name==null||name.isBlank())throw new InvalidInputException("Name cannot be blank."); for(MenuItem x:menu) if(!x.isArchived()&&x.getName().equalsIgnoreCase(name.trim())) throw new InvalidInputException("An active menu item already has that name.");
        if(id<=0)id=menuSeq; if(menuIndex.containsKey(id))throw new InvalidInputException("Menu id "+id+" already exists.");
        MenuItem m=MenuItem.create(category,id,name,price); menu.add(m); menuIndex.put(id,m); menuSeq=Math.max(menuSeq,id+1); return m;
    }
    private void validateCategory(String c)throws InvalidInputException{if(c==null||!Arrays.asList("food","drink","dessert").contains(c.trim().toLowerCase(Locale.ROOT)))throw new InvalidInputException("Choose Food, Drink, or Dessert.");}
    public void editItem(int id,String name,double price,boolean available)throws InvalidInputException{MenuItem m=getItem(id); if(m.isArchived())throw new InvalidInputException("Restore this item before editing it."); if(name==null||name.isBlank()||name.contains("|"))throw new InvalidInputException("Name must not be blank or contain '|'.");if(!Double.isFinite(price)||price<0)throw new InvalidInputException("Price must be a finite number that is 0 or more.");for(MenuItem x:menu)if(x!=m&&!x.isArchived()&&x.getName().equalsIgnoreCase(name.trim()))throw new InvalidInputException("An active menu item already has that name."); m.setName(name);m.setPrice(price);m.setAvailable(available);}
    public void archiveItem(int id)throws InvalidInputException{getItem(id).setArchived(true);}
    /** Permanently removes unused items; items referenced by orders are archived to preserve history. */
    public boolean deleteOrArchiveItem(int id)throws InvalidInputException{MenuItem item=getItem(id);boolean usedByOrder=orders.stream().flatMap(o->o.getLines().stream()).anyMatch(line->line.getItem().getId()==id);if(usedByOrder){item.setArchived(true);return false;}menu.remove(item);menuIndex.remove(id);return true;}
    public void restoreItem(int id)throws InvalidInputException{MenuItem m=getItem(id);for(MenuItem x:menu)if(x!=m&&!x.isArchived()&&x.getName().equalsIgnoreCase(m.getName()))throw new InvalidInputException("Another active item uses that name.");m.setArchived(false);m.setAvailable(true);}
    public MenuItem getItem(int id)throws InvalidInputException{MenuItem m=menuIndex.get(id);if(m==null)throw new InvalidInputException("No menu item with id "+id+".");return m;}
    public void removeItem(int id)throws InvalidInputException{archiveItem(id);}
    public List<MenuItem> getMenu(){return Collections.unmodifiableList(menu);}
    public List<MenuItem> searchMenu(String k){String key=k.toLowerCase(Locale.ROOT);return menu.stream().filter(m->m.getName().toLowerCase(Locale.ROOT).contains(key)||m.getCategory().toLowerCase(Locale.ROOT).contains(key)).collect(Collectors.toList());}
    public List<MenuItem> sortedMenu(Comparator<MenuItem> c){List<MenuItem>x=new ArrayList<>(menu);x.sort(c);return x;}
    public Table addTable(int id,String name,int seats)throws InvalidInputException{if(id<=0)id=tableSeq;if(findTable(id)!=null)throw new InvalidInputException("Table id already exists.");Table t=new Table(id,name,seats);tables.add(t);tableSeq=Math.max(tableSeq,id+1);return t;}
    public void editTable(int id,String name,int seats)throws InvalidInputException{Table t=getTable(id);if(name==null||name.isBlank()||name.contains("|"))throw new InvalidInputException("Table name must not be blank or contain '|'.");if(seats<1)throw new InvalidInputException("A table needs at least 1 seat.");for(Order o:orders)if(o.getTable()==t&&!o.isCancelled()&&!o.isReleased()&&o.getCustomerCount()>seats)throw new InvalidInputException("Capacity is below the customer count on an active order.");t.setName(name);t.setSeats(seats);}
    public Table findTable(int id){return tables.stream().filter(t->t.getId()==id).findFirst().orElse(null);}
    public Table getTable(int id)throws InvalidInputException{Table t=findTable(id);if(t==null)throw new InvalidInputException("No table with id "+id+".");return t;}
    public void removeTable(int id)throws InvalidInputException{Table t=getTable(id);if(isTableOccupied(id))throw new InvalidInputException("That table is assigned to an active order.");tables.remove(t);}
    public List<Table> getTables(){return Collections.unmodifiableList(tables);}
    public void reserveTable(int id)throws InvalidInputException{Table t=getTable(id);if(isTableOccupied(id))throw new InvalidInputException("That table already has an active order.");t.setReserved(true);}
    public void clearTableReservation(int id)throws InvalidInputException{getTable(id).setReserved(false);}
    public boolean isTableOccupied(int id){return orders.stream().anyMatch(o->o.getTable()!=null&&o.getTable().getId()==id&&!o.isCancelled()&&!o.isReleased());}
    public List<Order> unpaidForTable(int id){return orders.stream().filter(o->!o.isPaid()&&!o.isCancelled()&&!o.isReleased()&&o.getTable()!=null&&o.getTable().getId()==id).collect(Collectors.toList());}
    public List<Order> activeForTable(int id){return orders.stream().filter(o->!o.isCancelled()&&!o.isReleased()&&o.getTable()!=null&&o.getTable().getId()==id).collect(Collectors.toList());}
    /** Releases a table only after its active orders have been paid, served, and marked departed. */
    public void releaseTable(int id)throws InvalidInputException{
        Table table=getTable(id);List<Order> active=activeForTable(id);
        for(Order order:active){if(!order.isPaid())throw new InvalidInputException("Cancel unpaid orders before freeing this table.");if(order.getStatus()!=OrderStatus.SERVED)throw new InvalidInputException("All paid orders must be marked Served before freeing this table.");if(!order.isDeparted())throw new InvalidInputException("Record customer departure before freeing this table.");}
        active.forEach(order->order.setReleased(true));table.setReserved(false);
    }
    /** Adds one menu item to the table's current unpaid order, creating it when needed. */
    public Order addItemToTable(int tableId,int itemId)throws InvalidInputException{return addItemToTable(tableId,itemId,1,0);}
    public Order addItemToTable(int tableId,int itemId,int customers,double packaging)throws InvalidInputException{
        Table table=getTable(tableId);MenuItem item=getItem(itemId);
        if(item.isArchived()||!item.isAvailable())throw new InvalidInputException(item.getName()+" is unavailable.");
        List<Order> active=unpaidForTable(tableId);
        Order target=active.stream().filter(o->!o.isDeparted()).max(Comparator.comparingInt(Order::getId)).orElse(null);
        if(target==null){Map<Integer,Integer> cart=new LinkedHashMap<>();cart.put(itemId,1);Order created=createOrder(table,"","",packaging,customers,cart);table.setReserved(false);return created;}
        if(!target.isEditable())throw new InvalidInputException("Only NEW unpaid orders can be modified. Send the paid order to the kitchen before placing another.");
        OrderLine line=target.getLines().stream().filter(l->l.getItem().getId()==itemId).findFirst().orElse(null);
        if(line==null)target.addLine(item,1);else line.setQuantity(line.getQuantity()+1);
        table.setReserved(false);return target;
    }
    public Order placeOrder(Integer tableId,String customer,String pickup,double packaging,Map<Integer,Integer> cart)throws InvalidInputException{return placeOrder(tableId,customer,pickup,packaging,tableId==null?0:1,cart);}
    public Order placeOrder(Integer tableId,String customer,String pickup,double packaging,int customers,Map<Integer,Integer> cart)throws InvalidInputException{
        if(cart==null||cart.isEmpty())throw new InvalidInputException("The order is empty.");Table t=tableId==null?null:getTable(tableId);
        if(t!=null){if(isTableOccupied(t.getId()))throw new InvalidInputException("That table already has an active reservation/order.");if(customers<1||customers>t.getSeats())throw new InvalidInputException("Customer count must be within table capacity.");}
        return createOrder(t,customer,pickup,packaging,customers,cart);
    }
    private Order createOrder(Table t,String customer,String pickup,double packaging,int customers,Map<Integer,Integer> cart)throws InvalidInputException{
        if(cart==null||cart.isEmpty())throw new InvalidInputException("The order is empty.");
        if(!Double.isFinite(packaging)||packaging<0)throw new InvalidInputException("Packaging fee must be a valid non-negative amount.");
        Order o=new Order(orderSeq,t,customer,pickup,packaging,customers,LocalDateTime.now());
        for(Map.Entry<Integer,Integer>e:cart.entrySet()){MenuItem m=getItem(e.getKey());if(m.isArchived()||!m.isAvailable())throw new InvalidInputException(m.getName()+" is unavailable.");o.addLine(m,e.getValue());}
        orders.add(o);orderSeq++;if(t!=null)t.setReserved(false);return o;
    }
    public Order getOrder(int id)throws InvalidInputException{return orders.stream().filter(o->o.getId()==id).findFirst().orElseThrow(()->new InvalidInputException("No order with id "+id+"."));}
    public void deleteOrder(int id)throws InvalidInputException{Order order=getOrder(id);if(order.getTable()!=null&&!order.isCancelled()&&!order.isReleased())throw new InvalidInputException("An occupied table order cannot be deleted before the customer departs and the table is released.");orders.remove(order);}
    public List<Order> searchOrders(String text){String k=text.toLowerCase(Locale.ROOT);return orders.stream().filter(o->String.valueOf(o.getId()).contains(k)||o.label().toLowerCase(Locale.ROOT).contains(k)).collect(Collectors.toList());}
    public void editOrder(int id,Map<Integer,Integer> cart)throws InvalidInputException{Order o=getOrder(id);if(!o.isEditable())throw new InvalidInputException("Only unpaid NEW orders can be edited.");if(cart==null||cart.isEmpty())throw new InvalidInputException("An order must contain at least one item.");List<OrderLine> next=new ArrayList<>();for(Map.Entry<Integer,Integer>e:cart.entrySet()){MenuItem m=getItem(e.getKey());if(m.isArchived()||!m.isAvailable())throw new InvalidInputException(m.getName()+" is unavailable.");OrderLine prior=o.getLines().stream().filter(l->l.getItem().getId()==m.getId()).findFirst().orElse(null);next.add(prior==null?new OrderLine(m,e.getValue()):new OrderLine(m,prior.getItemName(),prior.getUnitPrice(),e.getValue()));}o.clearLines();next.forEach(o::addLine);}
    /** First kitchen submission is a one-time action and is only valid for a paid NEW order. */
    public void sendToKitchen(int id)throws InvalidInputException{Order o=getOrder(id);if(o.isCancelled())throw new InvalidInputException("Cancelled orders cannot be sent to the kitchen.");if(!o.isPaid())throw new InvalidInputException("Payment must be completed before sending this order to the kitchen.");if(o.getStatus()!=OrderStatus.NEW)throw new InvalidInputException("This order has already been sent to the kitchen.");o.setStatus(OrderStatus.PREPARING);}
    /** Marks a paid order served after kitchen preparation. */
    public void markServed(int id)throws InvalidInputException{Order o=getOrder(id);if(o.isCancelled()||o.isReleased())throw new InvalidInputException("Cancelled or released orders cannot be served.");if(!o.isPaid())throw new InvalidInputException("Payment must be completed before this order can be served.");if(o.getStatus()!=OrderStatus.PREPARING)throw new InvalidInputException("Only Preparing orders can be marked Served.");o.setStatus(OrderStatus.SERVED);}
    public void advance(int id)throws InvalidInputException{Order o=getOrder(id);if(o.isCancelled()||o.isReleased())throw new InvalidInputException("Cancelled or released orders cannot advance.");if(!o.isPaid())throw new InvalidInputException("Payment must be completed before kitchen preparation can begin.");if(o.getStatus()==OrderStatus.NEW){sendToKitchen(id);return;}if(o.getStatus()==OrderStatus.PREPARING){markServed(id);return;}if(o.getStatus()==OrderStatus.READY){o.setStatus(OrderStatus.SERVED);return;}throw new InvalidInputException("Order is already Served.");}
    public void cancel(int id)throws InvalidInputException{Order o=getOrder(id);if(o.isPaid()||o.isCancelled())throw new InvalidInputException("Paid or already cancelled orders cannot be cancelled.");o.setCancelled(true);}
    public void markDeparted(int id)throws InvalidInputException{Order o=getOrder(id);if(o.isCancelled())throw new InvalidInputException("Cancelled orders do not have a customer departure to record.");if(!o.isPaid()||o.getStatus()!=OrderStatus.SERVED)throw new InvalidInputException("Record customer departure after payment and Served status.");if(o.isDeparted())throw new InvalidInputException("Customer departure is already recorded.");o.setDeparted(true);}
    public List<Order> getOrders(){return Collections.unmodifiableList(orders);} void restoreOrder(Order o){orders.add(o);orderSeq=Math.max(orderSeq,o.getId()+1);}
    public String preview(List<Order> pay,Discount d){double sub=pay.stream().flatMap(o->o.getLines().stream()).mapToDouble(OrderLine::getTotal).sum();double discount=d.amount(d.isVatExempt()?sub/1.12:sub);double pack=pay.stream().mapToDouble(Order::getPackaging).sum();double total=d.isVatExempt()?sub/1.12-discount+pack:sub-discount+pack;StringBuilder b=new StringBuilder("ITEMIZED BILL PREVIEW\n");for(Order o:pay)for(OrderLine l:o.getLines())b.append(String.format("%s  %d x PHP %.2f = PHP %.2f%n",l.getItemName(),l.getQuantity(),l.getUnitPrice(),l.getTotal()));b.append(String.format("Subtotal PHP %.2f%nDiscount (%s) -PHP %.2f%nPackaging PHP %.2f%nTotal PHP %.2f",sub,d.label(),discount,pack,total));return b.toString();}
    public Bill settle(List<Order> pay,Discount d,double cash)throws InvalidInputException{
        if(pay==null||pay.isEmpty())throw new InvalidInputException("Nothing to bill.");Set<Integer> seen=new HashSet<>();for(Order o:pay){if(o.isPaid()||o.isCancelled()||o.isReleased())throw new InvalidInputException("Only unpaid, active orders can be billed.");if(o.getStatus()!=OrderStatus.NEW)throw new InvalidInputException("Payment must be completed before the order is sent to the kitchen.");if(!seen.add(o.getId()))throw new InvalidInputException("An order cannot appear twice on the same bill.");}
        double sub=pay.stream().flatMap(o->o.getLines().stream()).mapToDouble(OrderLine::getTotal).sum(),pack=pay.stream().mapToDouble(Order::getPackaging).sum();double disc=Math.round(d.amount(d.isVatExempt()?sub/1.12:sub)*100)/100.0;double total=Math.round(((d.isVatExempt()?sub/1.12-disc:sub-disc)+pack)*100)/100.0;
        if(!Double.isFinite(cash)||cash<total)throw new InvalidInputException("Cash payment must be valid and at least PHP "+String.format(Locale.ROOT,"%.2f",total)+".");
        boolean exempt=d.isVatExempt();double vat=exempt?pack/1.12*.12:Math.max(0,(sub-disc+pack)/1.12*.12);List<String> lines=new ArrayList<>();for(Order o:pay)for(OrderLine l:o.getLines())lines.add(String.format(Locale.ROOT,"%s | %d x PHP %.2f = PHP %.2f",l.getItemName(),l.getQuantity(),l.getUnitPrice(),l.getTotal()));
        Bill b=new Bill(billSeq++,pay.get(0).label(),pay.get(0).isTakeOut(),sub,disc,d.label(),pack,total,vat,cash,total>cash?0:Math.round((cash-total)*100)/100.0,LocalDateTime.now(),lines,pay.stream().map(Order::getId).collect(Collectors.toList()));pay.forEach(o->{o.setPaid(true);o.setPayment(cash,b.getChange());});bills.add(b);return b;
    }
    public List<Bill> getBills(){return Collections.unmodifiableList(bills);} void restoreBill(Bill b){bills.add(b);billSeq=Math.max(billSeq,b.getId()+1);}
    public double sales(boolean takeOut){return bills.stream().filter(b->b.isTakeOut()==takeOut).mapToDouble(Bill::getTotal).sum();}
    public double sales(LocalDate from,LocalDate to){return bills.stream().filter(b->{LocalDate d=b.getDateTime().toLocalDate();return !d.isBefore(from)&&!d.isAfter(to);}).mapToDouble(Bill::getTotal).sum();}
    public Map<String,Integer> itemCounts(){Map<String,Integer> counts=new HashMap<>();for(Order o:orders)if(o.isPaid()&&!o.isCancelled())for(OrderLine l:o.getLines())counts.merge(l.getItemName(),l.getQuantity(),Integer::sum);return counts;}
}

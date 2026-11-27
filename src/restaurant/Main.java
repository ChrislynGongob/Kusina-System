package restaurant;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Console UI. Business rules live in RestaurantService. */
public class Main {
    private static final Scanner IN = new Scanner(System.in);
    private static final RestaurantService SERVICE = new RestaurantService();
    private static final DataStore STORE = new DataStore("data");
    private static final Pattern RECEIPT_LINE = Pattern.compile("^(.*) \\| (\\d+) x PHP ([\\d,.]+) = PHP ([\\d,.]+)$");
    private static boolean canSave = true;
    private static boolean initialized;
    private static String startupError;

    public static void main(String[] args) {
        initialize();

        boolean running = true;
        while (running) {
            ConsoleUI.clearScreen();
            showDashboard();
            ConsoleUI.section("MAIN MENU");
            ConsoleUI.navigationList(new String[][]{
                    {"1", "View Menu"}, {"2", "Manage Menu"}, {"3", "Search and Sort Menu"},
                    {"4", "Manage Tables"}, {"5", "Create New Order"}, {"6", "Manage Orders"},
                    {"7", "Billing and Payment"}, {"8", "Transaction History"},
                    {"9", "Sales Reports"}, {"0", "Save and Exit"}
            });

            try {
                switch (readInt("Select an option")) {
                    case 1: viewMenu(); break;
                    case 2: manageMenu(); break;
                    case 3: searchSortMenu(); break;
                    case 4: manageTables(); break;
                    case 5: createOrder(null); break;
                    case 6: manageOrders(); break;
                    case 7: billing(); break;
                    case 8: transactionHistory(); break;
                    case 9: salesReports(); break;
                    case 0:
                        if (confirm("Save and exit the system?")) {
                            save();
                            ConsoleUI.flushFeedback();
                            ConsoleUI.success("Goodbye. Thank you for using Kusina ni Lola.");
                            ConsoleUI.flushFeedback();
                            running = false;
                        }
                        break;
                    default: ConsoleUI.warning("Choose a menu option from 0 to 9.");
                }
                if (running) save();
            } catch (InvalidInputException e) {
                ConsoleUI.error(e.getMessage());
            } catch (ConsoleUI.InputClosedException e) {
                save();
                ConsoleUI.flushFeedback();
                ConsoleUI.info("Input closed. Exiting Kusina ni Lola.");
                running = false;
            }
        }
    }

    private static void showDashboard() {
        long activeOrders = SERVICE.getOrders().stream()
                .filter(o -> !o.isCancelled() && !o.isReleased()).count();
        long availableTables = SERVICE.getTables().stream()
                .filter(t -> !SERVICE.isTableOccupied(t.getId()) && !t.isReserved()).count();
        LocalDate today = LocalDate.now();
        ConsoleUI.header("RESTAURANT ORDERING SYSTEM", "Menu  |  Orders  |  Tables  |  Payments");
        ConsoleUI.info(String.format(Locale.ROOT,
                "Active orders: %d     Available tables: %d/%d     Today's sales: %s",
                activeOrders, availableTables, SERVICE.getTables().size(),
                ConsoleUI.money(SERVICE.sales(today, today))));
    }

    /** Loads the shared service once, using the same store and defaults for console and Swing. */
    static synchronized RestaurantService initialize() {
        if (initialized) return SERVICE;
        try {
            STORE.load(SERVICE);
        } catch (Exception e) {
            canSave = false;
            startupError = "Saved data could not be loaded; automatic saving is paused. " + e.getMessage();
            ConsoleUI.error(startupError);
        }
        if (canSave && (SERVICE.getMenu().isEmpty() || SERVICE.getTables().isEmpty())) seed();
        initialized = true;
        return SERVICE;
    }

    static String startupError() { return startupError; }

    private static void save() {
        String error = saveShared();
        if (error != null) ConsoleUI.error(error);
    }

    static String saveShared() {
        if (!canSave) {
            return "Save skipped because saved data could not be loaded safely.";
        }
        try {
            STORE.save(SERVICE);
            return null;
        } catch (IOException e) {
            return "Could not save data: " + e.getMessage();
        }
    }

    static void seed() {
        try {
            if (SERVICE.getMenu().isEmpty()) {
                String[][] items = {
                        {"Food", "Chicken Adobo", "220"}, {"Food", "Kare-Kare", "340"},
                        {"Food", "Sinigang na Baboy", "280"}, {"Food", "Lumpiang Shanghai", "150"},
                        {"Dessert", "Halo-Halo", "140"}, {"Dessert", "Leche Flan", "110"},
                        {"Drink", "Calamansi Juice", "80"}, {"Drink", "Iced Tea", "60"}
                };
                for (String[] item : items) SERVICE.addItem(item[0], 0, item[1], Double.parseDouble(item[2]));
            }
            if (SERVICE.getTables().isEmpty()) {
                int[] seats = {2, 2, 4, 4, 6};
                for (int count : seats) SERVICE.addTable(0,
                        "Table " + (SERVICE.getTables().size() + 1), count);
            }
        } catch (InvalidInputException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String ask(String prompt) {
        System.out.print(prompt + ": ");
        return IN.hasNextLine() ? IN.nextLine().trim() : "";
    }

    private static int readInt(String prompt) {
        while (true) {
            try {
                return Integer.parseInt(ask(prompt));
            } catch (NumberFormatException e) {
                ConsoleUI.warningNow("Enter a whole number.");
            }
        }
    }

    private static double readMoney(String prompt) {
        while (true) {
            try {
                double value = Double.parseDouble(ask(prompt));
                if (!Double.isFinite(value)) throw new NumberFormatException();
                return value;
            } catch (NumberFormatException e) {
                ConsoleUI.warningNow("Enter a finite number.");
            }
        }
    }

    private static boolean confirm(String prompt) {
        while (true) {
            String answer = ask(prompt + " (y/n)");
            if (answer.equalsIgnoreCase("y") || answer.equalsIgnoreCase("yes")) return true;
            if (answer.equalsIgnoreCase("n") || answer.equalsIgnoreCase("no") || answer.isEmpty()) return false;
            ConsoleUI.warningNow("Enter y or n.");
        }
    }

    private static double parseFinite(String input, String label) throws InvalidInputException {
        try {
            double value = Double.parseDouble(input);
            if (!Double.isFinite(value)) throw new NumberFormatException();
            return value;
        } catch (NumberFormatException e) {
            throw new InvalidInputException(label + " must be a valid finite number.");
        }
    }

    private static int parseWhole(String input, String label) throws InvalidInputException {
        try {
            return Integer.parseInt(input);
        } catch (NumberFormatException e) {
            throw new InvalidInputException(label + " must be a whole number.");
        }
    }

    private static void viewMenu() {
        ConsoleUI.header("MENU", "Current items grouped by category");
        printGroupedMenu(SERVICE.getMenu());
        backPrompt("Main Menu");
    }

    private static void printGroupedMenu(List<MenuItem> items) {
        String[][] groups = {{"Food", "FOOD"}, {"Drink", "DRINKS"}, {"Dessert", "DESSERTS"}};
        for (String[] group : groups) {
            List<MenuItem> matching = items.stream()
                    .filter(item -> item.getCategory().equalsIgnoreCase(group[0]))
                    .collect(Collectors.toList());
            ConsoleUI.section(group[1]);
            List<String[]> rows = new ArrayList<>();
            for (MenuItem item : matching) rows.add(menuRow(item));
            ConsoleUI.table(new String[]{"ID", "ITEM", "PRICE", "AVAILABILITY"}, rows);
        }
    }

    private static String[] menuRow(MenuItem item) {
        String availability = item.isArchived() ? "ARCHIVED"
                : item.isAvailable() ? "AVAILABLE" : "SOLD OUT";
        String color = item.isArchived() || !item.isAvailable() ? "33;1" : "32";
        return ConsoleUI.row(Integer.toString(item.getId()), item.getName(),
                ConsoleUI.money(item.getPrice()), ConsoleUI.status(availability, color));
    }

    private static void manageMenu() throws InvalidInputException {
        boolean back = false;
        boolean first = true;
        while (!back) {
            if (!first) ConsoleUI.clearScreen();
            first = false;
            ConsoleUI.menu("MANAGE MENU", new String[][]{
                    {"1", "Add item"}, {"2", "Edit item"}, {"3", "Archive item"},
                    {"4", "Restore item"}, {"0", "Back"}
            });
            switch (readInt("Select an option")) {
                case 1: addMenuItem(); break;
                case 2: editMenuItem(); break;
                case 3: archiveMenuItem(); break;
                case 4: restoreMenuItem(); break;
                case 0: back = true; break;
                default: ConsoleUI.warning("Choose one of the listed options.");
            }
        }
    }

    private static void addMenuItem() throws InvalidInputException {
        ConsoleUI.section("ADD MENU ITEM");
        MenuItem item = SERVICE.addItem(ask("Category (Food/Drink/Dessert)"), 0,
                ask("Item name"), readMoney("Price"));
        ConsoleUI.success("Added " + item.getName() + " with ID " + item.getId() + ".");
    }

    private static void editMenuItem() throws InvalidInputException {
        ConsoleUI.clearScreen();
        printGroupedMenu(SERVICE.getMenu());
        MenuItem old = SERVICE.getItem(readInt("Item ID to edit"));
        String name = ask("Name [" + old.getName() + "]");
        String priceText = ask("Price [" + String.format(Locale.ROOT, "%.2f", old.getPrice()) + "]");
        String availableText = ask("Availability (available/sold out) ["
                + (old.isAvailable() ? "available" : "sold out") + "]");
        boolean available = availableText.isEmpty() ? old.isAvailable()
                : parseAvailability(availableText);
        SERVICE.editItem(old.getId(), name.isEmpty() ? old.getName() : name,
                priceText.isEmpty() ? old.getPrice() : parseFinite(priceText, "Price"), available);
        ConsoleUI.success("Menu item updated.");
    }

    private static boolean parseAvailability(String input) throws InvalidInputException {
        if (input.equalsIgnoreCase("available")) return true;
        if (input.equalsIgnoreCase("sold out")) return false;
        throw new InvalidInputException("Enter 'available' or 'sold out'.");
    }

    private static void archiveMenuItem() throws InvalidInputException {
        ConsoleUI.clearScreen();
        printGroupedMenu(SERVICE.getMenu());
        int id = readInt("Item ID to archive");
        if (confirm("Archive item #" + id + "?")) {
            SERVICE.archiveItem(id);
            ConsoleUI.success("Menu item archived.");
        }
    }

    private static void restoreMenuItem() throws InvalidInputException {
        ConsoleUI.clearScreen();
        printGroupedMenu(SERVICE.getMenu());
        int id = readInt("Item ID to restore");
        if (confirm("Restore item #" + id + "?")) {
            SERVICE.restoreItem(id);
            ConsoleUI.success("Menu item restored and available.");
        }
    }

    private static void searchSortMenu() throws InvalidInputException {
        boolean back = false;
        while (!back) {
            ConsoleUI.clearScreen();
            ConsoleUI.menu("SEARCH AND SORT MENU", new String[][]{
                    {"1", "Search by name or category"}, {"2", "Sort menu"}, {"0", "Back"}
            });
            switch (readInt("Select an option")) {
                case 1:
                    ConsoleUI.clearScreen();
                    ConsoleUI.header("MENU SEARCH", "Matching names and categories");
                    printGroupedMenu(SERVICE.searchMenu(ask("Search keyword")));
                    backPrompt("Search and Sort Menu");
                    break;
                case 2: sortMenu(); break;
                case 0: back = true; break;
                default: ConsoleUI.warning("Choose Search, Sort, or Back.");
            }
        }
    }

    private static void sortMenu() throws InvalidInputException {
        ConsoleUI.clearScreen();
        ConsoleUI.menu("SORT MENU", new String[][]{
                {"1", "Price: low to high"}, {"2", "Price: high to low"},
                {"3", "Name"}, {"4", "Category"}, {"0", "Back"}
        });
        Comparator<MenuItem> comparator;
        switch (readInt("Sort by")) {
            case 0: return;
            case 1: comparator = Comparator.comparingDouble(MenuItem::getPrice); break;
            case 2: comparator = Comparator.comparingDouble(MenuItem::getPrice).reversed(); break;
            case 3: comparator = Comparator.comparing(MenuItem::getName, String.CASE_INSENSITIVE_ORDER); break;
            case 4: comparator = Comparator.comparing(MenuItem::getCategory)
                    .thenComparing(MenuItem::getName, String.CASE_INSENSITIVE_ORDER); break;
            default: throw new InvalidInputException("Choose one of the listed sort options.");
        }
        printGroupedMenu(SERVICE.sortedMenu(comparator));
        backPrompt("Search and Sort Menu");
    }

    private static void manageTables() throws InvalidInputException {
        boolean back = false;
        boolean first = true;
        while (!back) {
            if (!first) ConsoleUI.clearScreen();
            first = false;
            showTables();
            ConsoleUI.section("TABLE ACTIONS");
            ConsoleUI.navigationList(new String[][]{
                    {"1", "Add table"}, {"2", "Edit table"},
                    {"3", "Remove table"}, {"4", "Reserve table"},
                    {"5", "Free table"}, {"0", "Back"}
            });
            switch (readInt("Select an option")) {
                case 1:
                    SERVICE.addTable(0, ask("Table name"), readInt("Seating capacity"));
                    ConsoleUI.success("Table added.");
                    break;
                case 2: editTable(); break;
                case 3: removeTable(); break;
                case 4: reserveTable(); break;
                case 5: freeTable(); break;
                case 0: back = true; break;
                default: ConsoleUI.warning("Choose one of the listed options.");
            }
        }
    }

    private static void showTables() {
        ConsoleUI.section("TABLES - availability and active order assignments");
        List<String[]> rows = new ArrayList<>();
        for (Table table : SERVICE.getTables()) {
            List<String> orderIds = SERVICE.getOrders().stream()
                    .filter(order -> order.getTable() != null
                            && order.getTable().getId() == table.getId()
                            && !order.isCancelled() && !order.isReleased())
                    .map(order -> "#" + order.getId()).collect(Collectors.toList());
            boolean occupied = SERVICE.isTableOccupied(table.getId());
            rows.add(ConsoleUI.row(Integer.toString(table.getId()), table.getName(),
                    table.getSeats() + " seats",
                    ConsoleUI.status(occupied ? "OCCUPIED" : table.isReserved() ? "RESERVED" : "AVAILABLE", occupied ? "33;1" : table.isReserved() ? "36" : "32"),
                    orderIds.isEmpty() ? "-" : String.join(", ", orderIds)));
        }
        ConsoleUI.table(new String[]{"TABLE", "NAME", "CAPACITY", "STATUS", "ACTIVE ORDERS"}, rows);
    }

    private static void editTable() throws InvalidInputException {
        Table table = SERVICE.getTable(readInt("Table ID to edit"));
        String name = ask("Name [" + table.getName() + "]");
        String capacity = ask("Seats [" + table.getSeats() + "]");
        SERVICE.editTable(table.getId(), name.isEmpty() ? table.getName() : name,
                capacity.isEmpty() ? table.getSeats() : parseWhole(capacity, "Seats"));
        ConsoleUI.success("Table details updated.");
    }

    private static void removeTable() throws InvalidInputException {
        int id = readInt("Table ID to remove");
        if (confirm("Remove table #" + id + "?")) {
            SERVICE.removeTable(id);
            ConsoleUI.success("Table removed.");
        }
    }

    private static void reserveTable() throws InvalidInputException {
        Table table=SERVICE.getTable(readInt("Table ID to reserve"));
        if(confirm("Reserve "+table.getName()+"?")){SERVICE.reserveTable(table.getId());ConsoleUI.success("Table reserved.");}
    }

    private static void freeTable() throws InvalidInputException {
        int id=readInt("Table ID to free");boolean confirmed=false;
        List<Order> unpaid=SERVICE.unpaidForTable(id);
        if(!unpaid.isEmpty()){
            if(!confirm("Cancel the unpaid order(s) and free this table?"))return;
            for(Order order:unpaid)SERVICE.cancel(order.getId());
            confirmed=true;
        }
        List<Order> active=SERVICE.activeForTable(id);
        for(Order order:active){
            if(!order.isPaid())throw new InvalidInputException("Cancel unpaid orders before freeing this table.");
            if(order.getStatus()!=OrderStatus.SERVED)throw new InvalidInputException("All paid orders must be marked Served before freeing this table.");
            if(!order.isDeparted())throw new InvalidInputException("Record customer departure before freeing this table.");
        }
        if(!active.isEmpty()){
            if(!confirm("Confirm the customer has left and free this table?"))return;
        }else if(!confirmed&&!confirm("Release this table or reservation?"))return;
        SERVICE.releaseTable(id);ConsoleUI.success("Table released.");
    }

    private static void createOrder(Order editing) throws InvalidInputException {
        boolean takeOut;
        Integer tableId = null;
        String customer = "";
        String pickup = "";
        double packaging = 0;
        int customers = 0;
        Map<Integer, Integer> initialCart = new LinkedHashMap<>();

        if (editing != null) {
            takeOut = editing.isTakeOut();
            if (!takeOut) {
                tableId = editing.getTable().getId();
                customers = editing.getCustomerCount();
            }
            for (OrderLine line : editing.getLines()) {
                initialCart.put(line.getItem().getId(), line.getQuantity());
            }
        } else {
            ConsoleUI.menu("NEW ORDER", new String[][]{{"1", "Dine-in"}, {"2", "Take-out"}, {"0", "Back"}});
            int type = readInt("Order type");
            if (type == 0) return;
            if (type != 1 && type != 2) throw new InvalidInputException("Choose Dine-in, Take-out, or Back.");
            takeOut = type == 2;

            if (takeOut) {
                customer = ask("Customer name (optional)");
                pickup = ask("Pickup time HH:mm (blank for ASAP)");
                if (!pickup.isEmpty()) {
                    try {
                        LocalTime.parse(pickup, DateTimeFormatter.ofPattern("HH:mm"));
                    } catch (Exception e) {
                        throw new InvalidInputException("Pickup time must use HH:mm, for example 18:30.");
                    }
                }
                String fee = ask("Packaging fee [20.00]");
                packaging = fee.isEmpty() ? 20 : parseFinite(fee, "Packaging fee");
            } else {
                showTables();
                tableId = readInt("Available table number");
                customers = readInt("Number of customers");
            }
        }

        Map<Integer, Integer> cart = collectCart(initialCart, editing);
        if (cart.isEmpty()) throw new InvalidInputException("An order must contain at least one item.");
        showOrderSummary(cart, editing, packaging);
        if (!confirm(editing == null ? "Confirm this order?" : "Save these order changes?")) return;

        if (editing == null) {
            Order order = SERVICE.placeOrder(takeOut ? null : tableId, customer, pickup,
                    packaging, customers, cart);
            ConsoleUI.success("Order #" + order.getId() + " placed.");
        } else {
            SERVICE.editOrder(editing.getId(), cart);
            ConsoleUI.success("Order #" + editing.getId() + " updated.");
        }
    }

    private static Map<Integer, Integer> collectCart(Map<Integer, Integer> starting,
                                                       Order editing) throws InvalidInputException {
        Map<Integer, Integer> cart = new LinkedHashMap<>(starting);
        while (true) {
            ConsoleUI.clearScreen();
            ConsoleUI.section("ORDER CART");
            ConsoleUI.table(new String[]{"ID", "ITEM", "QTY", "UNIT PRICE", "SUBTOTAL"},
                    cartRows(cart, editing));
            ConsoleUI.info("Running total: " + ConsoleUI.money(cartTotal(cart, editing)));
            ConsoleUI.info("Enter 0 to remove an item, or leave the item ID blank to continue.");
            printGroupedMenu(SERVICE.getMenu().stream().filter(item -> !item.isArchived())
                    .collect(Collectors.toList()));
            String rawId = ask("Menu item ID");
            if (rawId.isEmpty()) return cart;
            int id;
            try {
                id = Integer.parseInt(rawId);
            } catch (NumberFormatException e) {
                ConsoleUI.warningNow("Enter a valid item ID.");
                continue;
            }
            if (id == 0) {
                cart.remove(readInt("Item ID to remove"));
                continue;
            }
            try {
                MenuItem item = SERVICE.getItem(id);
                if (item.isArchived() || !item.isAvailable()) {
                    ConsoleUI.warningNow("That item is unavailable.");
                    continue;
                }
                int quantity = readInt("Quantity for " + item.getName());
                if (quantity < 1) {
                    ConsoleUI.warningNow("Quantity must be at least 1.");
                    continue;
                }
                cart.put(id, quantity);
            } catch (InvalidInputException e) {
                ConsoleUI.error(e.getMessage());
            }
        }
    }

    private static List<String[]> cartRows(Map<Integer, Integer> cart, Order editing) {
        List<String[]> rows = new ArrayList<>();
        for (Map.Entry<Integer, Integer> entry : cart.entrySet()) {
            MenuItem item;
            try {
                item = SERVICE.getItem(entry.getKey());
            } catch (InvalidInputException e) {
                continue;
            }
            OrderLine old = findLine(editing, entry.getKey());
            String name = old == null ? item.getName() : old.getItemName();
            double price = old == null ? item.getPrice() : old.getUnitPrice();
            rows.add(ConsoleUI.row(Integer.toString(entry.getKey()), name,
                    Integer.toString(entry.getValue()), ConsoleUI.money(price),
                    ConsoleUI.money(price * entry.getValue())));
        }
        return rows;
    }

    private static OrderLine findLine(Order order, int itemId) {
        if (order == null) return null;
        return order.getLines().stream().filter(line -> line.getItem().getId() == itemId)
                .findFirst().orElse(null);
    }

    private static double cartTotal(Map<Integer, Integer> cart, Order editing) {
        double total = 0;
        for (Map.Entry<Integer, Integer> entry : cart.entrySet()) {
            OrderLine old = findLine(editing, entry.getKey());
            if (old != null) total += old.getUnitPrice() * entry.getValue();
            else {
                try {
                    total += SERVICE.getItem(entry.getKey()).getPrice() * entry.getValue();
                } catch (InvalidInputException ignored) { }
            }
        }
        return total;
    }

    private static void showOrderSummary(Map<Integer, Integer> cart, Order editing, double packaging) {
        ConsoleUI.clearScreen();
        ConsoleUI.header("ORDER SUMMARY", "Review items before confirmation");
        ConsoleUI.table(new String[]{"ID", "ITEM", "QTY", "UNIT PRICE", "SUBTOTAL"}, cartRows(cart, editing));
        ConsoleUI.info("Items: " + ConsoleUI.money(cartTotal(cart, editing))
                + "     Packaging: " + ConsoleUI.money(packaging)
                + "     Total: " + ConsoleUI.money(cartTotal(cart, editing) + packaging));
    }

    private static void manageOrders() throws InvalidInputException {
        boolean back = false;
        boolean first = true;
        while (!back) {
            if (!first) ConsoleUI.clearScreen();
            first = false;
            showOrders(SERVICE.getOrders());
            ConsoleUI.section("ORDER ACTIONS");
            ConsoleUI.navigationList(new String[][]{
                    {"1", "Search orders"}, {"2", "Edit NEW order"}, {"3", "Advance kitchen status"},
                    {"4", "Cancel order"}, {"5", "Record customer departure"}, {"0", "Back"}
            });
            switch (readInt("Select an option")) {
                case 1:
                    ConsoleUI.clearScreen();
                    ConsoleUI.header("SEARCH ORDERS", "Search by order ID, customer, or table");
                    String search = ask("Search");
                    ConsoleUI.clearScreen();
                    showOrders(SERVICE.searchOrders(search));
                    backPrompt("Manage Orders");
                    break;
                case 2: editOrder(); break;
                case 3:
                    SERVICE.advance(readInt("Order ID"));
                    ConsoleUI.success("Order status advanced.");
                    break;
                case 4: cancelOrder(); break;
                case 5:
                    SERVICE.markDeparted(readInt("Order ID"));
                    ConsoleUI.success("Customer departure recorded. Use Free table to release the table.");
                    break;
                case 0: back = true; break;
                default: ConsoleUI.warning("Choose one of the listed options.");
            }
        }
    }

    private static void showOrders(List<Order> orders) {
        ConsoleUI.section("ORDERS - kitchen status and payment status");
        List<String[]> rows = new ArrayList<>();
        for (Order order : orders) {
            String status = order.isCancelled() ? "CANCELLED" : order.getStatus().toString();
            String statusColor = order.isCancelled() ? "31;1" : order.getStatus() == OrderStatus.SERVED ? "32"
                    : order.getStatus() == OrderStatus.PREPARING ? "33" : "36";
            String payment = order.isPaid() ? "PAID" : "UNPAID";
            String place = order.isTakeOut() ? order.label() : order.getTable().getName();
            rows.add(ConsoleUI.row("#" + order.getId(), place,
                    ConsoleUI.status(status, statusColor),
                    ConsoleUI.status(payment, order.isPaid() ? "32" : "33"),
                    ConsoleUI.money(order.getTotal())));
        }
        ConsoleUI.table(new String[]{"ORDER", "TYPE / TABLE", "ORDER STATUS", "PAYMENT", "TOTAL"}, rows);
    }

    private static void editOrder() throws InvalidInputException {
        Order order = SERVICE.getOrder(readInt("Order ID to edit"));
        if (!order.isEditable()) throw new InvalidInputException("Only NEW unpaid orders can be edited.");
        createOrder(order);
    }

    private static void cancelOrder() throws InvalidInputException {
        int id = readInt("Order ID to cancel");
        if (confirm("Cancel order #" + id + "?")) {
            SERVICE.cancel(id);
            ConsoleUI.success("Order cancelled and retained in history.");
        }
    }

    private static void billing() throws InvalidInputException {
        int tableId = readInt("Table ID (0 for take-out, -1 to go back)");
        if (tableId == -1) return;
        List<Order> toPay;
        if (tableId == 0) {
            Order order = SERVICE.getOrder(readInt("Take-out order ID"));
            if (!order.isTakeOut()) throw new InvalidInputException("That order is not take-out.");
            toPay = Collections.singletonList(order);
        } else {
            toPay = SERVICE.unpaidForTable(tableId);
        }
        if (toPay.isEmpty()) throw new InvalidInputException("No unpaid order was found.");

        ConsoleUI.menu("DISCOUNT", new String[][]{
                {"1", "No discount"}, {"2", "Senior Citizen 20%"}, {"3", "PWD 20%"},
                {"4", "Custom percentage"}, {"5", "Fixed amount"}, {"0", "Back"}
        });
        Discount discount;
        switch (readInt("Discount option")) {
            case 0: return;
            case 1: discount = new NoDiscount(); break;
            case 2: discount = new PercentDiscount(20, "Senior Citizen 20% (VAT exempt)", true); break;
            case 3: discount = new PercentDiscount(20, "PWD 20% (VAT exempt)", true); break;
            case 4: discount = new PercentDiscount(readMoney("Discount percentage"), "Custom percent"); break;
            case 5: discount = new FixedDiscount(readMoney("Discount amount")); break;
            default: throw new InvalidInputException("Choose one of the listed discount options.");
        }

        showBillPreview(toPay, discount);
        double cash = readMoney("Cash received");
        if (!confirm("Confirm payment?")) return;
        Bill bill = SERVICE.settle(toPay, discount, cash);
        ConsoleUI.clearScreen();
        printReceipt(bill);
        ConsoleUI.success("Payment completed and saved.");
        backPrompt("Main Menu");
    }

    private static void showBillPreview(List<Order> orders, Discount discount) {
        ConsoleUI.clearScreen();
        double subtotal = orders.stream().flatMap(order -> order.getLines().stream())
                .mapToDouble(OrderLine::getTotal).sum();
        double packaging = orders.stream().mapToDouble(Order::getPackaging).sum();
        double discountAmount = discount.amount(discount.isVatExempt() ? subtotal / 1.12 : subtotal);
        double total = discount.isVatExempt()
                ? subtotal / 1.12 - discountAmount + packaging
                : subtotal - discountAmount + packaging;
        double vat = discount.isVatExempt() ? packaging / 1.12 * .12
                : Math.max(0, (subtotal - discountAmount + packaging) / 1.12 * .12);
        ConsoleUI.header("BILL PREVIEW", "Check all charges before entering payment");
        ConsoleUI.table(new String[]{"ITEM", "QTY", "UNIT PRICE", "SUBTOTAL"}, billRows(orders));
        ConsoleUI.info("Subtotal: " + ConsoleUI.money(subtotal));
        ConsoleUI.info("Discount (" + discount.label() + "): -" + ConsoleUI.money(discountAmount));
        ConsoleUI.info("Packaging: " + ConsoleUI.money(packaging));
        ConsoleUI.info("VAT included: " + ConsoleUI.money(vat));
        ConsoleUI.info("Total due: " + ConsoleUI.money(total));
    }

    private static List<String[]> billRows(List<Order> orders) {
        List<String[]> rows = new ArrayList<>();
        for (Order order : orders) {
            for (OrderLine line : order.getLines()) {
                rows.add(ConsoleUI.row(line.getItemName(), Integer.toString(line.getQuantity()),
                        ConsoleUI.money(line.getUnitPrice()), ConsoleUI.money(line.getTotal())));
            }
        }
        return rows;
    }

    private static void printReceipt(Bill bill) {
        ConsoleUI.header("RECEIPT", "Transaction #" + bill.getId());
        LocalDateTime dateTime = bill.getDateTime();
        ConsoleUI.info("Date: " + dateTime.toLocalDate() + "     Time: "
                + dateTime.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
        ConsoleUI.info("Order type: " + (bill.isTakeOut() ? "Take-out" : "Dine-in")
                + "     For: " + bill.getLabel());
        List<String[]> rows = new ArrayList<>();
        for (String line : bill.getItemizedLines()) {
            Matcher match = RECEIPT_LINE.matcher(line);
            if (match.matches()) {
                rows.add(ConsoleUI.row(match.group(1), match.group(2),
                        "PHP " + match.group(3), "PHP " + match.group(4)));
            } else {
                rows.add(ConsoleUI.row(line, "", "", ""));
            }
        }
        ConsoleUI.table(new String[]{"ITEM", "QTY", "UNIT PRICE", "SUBTOTAL"}, rows);
        ConsoleUI.info("Subtotal: " + ConsoleUI.money(bill.getSubtotal()));
        ConsoleUI.info("Discount (" + bill.getDiscountLabel() + "): -" + ConsoleUI.money(bill.getDiscount()));
        ConsoleUI.info("Packaging: " + ConsoleUI.money(bill.getPackaging()));
        ConsoleUI.info("VAT included: " + ConsoleUI.money(bill.getVat()));
        ConsoleUI.section("PAYMENT");
        ConsoleUI.info("TOTAL: " + ConsoleUI.money(bill.getTotal()));
        ConsoleUI.info("Cash received: " + ConsoleUI.money(bill.getCash()));
        ConsoleUI.info("Change: " + ConsoleUI.money(bill.getChange()));
        ConsoleUI.info("Thank you for dining with us.");
    }

    private static void transactionHistory() {
        boolean back = false;
        boolean first = true;
        while (!back) {
            if (!first) ConsoleUI.clearScreen();
            first = false;
            ConsoleUI.menu("TRANSACTION HISTORY", new String[][]{
                    {"1", "Search and view transactions"}, {"0", "Back"}
            });
            int choice = readInt("Select an option");
            if (choice == 0) {
                back = true;
            } else if (choice == 1) {
                showHistory();
            } else {
                ConsoleUI.warning("Choose Search or Back.");
            }
        }
    }

    private static void showHistory() {
        String key = ask("Search transaction ID, label, date, or blank for all").toLowerCase(Locale.ROOT);
        List<Bill> bills = SERVICE.getBills().stream()
                .filter(bill -> key.isEmpty()
                        || Integer.toString(bill.getId()).contains(key)
                        || bill.getLabel().toLowerCase(Locale.ROOT).contains(key)
                        || bill.getDateTime().toString().toLowerCase(Locale.ROOT).contains(key))
                .collect(Collectors.toList());
        ConsoleUI.clearScreen();
        ConsoleUI.menu("SORT TRANSACTIONS", new String[][]{
                {"1", "Newest first"}, {"2", "Oldest first"},
                {"3", "Highest amount"}, {"0", "Back"}
        });
        switch (readInt("Sort by")) {
            case 0: return;
            case 1: bills.sort(Comparator.comparing(Bill::getDateTime).reversed()); break;
            case 2: bills.sort(Comparator.comparing(Bill::getDateTime)); break;
            case 3: bills.sort(Comparator.comparingDouble(Bill::getTotal).reversed()); break;
            default: ConsoleUI.warning("Unknown sort option; showing newest first.");
        }
        ConsoleUI.clearScreen();
        List<String[]> rows = new ArrayList<>();
        for (Bill bill : bills) rows.add(ConsoleUI.row("#" + bill.getId(),
                bill.getDateTime().toString().replace('T', ' '),
                bill.isTakeOut() ? "Take-out" : "Dine-in", bill.getLabel(),
                ConsoleUI.money(bill.getTotal())));
        ConsoleUI.header("PAID TRANSACTIONS", null);
        ConsoleUI.table(new String[]{"ID", "DATE / TIME", "TYPE", "LABEL", "TOTAL"}, rows);
        List<Order> cancelled = SERVICE.getOrders().stream().filter(Order::isCancelled)
                .collect(Collectors.toList());
        if (!cancelled.isEmpty()) {
            ConsoleUI.section("CANCELLED ORDERS");
            List<String[]> cancelledRows = cancelled.stream().map(order -> ConsoleUI.row(
                    "#" + order.getId(), order.getCreatedAt().toString().replace('T', ' '),
                    order.label(), "CANCELLED", ConsoleUI.money(order.getTotal())))
                    .collect(Collectors.toList());
            ConsoleUI.table(new String[]{"ID", "DATE / TIME", "ORDER", "STATUS", "TOTAL"}, cancelledRows);
        }
        backPrompt("Transaction History");
    }

    private static void salesReports() throws InvalidInputException {
        boolean back = false;
        boolean first = true;
        while (!back) {
            if (!first) ConsoleUI.clearScreen();
            first = false;
            ConsoleUI.menu("SALES REPORTS", new String[][]{
                    {"1", "Today"}, {"2", "This month"}, {"3", "Custom date range"},
                    {"4", "All time"}, {"0", "Back"}
            });
            switch (readInt("Select report")) {
                case 1: showReport(LocalDate.now(), LocalDate.now(), "Today"); break;
                case 2:
                    YearMonth month = YearMonth.now();
                    showReport(month.atDay(1), month.atEndOfMonth(), "This month");
                    break;
                case 3: customReport(); break;
                case 4: showReport(null, null, "All time"); break;
                case 0: back = true; break;
                default: ConsoleUI.warning("Choose one of the listed reports.");
            }
        }
    }

    private static void customReport() throws InvalidInputException {
        LocalDate from = readDate("Start date (YYYY-MM-DD)");
        LocalDate to = readDate("End date (YYYY-MM-DD)");
        if (to.isBefore(from)) throw new InvalidInputException("End date must be on or after start date.");
        showReport(from, to, "Custom range");
    }

    private static LocalDate readDate(String prompt) throws InvalidInputException {
        String value = ask(prompt);
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            throw new InvalidInputException("Enter a valid date using YYYY-MM-DD.");
        }
    }

    private static void showReport(LocalDate from, LocalDate to, String title) {
        ConsoleUI.clearScreen();
        List<Bill> bills = SERVICE.getBills().stream()
                .filter(bill -> from == null || (!bill.getDateTime().toLocalDate().isBefore(from)
                        && !bill.getDateTime().toLocalDate().isAfter(to)))
                .collect(Collectors.toList());
        double sales = bills.stream().mapToDouble(Bill::getTotal).sum();
        double discounts = bills.stream().mapToDouble(Bill::getDiscount).sum();
        long cancelled = SERVICE.getOrders().stream().filter(Order::isCancelled)
                .filter(order -> from == null || (!order.getCreatedAt().toLocalDate().isBefore(from)
                        && !order.getCreatedAt().toLocalDate().isAfter(to))).count();
        ConsoleUI.header("SALES REPORT", title + (from == null ? "" : "  " + from + " to " + to));
        ConsoleUI.table(new String[]{"SUMMARY", "VALUE"}, Arrays.asList(
                ConsoleUI.row("Total sales", ConsoleUI.money(sales)),
                ConsoleUI.row("Discounts granted", ConsoleUI.money(discounts)),
                ConsoleUI.row("Completed / paid orders", Long.toString(bills.size())),
                ConsoleUI.row("Cancelled orders", Long.toString(cancelled))));
        ConsoleUI.section("SALES BY ORDER TYPE");
        double dineIn = bills.stream().filter(bill -> !bill.isTakeOut()).mapToDouble(Bill::getTotal).sum();
        double takeOut = bills.stream().filter(Bill::isTakeOut).mapToDouble(Bill::getTotal).sum();
        ConsoleUI.table(new String[]{"TYPE", "SALES"}, Arrays.asList(
                ConsoleUI.row("Dine-in", ConsoleUI.money(dineIn)),
                ConsoleUI.row("Take-out", ConsoleUI.money(takeOut))));
        ConsoleUI.section("BEST-SELLING ITEMS (ALL TIME)");
        List<String[]> itemRows = SERVICE.itemCounts().entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .map(entry -> ConsoleUI.row(entry.getKey(), Integer.toString(entry.getValue())))
                .collect(Collectors.toList());
        ConsoleUI.table(new String[]{"ITEM", "QUANTITY SOLD"}, itemRows);
        backPrompt("Sales Reports");
    }

    private static void backPrompt(String destination) {
        while (true) {
            String input = ConsoleUI.prompt(IN, "[0] Back to " + destination);
            if (input.equals("0")) return;
            ConsoleUI.warningNow("Enter 0 to return to " + destination + ".");
        }
    }
}

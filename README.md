# Kusina ni Lola: Restaurant Ordering System

A Java 11+ console application for managing a small restaurant's menu, tables, dine-in and take-out orders, payments, transaction history, and sales reports. Data is stored in pipe-delimited files under `data/`; no database or external library is needed.

## Run

From the project folder:

```powershell
javac -d out src/restaurant/*.java
java -cp out restaurant.Main
```

Launch the Swing point-of-sale interface instead:

```powershell
javac -d out src/restaurant/*.java
java -cp out restaurant.RestaurantGUI
```

## Main features

- Add, edit, archive, restore, search, and sort menu items. Active names must be unique. Historical order lines keep the item name and unit price from the time the order was placed.
- Add, edit, and remove tables. Dine-in orders record customer count, enforce capacity, and reserve a table until the order is cancelled or paid, served, and marked as departed.
- Search orders by ID or customer/table. Edit NEW unpaid orders; retain cancelled orders in history. Order progress (`NEW` → `PREPARING` → `READY` → `SERVED`) is separate from payment.
- Preview itemized bills, accept cash, compute change, reject insufficient payments, and retain itemized receipts and payment history.
- View transaction history and daily/monthly sales, total discounts, paid order counts, cancellations, and best-selling items.
- Validate quantities, prices, categories, pickup time, payment, and table capacity. Invalid input is reported to the user.
- Use a shared `ConsoleUI` formatter for aligned tables, consistent headings and feedback, and ANSI colors when an interactive terminal supports them. It clears supported terminals and uses blank-line scrolling as a plain-text fallback. Piped or unsupported terminals use plain text.

## Discount and VAT assumptions

Menu prices are treated as VAT-inclusive at 12%. Regular discounts reduce the VAT-inclusive item subtotal. For the classroom Senior Citizen/PWD options, the entire ordered item subtotal is assumed eligible: the system removes its included VAT, applies a 20% discount to the VAT-exclusive base, then adds packaging at its entered amount. The receipt reports VAT on the remaining packaging amount. The program does not verify customer eligibility or divide a shared order into eligible and non-eligible portions, and it does not model every statutory exception; use it as a simplified educational calculation, not as a compliance calculator. The relevant laws cover 20% discounts and VAT exemption for qualifying restaurant purchases for the exclusive use of eligible customers ([RA 9994](https://lawphil.net/statutes/repacts/ra2010/ra_9994_2010.html), [RA 10754](https://lawphil.net/statutes/repacts/ra2016/ra_10754_2016.html)).

## Data files and migration

`data/menu.csv`, `tables.csv`, `orders.csv`, and `bills.csv` store the records. The loader accepts the earlier project row formats and supplies defaults for fields that did not exist before (such as timestamps and order snapshots). Old transactions without timestamps receive a migration-time timestamp, so their daily/monthly report placement is approximate; old bills also cannot regain itemized receipt lines that were never saved. New writes include the expanded fields. Before replacing an existing file, the application keeps a sibling `.bak` copy and writes through a temporary file. If a data file cannot be parsed at startup, automatic saving is paused for that run so the damaged data is not overwritten; inspect the file and its backup before starting again.

## Class map

```mermaid
classDiagram
  class Main { +main() }
  class ConsoleUI { +header() +table() +success() +warning() +error() }
  class RestaurantService { +manageMenu() +manageTables() +manageOrders() +settle() +reports() }
  class DataStore { +save() +load() }
  class MenuItem { <<abstract>> -id -name -price -available -archived +create() }
  MenuItem <|-- Food
  MenuItem <|-- Drink
  MenuItem <|-- Dessert
  class Table { -id -name -seats }
  class Order { -id -status -paid -cancelled -createdAt -customerCount }
  class OrderLine { -itemName -unitPrice -quantity }
  class OrderStatus { <<enum>> NEW PREPARING READY SERVED }
  class Discount { <<interface>> +amount() +label() +isVatExempt() }
  Discount <|.. NoDiscount
  Discount <|.. PercentDiscount
  Discount <|.. FixedDiscount
  class Bill { -dateTime -itemizedLines -total -cash -change }
  class InvalidInputException
  Main --> RestaurantService
  Main --> DataStore
  Main --> ConsoleUI
  RestaurantService o-- MenuItem
  RestaurantService o-- Table
  RestaurantService o-- Order
  RestaurantService o-- Bill
  Order *-- OrderLine
  Order --> Table
  Order --> OrderStatus
  RestaurantService ..> Discount
  DataStore ..> RestaurantService
```

## Limitations

This is a single-user console project. Table occupancy is released when departure is explicitly recorded. Legacy bills remain readable, but older bill rows do not contain itemized receipt snapshots. Senior Citizen/PWD calculations use the simplified assumption above.

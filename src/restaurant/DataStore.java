package restaurant;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Pipe-delimited persistence with per-file atomic replacement and backups. */
public class DataStore {
    private final Path dir;
    public DataStore(String folder){dir=Paths.get(folder);}
    public void save(RestaurantService s)throws IOException{
        Files.createDirectories(dir);
        write("menu.csv",s.getMenu().stream().map(MenuItem::toCsv).collect(Collectors.toList()));
        write("tables.csv",s.getTables().stream().map(Table::toCsv).collect(Collectors.toList()));
        write("orders.csv",s.getOrders().stream().map(Order::toCsv).collect(Collectors.toList()));
        write("bills.csv",s.getBills().stream().map(Bill::toCsv).collect(Collectors.toList()));
    }
    public void load(RestaurantService s)throws IOException,InvalidInputException{
        try{
            for(String[] f:read("menu.csv")){if(f.length<5)throw new IllegalArgumentException("menu row has too few fields");MenuItem m=s.addItem(f[0],Integer.parseInt(f[1]),f[2],Double.parseDouble(f[3]));m.setAvailable(parseBoolean(f[4]));if(f.length>5&&parseBoolean(f[5]))m.setArchived(true);}
            for(String[] f:read("tables.csv")){if(f.length<3)throw new IllegalArgumentException("table row has too few fields");Table t=s.addTable(Integer.parseInt(f[0]),f[1],Integer.parseInt(f[2]));if(f.length>3)t.setReserved(parseBoolean(f[3]));}
            for(String[] f:read("orders.csv")){
                if(f.length<8)throw new IllegalArgumentException("order row has too few fields");int tid=Integer.parseInt(f[1]);Table t=tid==0?null:s.findTable(tid);if(tid!=0&&t==null)t=new Table(tid,"Table "+tid,999);
                LocalDateTime created=f.length>8?LocalDateTime.parse(f[8]):LocalDateTime.now();int customers=f.length>11?Integer.parseInt(f[11]):(t==null?0:1);
                Order o=new Order(Integer.parseInt(f[0]),t,f[2],f[3],Double.parseDouble(f[4]),customers,created);o.setStatus(OrderStatus.valueOf(f[5]));o.setPaid(parseBoolean(f[6]));if(f.length>9)o.setCancelled(parseBoolean(f[9]));if(f.length>10)o.setDeparted(parseBoolean(f[10]));if(f.length>13)o.setPayment(Double.parseDouble(f[12]),Double.parseDouble(f[13]));if(f.length>14)o.setReleased(parseBoolean(f[14]));else if(o.isDeparted())o.setReleased(true);
                if(!f[7].isEmpty())for(String part:f[7].split(";")){String[] q=part.split(":",-1);MenuItem item=s.getItem(Integer.parseInt(q[0]));int qty=Integer.parseInt(q[1]);if(q.length>=4){String name=new String(Base64.getDecoder().decode(q[3]),StandardCharsets.UTF_8);o.addLine(new OrderLine(item,name,Double.parseDouble(q[2]),qty));}else o.addLine(new OrderLine(item,qty));}
                s.restoreOrder(o);
            }
            for(String[] f:read("bills.csv")){if(f.length<7)throw new IllegalArgumentException("bill row has too few fields");if(f.length>=13){String payload=new String(Base64.getDecoder().decode(f[12]),StandardCharsets.UTF_8);List<String> lines=payload.isEmpty()?Collections.emptyList():Arrays.asList(payload.split("\\n",-1));s.restoreBill(new Bill(Integer.parseInt(f[0]),f[1],parseBoolean(f[2]),Double.parseDouble(f[3]),Double.parseDouble(f[4]),f[5],Double.parseDouble(f[6]),Double.parseDouble(f[11]),Double.parseDouble(f[10]),Double.parseDouble(f[8]),Double.parseDouble(f[9]),LocalDateTime.parse(f[7]),lines,f.length>13?parseOrderIds(f[13]):Collections.emptyList()));}else s.restoreBill(new Bill(Integer.parseInt(f[0]),f[1],parseBoolean(f[2]),Double.parseDouble(f[3]),Double.parseDouble(f[4]),f[5],Double.parseDouble(f[6])));}
        }catch(ArrayIndexOutOfBoundsException|IllegalArgumentException e){throw new InvalidInputException("Saved data appears corrupted; it was not overwritten. Check the .bak files or repair the data file: "+e.getMessage());}
    }
    private static boolean parseBoolean(String value){if("true".equalsIgnoreCase(value))return true;if("false".equalsIgnoreCase(value))return false;throw new IllegalArgumentException("invalid boolean: "+value);}
    private static List<Integer> parseOrderIds(String value){List<Integer> ids=new ArrayList<>();if(value==null||value.isEmpty())return ids;for(String id:value.split(","))ids.add(Integer.parseInt(id));return ids;}
    private void write(String file,List<String> lines)throws IOException{
        Path target=dir.resolve(file),tmp=dir.resolve(file+".tmp"),backup=dir.resolve(file+".bak");Files.write(tmp,lines,StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING);
        if(Files.exists(target))Files.copy(target,backup,StandardCopyOption.REPLACE_EXISTING);
        try{Files.move(tmp,target,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,target,StandardCopyOption.REPLACE_EXISTING);}
    }
    private List<String[]> read(String file)throws IOException{
        Path p=dir.resolve(file);List<String[]> rows=new ArrayList<>();if(!Files.exists(p))return rows;
        for(String line:Files.readAllLines(p,StandardCharsets.UTF_8))if(!line.isBlank())rows.add(line.split("\\|",-1));return rows;
    }
}

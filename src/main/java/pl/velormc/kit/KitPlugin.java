package pl.velormc.kit;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class KitPlugin extends JavaPlugin implements Listener {
    private static final int SIZE = 27;
    private static final long COOLDOWN = 60_000;
    private final Map<UUID, Long> lastUse = new HashMap<>();

    private static class Menu implements InventoryHolder {
        final boolean admin;
        Inventory inv;
        Menu(boolean admin) { this.admin = admin; }
        @Override public Inventory getInventory() { return inv; }
    }

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;
        String sub = args.length > 0 ? args[0].toLowerCase() : "";
        if (sub.equals("ustaw")) {
            if (!p.hasPermission("kit.ustaw")) { p.sendMessage("§cNie masz uprawnień."); return true; }
            Menu m = menu(true, SIZE, "§8KIT USTAWIANIE");
            for (int i = 0; i < SIZE; i++) m.inv.setItem(i, getConfig().getItemStack("kit." + i));
            p.openInventory(m.inv);
        } else if (sub.equals("edycja")) {
            Menu m = menu(false, 54, "§8KIT EDYCJA");
            for (int i = 0; i < SIZE; i++) draw(p, m.inv, i);
            p.openInventory(m.inv);
        } else {
            give(p);
        }
        return true;
    }

    private Menu menu(boolean admin, int size, String title) {
        Menu m = new Menu(admin);
        m.inv = Bukkit.createInventory(m, size, title);
        return m;
    }

    private List<Integer> picks(Player p) {
        return new ArrayList<>(getConfig().getIntegerList("picks." + p.getUniqueId()));
    }

    private void draw(Player p, Inventory inv, int i) {
        ItemStack item = getConfig().getItemStack("kit." + i);
        if (item == null) return;
        int slot = i / 9 * 18 + i % 9;
        boolean on = picks(p).contains(i);
        ItemStack pane = new ItemStack(on ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        meta.setDisplayName(on ? "§aBIERZESZ" : "§cNIE BIERZESZ");
        pane.setItemMeta(meta);
        inv.setItem(slot, item);
        inv.setItem(slot + 9, pane);
    }

    private void give(Player p) {
        long left = lastUse.getOrDefault(p.getUniqueId(), 0L) + COOLDOWN - System.currentTimeMillis();
        if (left > 0) { p.sendMessage("§cPoczekaj jeszcze " + (left / 1000 + 1) + " s."); return; }
        boolean any = false;
        for (int i : picks(p)) {
            ItemStack item = getConfig().getItemStack("kit." + i);
            if (item == null) continue;
            any = true;
            for (ItemStack rest : p.getInventory().addItem(item.clone()).values()) {
                p.getWorld().dropItemNaturally(p.getLocation(), rest);
            }
        }
        if (!any) { p.sendMessage("§cNic nie masz zaznaczone. Wpisz /kit edycja"); return; }
        lastUse.put(p.getUniqueId(), System.currentTimeMillis());
        p.sendMessage("§aOdebrałeś kit!");
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu m) || m.admin) return;
        e.setCancelled(true);
        int slot = e.getRawSlot();
        if (slot < 0 || slot >= 54 || !(e.getWhoClicked() instanceof Player p)) return;
        int i = slot / 18 * 9 + slot % 9;
        if (getConfig().getItemStack("kit." + i) == null) return;
        List<Integer> list = picks(p);
        if (!list.remove(Integer.valueOf(i))) list.add(i);
        getConfig().set("picks." + p.getUniqueId(), list);
        saveConfig();
        draw(p, m.inv, i);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu m && !m.admin) e.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof Menu m) || !m.admin) return;
        getConfig().set("kit", null);
        getConfig().set("picks", null);
        for (int i = 0; i < SIZE; i++) getConfig().set("kit." + i, m.inv.getItem(i));
        saveConfig();
        e.getPlayer().sendMessage("§aZapisano kit.");
    }
}

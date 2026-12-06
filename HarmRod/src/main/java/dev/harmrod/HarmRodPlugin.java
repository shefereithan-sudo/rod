package dev.harmrod;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Harm Rod: /harmrod gives a fishing rod with 1 durability.
 * Casting it breaks it and rains splash + lingering Harming II potions in
 * concentric rings above the spot you look at. Every potion falls straight down.
 * All numbers can be changed in plugins/HarmRod/config.yml (no rebuild needed).
 */
public class HarmRodPlugin extends JavaPlugin implements Listener {

    private NamespacedKey rodKey;
    private final Random random = new Random();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        rodKey = new NamespacedKey(this, "harm_rod");
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("harmrod.give")) {
                sender.sendMessage("§cYou don't have permission.");
                return true;
            }
            reloadConfig();
            sender.sendMessage("§aHarmRod config reloaded.");
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this.");
            return true;
        }
        if (!player.hasPermission("harmrod.give")) {
            player.sendMessage("§cYou don't have permission.");
            return true;
        }
        player.getInventory().addItem(createRod());
        player.sendMessage("§c☠ You got the Harm Rod. One use only! Aim and cast it.");
        return true;
    }

    private ItemStack createRod() {
        ItemStack rod = new ItemStack(Material.FISHING_ROD);
        ItemMeta meta = rod.getItemMeta();
        meta.setDisplayName("§c☠ Harm Rod");
        ((Damageable) meta).setDamage(Material.FISHING_ROD.getMaxDurability() - 1); // 1 durability left
        meta.getPersistentDataContainer().set(rodKey, PersistentDataType.BYTE, (byte) 1);
        rod.setItemMeta(meta);
        return rod;
    }

    @EventHandler
    public void onCast(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.FISHING) return;

        Player player = event.getPlayer();
        EquipmentSlot hand = event.getHand();
        if (hand == null) return;

        ItemStack item = player.getInventory().getItem(hand);
        if (item == null || !item.hasItemMeta()) return;
        if (!item.getItemMeta().getPersistentDataContainer().has(rodKey, PersistentDataType.BYTE)) return;

        event.setCancelled(true); // no bobber

        double range = getConfig().getDouble("max-range", 150.0);
        RayTraceResult result = player.getWorld().rayTraceBlocks(
                player.getEyeLocation(), player.getEyeLocation().getDirection(), range);
        if (result == null || result.getHitPosition() == null) {
            player.sendMessage("§cNo target in range. Aim at a block.");
            return;
        }
        Location target = result.getHitPosition().toLocation(player.getWorld());

        // the rod breaks
        player.getInventory().setItem(hand, null);
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1f, 1f);

        rain(player, target);
    }

    /** One spawn point: horizontal offset from the target + extra height. */
    private record Point(double dx, double dz, double rise) {}

    private void rain(Player shooter, Location target) {
        int splash = getConfig().getInt("splash-count", 350);
        int lingering = getConfig().getInt("lingering-count", 80);
        double radius = getConfig().getDouble("radius", 30.0);
        double spacing = Math.max(0.5, getConfig().getDouble("ring-spacing", 2.0));
        double height = getConfig().getDouble("height", 40.0);
        double dome = getConfig().getDouble("dome-rise", 8.0);
        double speed = getConfig().getDouble("fall-speed", 1.0);
        boolean credit = getConfig().getBoolean("credit-shooter", true);

        int total = splash + lingering;
        List<Point> points = buildRings(total, radius, spacing, dome);

        // exactly `lingering` of the points become lingering potions, the rest splash
        List<Boolean> isLingering = new ArrayList<>();
        for (int i = 0; i < total; i++) isLingering.add(i < lingering);
        Collections.shuffle(isLingering, random);

        World world = target.getWorld();
        double maxY = world.getMaxHeight() - 2;

        for (int i = 0; i < total; i++) {
            Point p = points.get(i);
            double y = Math.min(target.getY() + height + p.rise(), maxY);
            Location loc = new Location(world, target.getX() + p.dx(), y, target.getZ() + p.dz());

            boolean ling = isLingering.get(i);
            ThrownPotion potion = (ThrownPotion) world.spawnEntity(
                    loc, ling ? EntityType.LINGERING_POTION : EntityType.SPLASH_POTION);
            potion.setItem(potionItem(ling));
            if (credit) potion.setShooter(shooter);
            potion.setVelocity(new Vector(0, -speed, 0)); // straight down
        }
    }

    private ItemStack potionItem(boolean lingering) {
        ItemStack stack = new ItemStack(lingering ? Material.LINGERING_POTION : Material.SPLASH_POTION);
        PotionMeta meta = (PotionMeta) stack.getItemMeta();
        meta.setBasePotionType(PotionType.STRONG_HARMING); // Instant Damage II
        stack.setItemMeta(meta);
        return stack;
    }

    /**
     * Concentric rings, like the orbital strike picture: one in the middle, then
     * rings every `spacing` blocks out to `radius`. Bigger rings get more potions so
     * the spacing along each ring stays about even. Each ring is rotated a little
     * so it looks like a spiral, and outer rings start slightly higher (a bowl shape).
     */
    private List<Point> buildRings(int total, double radius, double spacing, double dome) {
        List<Point> pts = new ArrayList<>();
        pts.add(new Point(0, 0, 0));
        int remaining = total - 1;
        if (remaining <= 0) return pts;

        int rings = Math.max(1, (int) Math.floor(radius / spacing));
        double weightSum = 0;
        for (int i = 1; i <= rings; i++) weightSum += i;

        int[] counts = new int[rings + 1];
        double[] frac = new double[rings + 1];
        int used = 0;
        for (int i = 1; i <= rings; i++) {
            double exact = remaining * (i / weightSum);
            counts[i] = (int) Math.floor(exact);
            frac[i] = exact - counts[i];
            used += counts[i];
        }
        // hand out the leftover potions to the rings with the biggest remainder
        while (used < remaining) {
            int best = 1;
            for (int i = 2; i <= rings; i++) if (frac[i] > frac[best]) best = i;
            counts[best]++;
            frac[best] = -1;
            used++;
        }

        double golden = Math.toRadians(137.5);
        for (int i = 1; i <= rings; i++) {
            double r = Math.min(radius, i * spacing);
            double rise = dome * Math.pow(r / radius, 2);
            double offset = i * golden;
            for (int k = 0; k < counts[i]; k++) {
                double a = offset + (Math.PI * 2 * k / counts[i]);
                pts.add(new Point(Math.cos(a) * r, Math.sin(a) * r, rise));
            }
        }
        return pts;
    }
}

package com.newlogin.newlogin.listeners;

import com.newlogin.newlogin.NewLogin;
import com.newlogin.newlogin.config.ConfigManager;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerListener implements Listener {
   private static final Set<String> AUTH_COMMANDS = Set.of("login", "l", "register", "reg", "email", "mail");
   private final NewLogin plugin;
   private final Map<UUID, Long> moveMessageCooldowns = new ConcurrentHashMap<>();

   public PlayerListener(NewLogin plugin) {
      this.plugin = plugin;
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onPlayerJoin(PlayerJoinEvent event) {
      this.plugin.getLoginManager().processPlayerJoin(event.getPlayer());
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onPlayerQuit(PlayerQuitEvent event) {
      this.plugin.getLoginManager().processPlayerQuit(event.getPlayer());
   }

   @EventHandler(ignoreCancelled = true)
   public void onPlayerMove(PlayerMoveEvent event) {
      Player player = event.getPlayer();
      if (!this.isAuthenticated(player)) {
         Location from = event.getFrom();
         Location to = event.getTo();
         if (to != null && !this.sameBlock(from, to)) {
            event.setCancelled(true);
            this.maybeSendMoveMessage(player);
         }
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onCommand(PlayerCommandPreprocessEvent event) {
      Player player = event.getPlayer();
      if (!this.isAuthenticated(player) && this.plugin.getConfigManager().preventCommandsBeforeLogin()) {
         String label = ConfigManager.normalizeCommandLabel(event.getMessage());
         if (!AUTH_COMMANDS.contains(label)
            && !this.isOwnResetCommand(event.getMessage())
            && !this.plugin.getConfigManager().isCommandAllowedBeforeLogin(event.getMessage())) {
            event.setCancelled(true);
            player.sendMessage(this.plugin.getConfigManager().getMessage("must-login"));
         }
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onChat(AsyncPlayerChatEvent event) {
      if (!this.isAuthenticated(event.getPlayer()) && this.plugin.getConfigManager().preventChatBeforeLogin()) {
         event.setCancelled(true);
         event.getPlayer().sendMessage(this.plugin.getConfigManager().getMessage("must-login"));
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onInteract(PlayerInteractEvent event) {
      if (!this.isAuthenticated(event.getPlayer())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onBlockBreak(BlockBreakEvent event) {
      if (!this.isAuthenticated(event.getPlayer())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onBlockPlace(BlockPlaceEvent event) {
      if (!this.isAuthenticated(event.getPlayer())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onDrop(PlayerDropItemEvent event) {
      if (!this.isAuthenticated(event.getPlayer())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onPickup(EntityPickupItemEvent event) {
      if (event.getEntity() instanceof Player player && !this.isAuthenticated(player)) {
         event.setCancelled(true);
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onInventoryClick(InventoryClickEvent event) {
      if (event.getWhoClicked() instanceof Player player && !this.isAuthenticated(player)) {
         event.setCancelled(true);
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onDamage(EntityDamageEvent event) {
      if (this.plugin.getConfigManager().enableDamageProtection()) {
         if (event.getEntity() instanceof Player player && !this.isAuthenticated(player)) {
            event.setCancelled(true);
         }
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onDamageByEntity(EntityDamageByEntityEvent event) {
      if (event.getDamager() instanceof Player player && !this.isAuthenticated(player)) {
         event.setCancelled(true);
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onFood(FoodLevelChangeEvent event) {
      if (this.plugin.getConfigManager().enableHungerProtection()) {
         if (event.getEntity() instanceof Player player && !this.isAuthenticated(player)) {
            event.setCancelled(true);
         }
      }
   }

   private boolean isAuthenticated(Player player) {
      return this.plugin.getLoginManager().isLoggedIn(player.getUniqueId());
   }

   private boolean sameBlock(Location from, Location to) {
      return from.getWorld() != null
         && from.getWorld().equals(to.getWorld())
         && from.getBlockX() == to.getBlockX()
         && from.getBlockY() == to.getBlockY()
         && from.getBlockZ() == to.getBlockZ();
   }

   private boolean isOwnResetCommand(String message) {
      String cleaned = message.trim().startsWith("/") ? message.trim().substring(1) : message.trim();
      String[] parts = cleaned.split("\\s+");
      if (parts.length < 2) {
         return false;
      }

      String label = ConfigManager.normalizeCommandLabel(parts[0]);
      return ("resetpassword".equals(label) || "resetpass".equals(label)) && "own".equalsIgnoreCase(parts[1]);
   }

   private void maybeSendMoveMessage(Player player) {
      long now = System.currentTimeMillis();
      Long last = this.moveMessageCooldowns.get(player.getUniqueId());
      if (last == null || now - last > 2000L) {
         this.moveMessageCooldowns.put(player.getUniqueId(), now);
         player.sendMessage(this.plugin.getConfigManager().getMessage("must-login-move"));
      }
   }
}

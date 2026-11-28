package com.newlogin.newlogin.commands;

import com.newlogin.newlogin.NewLogin;
import com.newlogin.newlogin.PlayerManager;
import com.newlogin.newlogin.config.ConfigValidator;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class NewLoginAdminCommand implements CommandExecutor, TabCompleter {
   private final NewLogin plugin;

   public NewLoginAdminCommand(NewLogin plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length != 0 && !args[0].equalsIgnoreCase("help")) {
         String sub = args[0].toLowerCase(Locale.ROOT);

         return switch (sub) {
            case "reload" -> this.require(sender, "newlogin.admin.reload") && this.reload(sender);
            case "backup" -> this.require(sender, "newlogin.admin.backup") && this.backup(sender);
            case "info" -> this.require(sender, "newlogin.admin.info") && this.info(sender, args);
            case "list" -> this.require(sender, "newlogin.admin.list") && this.list(sender);
            case "stats" -> this.require(sender, "newlogin.admin.stats") && this.stats(sender);
            case "forcelogin" -> this.require(sender, "newlogin.admin.forcelogin") && this.forceLogin(sender, args);
            case "forcelogout" -> this.require(sender, "newlogin.admin.forcelogout") && this.forceLogout(sender, args);
            case "setspawn" -> this.require(sender, "newlogin.admin.setspawn") && this.setSpawn(sender);
            default -> {
               this.showHelp(sender);
               yield true;
            }
         };
      } else {
         this.showHelp(sender);
         return true;
      }
   }

   private boolean require(CommandSender sender, String permission) {
      if (!sender.hasPermission(permission)) {
         sender.sendMessage(this.plugin.getConfigManager().getMessage("no-permission"));
         return false;
      } else {
         return true;
      }
   }

   private boolean reload(CommandSender sender) {
      this.plugin.getConfigManager().reloadConfig();
      ConfigValidator.validateAndRepair(this.plugin);
      this.plugin.getEmailManager().reload();
      sender.sendMessage(this.plugin.getConfigManager().getMessage("config-reloaded"));
      return true;
   }

   private boolean backup(CommandSender sender) {
      File file = this.plugin.getDataManager().backupDataFile();
      if (file != null) {
         sender.sendMessage(this.plugin.getConfigManager().formatMessage("backup-created", "file", file.getName()));
      }

      return true;
   }

   private boolean info(CommandSender sender, String[] args) {
      if (args.length != 2) {
         sender.sendMessage(this.plugin.getConfigManager().color("&cUsage: &f/newlogin info <player>"));
         return true;
      }

      OfflinePlayer target = this.findOfflinePlayer(args[1]);
      UUID uuid = target.getUniqueId();
      boolean registered = this.plugin.getPlayerManager().isRegistered(uuid);
      PlayerManager.PlayerData data = this.plugin.getPlayerManager().getPlayerData(uuid);
      sender.sendMessage(this.plugin.getConfigManager().color("&eNewLogin info: &f" + (target.getName() == null ? args[1] : target.getName())));
      sender.sendMessage(this.plugin.getConfigManager().color("&7UUID: &f" + uuid));
      sender.sendMessage(this.plugin.getConfigManager().color("&7Registered: &f" + registered));
      sender.sendMessage(this.plugin.getConfigManager().color("&7Logged in: &f" + this.plugin.getLoginManager().isLoggedIn(uuid)));
      if (data != null) {
         sender.sendMessage(this.plugin.getConfigManager().color("&7Registered on: &f" + this.formatDate(data.getRegistrationDate())));
         sender.sendMessage(this.plugin.getConfigManager().color("&7Last login: &f" + this.formatDate(data.getLastLogin())));
         sender.sendMessage(this.plugin.getConfigManager().color("&7Logins: &f" + data.getLoginCount()));
         String ip = data.getLastIP();
         if (ip != null && sender.hasPermission("newlogin.admin.info.ip")) {
            sender.sendMessage(this.plugin.getConfigManager().color("&7Last IP: &f" + ip));
            this.logSensitiveLookup(sender, "IP", uuid);
         } else if (ip != null) {
            sender.sendMessage(this.plugin.getConfigManager().color("&7Last IP: &f" + this.maskIp(ip)));
         }
      }

      String email = this.plugin.getPlayerManager().getPlayerEmail(uuid);
      if (email != null && sender.hasPermission("newlogin.admin.info.email")) {
         sender.sendMessage(this.plugin.getConfigManager().color("&7Email: &f" + email));
         this.logSensitiveLookup(sender, "email", uuid);
      } else if (email != null) {
         sender.sendMessage(this.plugin.getConfigManager().color("&7Email: &f" + this.plugin.getEmailManager().maskEmail(email)));
      }

      return true;
   }

   private boolean list(CommandSender sender) {
      sender.sendMessage(this.plugin.getConfigManager().color("&eRegistered players: &f" + this.plugin.getPlayerManager().getRegisteredCount()));
      int shown = 0;

      for (UUID uuid : this.plugin.getPlayerManager().getRegisteredPlayers().keySet()) {
         if (shown++ >= 20) {
            sender.sendMessage(this.plugin.getConfigManager().color("&7..."));
            break;
         }

         OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
         sender.sendMessage(this.plugin.getConfigManager().color("&7- &f" + (player.getName() == null ? uuid : player.getName())));
      }

      return true;
   }

   private boolean stats(CommandSender sender) {
      int logged = 0;

      for (Player player : Bukkit.getOnlinePlayers()) {
         if (this.plugin.getLoginManager().isLoggedIn(player.getUniqueId())) {
            logged++;
         }
      }

      sender.sendMessage(this.plugin.getConfigManager().color("&eNewLogin stats"));
      sender.sendMessage(this.plugin.getConfigManager().color("&7Registered in memory: &f" + this.plugin.getPlayerManager().getRegisteredCount()));
      sender.sendMessage(this.plugin.getConfigManager().color("&7Registered in YAML: &f" + this.plugin.getDataManager().getTotalRegisteredPlayers()));
      sender.sendMessage(this.plugin.getConfigManager().color("&7Logged-in online: &f" + logged + "/" + Bukkit.getOnlinePlayers().size()));
      sender.sendMessage(this.plugin.getConfigManager().color("&7Email initialized: &f" + this.plugin.getEmailManager().isInitialized()));
      return true;
   }

   private boolean forceLogin(CommandSender sender, String[] args) {
      if (args.length != 2) {
         sender.sendMessage(this.plugin.getConfigManager().color("&cUsage: &f/newlogin forcelogin <player>"));
         return true;
      } else {
         Player target = Bukkit.getPlayerExact(args[1]);
         if (target != null && this.plugin.getPlayerManager().isRegistered(target.getUniqueId())) {
            this.plugin.getLoginManager().processSuccessfulLogin(target);
            sender.sendMessage(this.plugin.getConfigManager().color("&aForced login for &f" + target.getName()));
            return true;
         } else {
            sender.sendMessage(this.plugin.getConfigManager().formatMessage("player-not-found", "player", args[1]));
            return true;
         }
      }
   }

   private boolean forceLogout(CommandSender sender, String[] args) {
      if (args.length != 2) {
         sender.sendMessage(this.plugin.getConfigManager().color("&cUsage: &f/newlogin forcelogout <player>"));
         return true;
      } else {
         Player target = Bukkit.getPlayerExact(args[1]);
         if (target == null) {
            sender.sendMessage(this.plugin.getConfigManager().formatMessage("player-not-found", "player", args[1]));
            return true;
         } else {
            this.plugin.getLoginManager().processLogout(target);
            sender.sendMessage(this.plugin.getConfigManager().color("&aForced logout for &f" + target.getName()));
            return true;
         }
      }
   }

   private boolean setSpawn(CommandSender sender) {
      if (sender instanceof Player player) {
         this.plugin.getConfigManager().setLoginSpawn(player.getLocation());
         sender.sendMessage(this.plugin.getConfigManager().color("&aLogin spawn set."));
         return true;
      } else {
         sender.sendMessage(this.plugin.getConfigManager().getMessage("player-only"));
         return true;
      }
   }

   private void showHelp(CommandSender sender) {
      sender.sendMessage(this.plugin.getConfigManager().color("&e/newlogin reload &7- reloads the configuration"));
      sender.sendMessage(this.plugin.getConfigManager().color("&e/newlogin info <player> &7- shows information"));
      sender.sendMessage(this.plugin.getConfigManager().color("&e/newlogin list &7- lists registrations"));
      sender.sendMessage(this.plugin.getConfigManager().color("&e/newlogin stats &7- shows statistics"));
      sender.sendMessage(this.plugin.getConfigManager().color("&e/newlogin forcelogin <player> &7- forces a player to log in"));
      sender.sendMessage(this.plugin.getConfigManager().color("&e/newlogin forcelogout <player> &7- forces a player to log out"));
      sender.sendMessage(this.plugin.getConfigManager().color("&e/newlogin setspawn &7- sets the login spawn"));
      sender.sendMessage(this.plugin.getConfigManager().color("&e/newlogin backup &7- creates a backup of players.yml"));
   }

   private OfflinePlayer findOfflinePlayer(String name) {
      Player online = Bukkit.getPlayerExact(name);
      return (OfflinePlayer)(online != null ? online : Bukkit.getOfflinePlayer(name));
   }

   private String formatDate(long millis) {
      return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(millis));
   }

   private String maskIp(String ip) {
      if (ip != null && !ip.isBlank()) {
         String[] parts = ip.split("\\.");
         if (parts.length == 4) {
            return parts[0] + "." + parts[1] + ".x.x";
         }

         int colon = ip.indexOf(58);
         return colon > 0 ? ip.substring(0, colon) + ":..." : "***";
      } else {
         return "";
      }
   }

   private void logSensitiveLookup(CommandSender sender, String field, UUID uuid) {
      if (this.plugin.getConfigManager().logSensitiveAdminLookups()) {
         this.plugin.getLogger().info(sender.getName() + " looked up " + field + " for " + uuid);
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         return List.of("reload", "info", "list", "stats", "forcelogin", "forcelogout", "setspawn", "backup", "help");
      }

      if (args.length == 2 && List.of("info", "forcelogin", "forcelogout").contains(args[0].toLowerCase(Locale.ROOT))) {
         List<String> names = new ArrayList<>();

         for (Player player : Bukkit.getOnlinePlayers()) {
            names.add(player.getName());
         }

         return names;
      } else {
         return List.of();
      }
   }
}

package com.newlogin.newlogin.commands;

import com.newlogin.newlogin.NewLogin;
import com.newlogin.newlogin.PasswordHasher;
import com.newlogin.newlogin.PlayerManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class ResetPasswordCommand implements CommandExecutor, TabCompleter {
   private final NewLogin plugin;

   public ResetPasswordCommand(NewLogin plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length > 0 && args[0].equalsIgnoreCase("own")) {
         return this.handleOwnRecovery(sender, args);
      }

      if (!sender.hasPermission("newlogin.resetpassword")) {
         sender.sendMessage(this.plugin.getConfigManager().getMessage("no-permission"));
         return true;
      }

      if (args.length != 2) {
         sender.sendMessage(this.plugin.getConfigManager().color("&cUsage: &f/resetpassword <player> <new_password>"));
         return true;
      }

      OfflinePlayer target = this.findOfflinePlayer(args[0]);
      UUID uuid = target.getUniqueId();
      if (!this.plugin.getPlayerManager().isRegistered(uuid)) {
         sender.sendMessage(this.plugin.getConfigManager().formatMessage("player-not-found", "player", args[0]));
         return true;
      }

      String validationError = this.plugin.getLoginManager().getPasswordValidationError(args[1]);
      if (validationError != null) {
         sender.sendMessage(validationError);
         return true;
      }

      this.plugin.getPlayerManager().setHashedPassword(uuid, PasswordHasher.hash(args[1], this.plugin.getConfigManager().getPasswordIterations()));
      this.plugin.getDataManager().savePlayerDataAsync(this.plugin.getPlayerManager());
      Player online = target.getPlayer();
      if (online != null) {
         this.plugin.getLoginManager().processLogout(online);
      }

      sender.sendMessage(this.plugin.getConfigManager().formatMessage("password-reset", "player", target.getName() == null ? args[0] : target.getName()));
      if (this.plugin.getConfigManager().logPasswordChanges()) {
         this.plugin.getLogger().info(sender.getName() + " reset the password of " + uuid);
      }

      return true;
   }

   private boolean handleOwnRecovery(CommandSender sender, String[] args) {
      if (sender instanceof Player player) {
         if (args.length != 4) {
            player.sendMessage(this.plugin.getConfigManager().color("&cUsage: &f/resetpassword own <code> <new_password> <confirm_password>"));
            return true;
         }

         UUID uuid = player.getUniqueId();
         if (!this.plugin.getPlayerManager().isRegistered(uuid)) {
            player.sendMessage(this.plugin.getConfigManager().getMessage("not-registered"));
            return true;
         }

         PlayerManager.PendingRecoveryData recovery = this.plugin.getPlayerManager().getPendingRecovery(uuid);
         if (recovery == null) {
            player.sendMessage(this.plugin.getConfigManager().getMessage("invalid-code"));
            return true;
         }

         if (!args[2].equals(args[3])) {
            player.sendMessage(this.plugin.getConfigManager().getMessage("passwords-not-match"));
            return true;
         }

         String validationError = this.plugin.getLoginManager().getPasswordValidationError(args[2]);
         if (validationError != null) {
            player.sendMessage(validationError);
            return true;
         }

         if (!recovery.matches(args[1].trim())) {
            if (recovery.attemptsExceeded()) {
               this.plugin.getPlayerManager().removeRecoveryCode(uuid);
               player.sendMessage(this.plugin.getConfigManager().getMessage("code-attempts-exceeded"));
            } else {
               player.sendMessage(this.plugin.getConfigManager().getMessage("invalid-code"));
            }

            return true;
         } else {
            this.plugin.getPlayerManager().setHashedPassword(uuid, PasswordHasher.hash(args[2], this.plugin.getConfigManager().getPasswordIterations()));
            this.plugin.getPlayerManager().removeRecoveryCode(uuid);
            this.plugin.getLoginManager().setLoggedIn(uuid, false);
            this.plugin.getDataManager().savePlayerDataAsync(this.plugin.getPlayerManager());
            player.sendMessage(this.plugin.getConfigManager().getMessage("password-recovered"));
            return true;
         }
      } else {
         sender.sendMessage(this.plugin.getConfigManager().getMessage("player-only"));
         return true;
      }
   }

   private OfflinePlayer findOfflinePlayer(String name) {
      Player online = Bukkit.getPlayerExact(name);
      return (OfflinePlayer)(online != null ? online : Bukkit.getOfflinePlayer(name));
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         List<String> values = new ArrayList<>();
         if (sender instanceof Player) {
            values.add("own");
         }

         if (sender.hasPermission("newlogin.resetpassword")) {
            for (Player player : Bukkit.getOnlinePlayers()) {
               values.add(player.getName());
            }
         }

         return values;
      } else {
         return Collections.emptyList();
      }
   }
}

package com.newlogin.newlogin.commands;

import com.newlogin.newlogin.NewLogin;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class LoginCommand implements CommandExecutor, TabCompleter {
   private final NewLogin plugin;

   public LoginCommand(NewLogin plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         UUID uuid = player.getUniqueId();
         String ip = this.plugin.getLoginManager().getAddress(player);
         if (!this.plugin.getPlayerManager().isRegistered(uuid)) {
            player.sendMessage(this.plugin.getConfigManager().getMessage("not-registered"));
            return true;
         }

         if (this.plugin.getLoginManager().isLoggedIn(uuid)) {
            player.sendMessage(this.plugin.getConfigManager().getMessage("already-logged"));
            return true;
         }

         if (!player.hasPermission("newlogin.bypass.lockout")) {
            if (this.plugin.getLoginManager().isLockedOut(uuid)) {
               player.sendMessage(
                  this.plugin
                     .getConfigManager()
                     .formatMessage("too-many-attempts", "time", String.valueOf(this.plugin.getLoginManager().getRemainingLockoutTime(uuid)))
               );
               return true;
            }

            if (this.plugin.getLoginManager().isIpLockedOut(ip)) {
               player.sendMessage(
                  this.plugin
                     .getConfigManager()
                     .formatMessage("too-many-attempts", "time", String.valueOf(this.plugin.getLoginManager().getRemainingIpLockoutTime(ip)))
               );
               return true;
            }
         }

         if (args.length != 1) {
            player.sendMessage(this.plugin.getConfigManager().color("&cUsage: &f/login <password>"));
            return true;
         }

         if (this.plugin.getLoginManager().checkPassword(uuid, args[0])) {
            this.plugin.getLoginManager().processSuccessfulLogin(player);
            player.sendMessage(this.plugin.getConfigManager().getMessage("login-success"));
            if (this.plugin.getConfigManager().logSuccessfulLogins()) {
               this.plugin.getLogger().info(player.getName() + " logged in.");
            }

            return true;
         } else {
            this.plugin.getLoginManager().incrementLoginAttempts(uuid, ip);
            player.sendMessage(this.plugin.getConfigManager().getMessage("wrong-password"));
            if (this.plugin.getConfigManager().logFailedLogins()) {
               this.plugin.getLogger().warning("Login failed for " + player.getName() + " from " + ip);
            }

            return true;
         }
      } else {
         sender.sendMessage(this.plugin.getConfigManager().getMessage("player-only"));
         return true;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      return Collections.emptyList();
   }
}

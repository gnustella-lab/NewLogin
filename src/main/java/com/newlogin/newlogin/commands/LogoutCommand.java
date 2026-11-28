package com.newlogin.newlogin.commands;

import com.newlogin.newlogin.NewLogin;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class LogoutCommand implements CommandExecutor, TabCompleter {
   private final NewLogin plugin;

   public LogoutCommand(NewLogin plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         if (!this.plugin.getLoginManager().isLoggedIn(player.getUniqueId())) {
            player.sendMessage(this.plugin.getConfigManager().getMessage("not-logged-in"));
            return true;
         } else {
            this.plugin.getLoginManager().processLogout(player);
            player.sendMessage(this.plugin.getConfigManager().getMessage("logout-success"));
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

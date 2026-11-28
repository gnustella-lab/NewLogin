package com.newlogin.newlogin.commands;

import com.newlogin.newlogin.NewLogin;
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

public class UnregisterCommand implements CommandExecutor, TabCompleter {
   private final NewLogin plugin;

   public UnregisterCommand(NewLogin plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("newlogin.unregister")) {
         sender.sendMessage(this.plugin.getConfigManager().getMessage("no-permission"));
         return true;
      }

      if (args.length == 2 && args[1].equalsIgnoreCase("--confirm")) {
         OfflinePlayer target = this.findOfflinePlayer(args[0]);
         UUID uuid = target.getUniqueId();
         if (!this.plugin.getPlayerManager().isRegistered(uuid)) {
            sender.sendMessage(this.plugin.getConfigManager().formatMessage("player-not-found", "player", args[0]));
            return true;
         }

         this.plugin.getDataManager().backupDataFile();
         this.plugin.getPlayerManager().unregisterPlayer(uuid);
         this.plugin.getDataManager().removePlayerData(uuid);
         Player online = target.getPlayer();
         if (online != null) {
            this.plugin.getLoginManager().setLoggedIn(uuid, false);
            online.kick(this.plugin.getConfigManager().messageComponent("unregistered-by-admin"));
         }

         sender.sendMessage(this.plugin.getConfigManager().formatMessage("unregister-success", "player", target.getName() == null ? args[0] : target.getName()));
         return true;
      } else {
         String player = args.length > 0 ? args[0] : "<player>";
         sender.sendMessage(this.plugin.getConfigManager().formatMessage("unregister-confirm-required", "player", player));
         return true;
      }
   }

   private OfflinePlayer findOfflinePlayer(String name) {
      Player online = Bukkit.getPlayerExact(name);
      return (OfflinePlayer)(online != null ? online : Bukkit.getOfflinePlayer(name));
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length != 1) {
         return args.length == 2 ? List.of("--confirm") : Collections.emptyList();
      }

      List<String> names = new ArrayList<>();

      for (Player player : Bukkit.getOnlinePlayers()) {
         names.add(player.getName());
      }

      return names;
   }
}

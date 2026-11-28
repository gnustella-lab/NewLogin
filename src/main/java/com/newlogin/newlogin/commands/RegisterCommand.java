package com.newlogin.newlogin.commands;

import com.newlogin.newlogin.NewLogin;
import com.newlogin.newlogin.PasswordHasher;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class RegisterCommand implements CommandExecutor, TabCompleter {
   private final NewLogin plugin;

   public RegisterCommand(NewLogin plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         if (this.plugin.getPlayerManager().isRegistered(player.getUniqueId())) {
            player.sendMessage(this.plugin.getConfigManager().getMessage("already-registered"));
            return true;
         }

         if (args.length != 2) {
            player.sendMessage(this.plugin.getConfigManager().color("&cUsage: &f/register <password> <confirm_password>"));
            return true;
         }

         if (!args[0].equals(args[1])) {
            player.sendMessage(this.plugin.getConfigManager().getMessage("passwords-not-match"));
            return true;
         }

         String validationError = this.plugin.getLoginManager().getPasswordValidationError(args[0]);
         if (validationError != null) {
            player.sendMessage(validationError);
            return true;
         }

         String hash = PasswordHasher.hash(args[0], this.plugin.getConfigManager().getPasswordIterations());
         this.plugin.getPlayerManager().registerPlayer(player.getUniqueId(), hash);
         this.plugin.getLoginManager().processSuccessfulLogin(player);
         this.plugin.getDataManager().savePlayerDataAsync(this.plugin.getPlayerManager());
         player.sendMessage(this.plugin.getConfigManager().getMessage("register-success"));
         if (this.plugin.getConfigManager().logRegistrations()) {
            this.plugin.getLogger().info(player.getName() + " registered a new account.");
         }

         return true;
      } else {
         sender.sendMessage(this.plugin.getConfigManager().getMessage("player-only"));
         return true;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      return Collections.emptyList();
   }
}

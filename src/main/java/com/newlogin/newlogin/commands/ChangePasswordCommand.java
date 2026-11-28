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

public class ChangePasswordCommand implements CommandExecutor, TabCompleter {
   private final NewLogin plugin;

   public ChangePasswordCommand(NewLogin plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         if (!this.plugin.getLoginManager().isLoggedIn(player.getUniqueId())) {
            player.sendMessage(this.plugin.getConfigManager().getMessage("must-login"));
            return true;
         }

         if (args.length >= 2 && args.length <= 3) {
            if (!this.plugin.getLoginManager().checkPassword(player.getUniqueId(), args[0])) {
               player.sendMessage(this.plugin.getConfigManager().getMessage("wrong-password"));
               return true;
            }

            if (args.length == 3 && !args[1].equals(args[2])) {
               player.sendMessage(this.plugin.getConfigManager().getMessage("passwords-not-match"));
               return true;
            }

            String validationError = this.plugin.getLoginManager().getPasswordValidationError(args[1]);
            if (validationError != null) {
               player.sendMessage(validationError);
               return true;
            }

            this.plugin
               .getPlayerManager()
               .setHashedPassword(player.getUniqueId(), PasswordHasher.hash(args[1], this.plugin.getConfigManager().getPasswordIterations()));
            this.plugin.getDataManager().savePlayerDataAsync(this.plugin.getPlayerManager());
            player.sendMessage(this.plugin.getConfigManager().getMessage("password-changed"));
            if (this.plugin.getConfigManager().logPasswordChanges()) {
               this.plugin.getLogger().info(player.getName() + " changed their own password.");
            }

            return true;
         } else {
            player.sendMessage(this.plugin.getConfigManager().color("&cUsage: &f/changepassword <old_password> <new_password> [confirm_password]"));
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

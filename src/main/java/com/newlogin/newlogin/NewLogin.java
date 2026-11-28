package com.newlogin.newlogin;

import com.newlogin.newlogin.commands.ChangePasswordCommand;
import com.newlogin.newlogin.commands.EmailCommand;
import com.newlogin.newlogin.commands.LoginCommand;
import com.newlogin.newlogin.commands.LogoutCommand;
import com.newlogin.newlogin.commands.NewLoginAdminCommand;
import com.newlogin.newlogin.commands.RegisterCommand;
import com.newlogin.newlogin.commands.ResetPasswordCommand;
import com.newlogin.newlogin.commands.UnregisterCommand;
import com.newlogin.newlogin.config.ConfigManager;
import com.newlogin.newlogin.config.ConfigValidator;
import com.newlogin.newlogin.listeners.PlayerListener;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;

public class NewLogin extends JavaPlugin {
   private PlayerManager playerManager;
   private LoginManager loginManager;
   private DataManager dataManager;
   private ConfigManager configManager;
   private EmailManager emailManager;

   public void onEnable() {
      this.configManager = new ConfigManager(this);
      ConfigValidator.validateAndRepair(this);
      this.playerManager = new PlayerManager();
      this.dataManager = new DataManager(this);
      this.dataManager.loadPlayerData(this.playerManager);
      this.loginManager = new LoginManager(this, this.playerManager);
      this.emailManager = new EmailManager(this);
      this.registerCommand("register", new RegisterCommand(this));
      this.registerCommand("login", new LoginCommand(this));
      this.registerCommand("changepassword", new ChangePasswordCommand(this));
      this.registerCommand("resetpassword", new ResetPasswordCommand(this));
      this.registerCommand("logout", new LogoutCommand(this));
      this.registerCommand("unregister", new UnregisterCommand(this));
      this.registerCommand("newlogin", new NewLoginAdminCommand(this));
      this.registerCommand("email", new EmailCommand(this));
      this.getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
      this.getLogger().info("NewLogin 4.1.0 enabled.");
   }

   public void onDisable() {
      if (this.loginManager != null) {
         this.loginManager.restoreAllOnlinePlayers();
      }

      if (this.dataManager != null && this.playerManager != null) {
         this.dataManager.savePlayerData(this.playerManager);
      }

      if (this.emailManager != null) {
         this.emailManager.shutdown();
      }

      this.getLogger().info("NewLogin disabled.");
   }

   private void registerCommand(String name, Object executor) {
      PluginCommand command = this.getCommand(name);
      if (command == null) {
         this.getLogger().warning("Missing command in plugin.yml: " + name);
      } else {
         if (executor instanceof CommandExecutor commandExecutor) {
            command.setExecutor(commandExecutor);
         }

         if (executor instanceof TabCompleter tabCompleter) {
            command.setTabCompleter(tabCompleter);
         }
      }
   }

   public PlayerManager getPlayerManager() {
      return this.playerManager;
   }

   public LoginManager getLoginManager() {
      return this.loginManager;
   }

   public DataManager getDataManager() {
      return this.dataManager;
   }

   public ConfigManager getConfigManager() {
      return this.configManager;
   }

   public EmailManager getEmailManager() {
      return this.emailManager;
   }
}

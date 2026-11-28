package com.newlogin.newlogin.config;

import com.newlogin.newlogin.NewLogin;
import org.bukkit.configuration.file.FileConfiguration;

public final class ConfigValidator {
   private ConfigValidator() {
   }

   public static boolean validateAndRepair(NewLogin plugin) {
      ConfigManager manager = plugin.getConfigManager();
      FileConfiguration config = manager.getConfig();
      boolean changed = false;
      boolean valid = true;
      int min = config.getInt("password.min-length", 6);
      int max = config.getInt("password.max-length", 32);
      if (min < 1) {
         plugin.getLogger().warning("password.min-length must be >= 1. Using 1.");
         config.set("password.min-length", 1);
         changed = true;
      }

      if (max < Math.max(min, 1)) {
         plugin.getLogger().warning("password.max-length must be >= password.min-length. Repairing value.");
         config.set("password.max-length", Math.max(min, 1));
         changed = true;
      }

      if (config.getInt("password.pbkdf2-iterations", 210000) < 100000) {
         plugin.getLogger().warning("password.pbkdf2-iterations is too low. Using 100000.");
         config.set("password.pbkdf2-iterations", 100000);
         changed = true;
      }

      if (config.getInt("session.login-timeout", 60) < 0) {
         plugin.getLogger().warning("session.login-timeout cannot be negative. Using 0.");
         config.set("session.login-timeout", 0);
         changed = true;
      }

      if (config.getInt("session.duration", 3600) < 1) {
         plugin.getLogger().warning("session.duration must be >= 1. Using 3600.");
         config.set("session.duration", 3600);
         changed = true;
      }

      if (config.getInt("security.max-login-attempts", 3) < 1) {
         plugin.getLogger().warning("security.max-login-attempts must be >= 1. Using 3.");
         config.set("security.max-login-attempts", 3);
         changed = true;
      }

      if (config.getInt("security.lockout-duration", 300) < 0) {
         plugin.getLogger().warning("security.lockout-duration cannot be negative. Using 0.");
         config.set("security.lockout-duration", 0);
         changed = true;
      }

      int smtpPort = config.getInt("email.smtp.port", 587);
      if (smtpPort < 1 || smtpPort > 65535) {
         plugin.getLogger().warning("email.smtp.port must be between 1 and 65535. Using 587.");
         config.set("email.smtp.port", 587);
         changed = true;
      }

      String storageType = config.getString("storage.type", "yaml");
      if (!"yaml".equalsIgnoreCase(storageType)) {
         plugin.getLogger().severe("Only YAML storage is implemented. Forcing storage.type to yaml.");
         config.set("storage.type", "yaml");
         changed = true;
         valid = false;
      }

      if (config.getBoolean("captcha.enabled", false)) {
         plugin.getLogger().severe("Captcha is not implemented in this release. Disabling captcha.enabled.");
         config.set("captcha.enabled", false);
         changed = true;
         valid = false;
      }

      if (changed) {
         manager.saveConfig();
      }

      return valid;
   }
}

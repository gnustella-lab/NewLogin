package com.newlogin.newlogin.config;

import com.newlogin.newlogin.NewLogin;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;

public class ConfigManager {
   private final NewLogin plugin;
   private FileConfiguration config;

   public ConfigManager(NewLogin plugin) {
      this.plugin = plugin;
      this.loadConfig();
   }

   public void loadConfig() {
      this.plugin.saveDefaultConfig();
      this.plugin.reloadConfig();
      this.config = this.plugin.getConfig();
   }

   public void reloadConfig() {
      this.plugin.reloadConfig();
      this.config = this.plugin.getConfig();
   }

   public void saveConfig() {
      this.plugin.saveConfig();
   }

   public FileConfiguration getConfig() {
      return this.config;
   }

   public int getMinPasswordLength() {
      return Math.max(1, this.config.getInt("password.min-length", 6));
   }

   public int getMaxPasswordLength() {
      return Math.max(this.getMinPasswordLength(), this.config.getInt("password.max-length", 32));
   }

   public boolean requireStrongPassword() {
      return this.config.getBoolean("password.require-strong", false);
   }

   public int getPasswordIterations() {
      return Math.max(100000, this.config.getInt("password.pbkdf2-iterations", 210000));
   }

   public int getLoginTimeout() {
      return Math.max(0, this.config.getInt("session.login-timeout", 60));
   }

   public boolean enableAutoLogin() {
      return this.config.getBoolean("session.auto-login", false);
   }

   public int getSessionDuration() {
      return Math.max(1, this.config.getInt("session.duration", 3600));
   }

   public int getMaxLoginAttempts() {
      return Math.max(1, this.config.getInt("security.max-login-attempts", 3));
   }

   public int getMaxIpLoginAttempts() {
      return Math.max(this.getMaxLoginAttempts(), this.config.getInt("security.ip-max-login-attempts", 12));
   }

   public int getLockoutDuration() {
      return Math.max(0, this.config.getInt("security.lockout-duration", 300));
   }

   public boolean preventCommandsBeforeLogin() {
      return this.config.getBoolean("security.prevent-commands", true);
   }

   public boolean preventChatBeforeLogin() {
      return this.config.getBoolean("security.prevent-chat", true);
   }

   public boolean enableLoginSpawn() {
      return this.config.getBoolean("login-spawn.enabled", false);
   }

   public Location getLoginSpawn() {
      String worldName = this.config.getString("login-spawn.world", "world");
      World world = Bukkit.getWorld(worldName);
      if (world == null) {
         this.plugin.getLogger().warning("Login spawn world not found: " + worldName);
         return null;
      } else {
         return new Location(
            world,
            this.config.getDouble("login-spawn.x", 0.0),
            this.config.getDouble("login-spawn.y", 64.0),
            this.config.getDouble("login-spawn.z", 0.0),
            (float)this.config.getDouble("login-spawn.yaw", 0.0),
            (float)this.config.getDouble("login-spawn.pitch", 0.0)
         );
      }
   }

   public void setLoginSpawn(Location location) {
      if (location != null && location.getWorld() != null) {
         this.config.set("login-spawn.enabled", true);
         this.config.set("login-spawn.world", location.getWorld().getName());
         this.config.set("login-spawn.x", location.getX());
         this.config.set("login-spawn.y", location.getY());
         this.config.set("login-spawn.z", location.getZ());
         this.config.set("login-spawn.yaw", location.getYaw());
         this.config.set("login-spawn.pitch", location.getPitch());
         this.saveConfig();
      }
   }

   public boolean enableLoginInvisibility() {
      return this.config.getBoolean("login-protection.invisibility", false);
   }

   public boolean enableLoginBlindness() {
      return this.config.getBoolean("login-protection.blindness", false);
   }

   public boolean enableDamageProtection() {
      return this.config.getBoolean("login-protection.no-damage", true);
   }

   public boolean enableHungerProtection() {
      return this.config.getBoolean("login-protection.no-hunger", true);
   }

   public boolean isEmailSystemEnabled() {
      return this.config.getBoolean("email.enabled", false);
   }

   public String getSmtpHost() {
      return this.config.getString("email.smtp.host", "");
   }

   public int getSmtpPort() {
      return this.config.getInt("email.smtp.port", 587);
   }

   public String getSmtpUsername() {
      return this.config.getString("email.smtp.username", "");
   }

   public String getSmtpPassword() {
      return this.config.getString("email.smtp.password", "");
   }

   public boolean isSmtpTlsEnabled() {
      return this.config.getBoolean("email.smtp.tls", true);
   }

   public int getSmtpConnectionTimeoutMillis() {
      return Math.max(1000, this.config.getInt("email.smtp.connection-timeout-ms", 10000));
   }

   public int getSmtpReadTimeoutMillis() {
      return Math.max(1000, this.config.getInt("email.smtp.read-timeout-ms", 10000));
   }

   public String getEmailFrom() {
      return this.config.getString("email.from", "noreply@localhost");
   }

   public String getEmailSubjectConfirmation() {
      return this.config.getString("email.subjects.confirmation", "Confirm your email");
   }

   public String getEmailSubjectRecovery() {
      return this.config.getString("email.subjects.recovery", "Password recovery");
   }

   public int getEmailConfirmationExpirySeconds() {
      return Math.max(60, this.config.getInt("email.confirmation-expiry-seconds", 900));
   }

   public int getEmailRecoveryExpirySeconds() {
      return Math.max(60, this.config.getInt("email.recovery-expiry-seconds", 900));
   }

   public int getEmailMaxCodeAttempts() {
      return Math.max(1, this.config.getInt("email.max-code-attempts", 5));
   }

   public int getEmailPlayerCooldownSeconds() {
      return Math.max(0, this.config.getInt("email.player-cooldown-seconds", 60));
   }

   public int getEmailIpCooldownSeconds() {
      return Math.max(0, this.config.getInt("email.ip-cooldown-seconds", 60));
   }

   public boolean enableCaptcha() {
      return this.config.getBoolean("captcha.enabled", false);
   }

   public int getCaptchaLength() {
      return this.config.getInt("captcha.length", 0);
   }

   public String getCaptchaType() {
      return this.config.getString("captcha.type", "disabled");
   }

   public List<String> getAllowedCommandsBeforeLogin() {
      return this.config.getStringList("security.allowed-commands");
   }

   public boolean isCommandAllowedBeforeLogin(String commandLine) {
      String label = normalizeCommandLabel(commandLine);

      for (String allowed : this.getAllowedCommandsBeforeLogin()) {
         if (label.equals(normalizeCommandLabel(allowed))) {
            return true;
         }
      }

      return false;
   }

   public static String normalizeCommandLabel(String commandLine) {
      if (commandLine == null) {
         return "";
      }

      String normalized = commandLine.trim().toLowerCase(Locale.ROOT);
      if (normalized.startsWith("/")) {
         normalized = normalized.substring(1);
      }

      int space = normalized.indexOf(32);
      if (space >= 0) {
         normalized = normalized.substring(0, space);
      }

      int namespace = normalized.indexOf(58);
      if (namespace >= 0 && namespace < normalized.length() - 1) {
         normalized = normalized.substring(namespace + 1);
      }

      return normalized;
   }

   public String getMessage(String key) {
      return this.legacy(this.config.getString("messages." + key, "&cMissing message: " + key));
   }

   public String getMessage(String key, String placeholder) {
      return this.getMessage(key)
         .replace("{value}", placeholder)
         .replace("{player}", placeholder)
         .replace("{email}", placeholder)
         .replace("{time}", placeholder)
         .replace("{min}", placeholder)
         .replace("{max}", placeholder)
         .replace("{file}", placeholder)
         .replace("{" + key + "}", placeholder);
   }

   public String formatMessage(String key, String placeholder, String value) {
      return this.getMessage(key).replace("{" + placeholder + "}", value);
   }

   public Component color(String text) {
      return LegacyComponentSerializer.legacyAmpersand().deserialize(text == null ? "" : text);
   }

   public Component messageComponent(String key) {
      return this.color(this.config.getString("messages." + key, "&cMissing message: " + key));
   }

   private String legacy(String text) {
      if (text == null) {
         return "";
      }
      return text.replaceAll("&(?=[0-9a-fk-orA-FK-OR])", "§");
   }

   public boolean isDebugEnabled() {
      return this.config.getBoolean("debug", false);
   }

   public String getStorageType() {
      return this.config.getString("storage.type", "yaml");
   }

   public String getDatabaseHost() {
      return this.config.getString("storage.mysql.host", "");
   }

   public int getDatabasePort() {
      return this.config.getInt("storage.mysql.port", 0);
   }

   public String getDatabaseName() {
      return this.config.getString("storage.mysql.database", "");
   }

   public String getDatabaseUsername() {
      return this.config.getString("storage.mysql.username", "");
   }

   public String getDatabasePassword() {
      return this.config.getString("storage.mysql.password", "");
   }

   public String getTablePrefix() {
      return this.config.getString("storage.mysql.table-prefix", "");
   }

   public boolean shouldStoreLastIp() {
      return this.config.getBoolean("privacy.store-last-ip", true);
   }

   public boolean logSuccessfulLogins() {
      return this.config.getBoolean("logging.successful-logins", true);
   }

   public boolean logFailedLogins() {
      return this.config.getBoolean("logging.failed-logins", true);
   }

   public boolean logPasswordChanges() {
      return this.config.getBoolean("logging.password-changes", true);
   }

   public boolean logRegistrations() {
      return this.config.getBoolean("logging.registrations", true);
   }

   public boolean logSensitiveAdminLookups() {
      return this.config.getBoolean("logging.sensitive-admin-lookups", true);
   }
}

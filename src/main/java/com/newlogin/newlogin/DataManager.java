package com.newlogin.newlogin;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

public class DataManager {
   private static final int SCHEMA_VERSION = 2;
   private final NewLogin plugin;
   private final Object ioLock = new Object();
   private FileConfiguration dataConfig;
   private final File configFile;

   public DataManager(NewLogin plugin) {
      this.plugin = plugin;
      this.configFile = new File(plugin.getDataFolder(), "players.yml");
      if (!this.configFile.exists()) {
         plugin.getDataFolder().mkdirs();

         try {
            if (this.configFile.createNewFile()) {
               plugin.getLogger().info("Created players.yml.");
            }
         } catch (IOException ex) {
            plugin.getLogger().severe("Could not create players.yml: " + ex.getMessage());
         }
      }

      this.reloadConfig();
   }

   public void reloadConfig() {
      synchronized (this.ioLock) {
         this.dataConfig = YamlConfiguration.loadConfiguration(this.configFile);
      }
   }

   public FileConfiguration getConfig() {
      if (this.dataConfig == null) {
         this.reloadConfig();
      }

      return this.dataConfig;
   }

   public void saveConfig() {
      synchronized (this.ioLock) {
         try {
            this.getConfig().save(this.configFile);
         } catch (IOException ex) {
            this.plugin.getLogger().severe("Could not save " + this.configFile + ": " + ex.getMessage());
         }
      }
   }

   public void loadPlayerData(PlayerManager playerManager) {
      this.reloadConfig();
      FileConfiguration config = this.getConfig();
      int schemaVersion = config.getInt("schema-version", 1);
      if (schemaVersion < 2 && config.contains("players")) {
         this.backupData();
         config.set("schema-version", 2);
         this.saveConfig();
      }

      if (!config.contains("players")) {
         this.plugin.getLogger().info("No player data found.");
      } else {
         int loaded = 0;
         int skipped = 0;
         ConfigurationSection section = config.getConfigurationSection("players");
         if (section != null) {
            for (String uuidString : section.getKeys(false)) {
               try {
                  UUID uuid = UUID.fromString(uuidString);
                  String base = "players." + uuidString + ".";
                  String password = config.getString(base + "password");
                  if (password != null && !password.isBlank()) {
                     long registrationDate = config.getLong(base + "registration-date", System.currentTimeMillis());
                     long lastLogin = config.getLong(base + "last-login", registrationDate);
                     int loginCount = config.getInt(base + "login-count", 0);
                     String lastIp = config.getString(base + "last-ip", null);
                     String email = config.getString(base + "email", null);
                     boolean verified = config.contains(base + "email-verified")
                        ? config.getBoolean(base + "email-verified", false)
                        : email != null && !email.isBlank();
                     playerManager.registerPlayer(uuid, password);
                     playerManager.setPlayerData(uuid, new PlayerManager.PlayerData(registrationDate, lastLogin, loginCount, lastIp));
                     if (email != null && !email.isBlank()) {
                        playerManager.setPlayerEmail(uuid, email);
                        playerManager.setEmailVerified(uuid, verified);
                     }

                     loaded++;
                  } else {
                     this.plugin.getLogger().warning("Skipping player without a password hash: " + uuidString);
                     skipped++;
                  }
               } catch (IllegalArgumentException ex) {
                  this.plugin.getLogger().warning("Invalid UUID in players.yml: " + uuidString);
                  skipped++;
               } catch (Exception ex) {
                  this.plugin.getLogger().warning("Failed to load player " + uuidString + ": " + ex.getMessage());
                  skipped++;
               }
            }

            this.plugin.getLogger().info("Loaded data for " + loaded + " players.");
            if (skipped > 0) {
               this.plugin.getLogger().warning(skipped + " player entries were skipped.");
            }
         }
      }
   }

   public void savePlayerData(PlayerManager playerManager) {
      this.writeSnapshot(playerManager.snapshot());
   }

   public void savePlayerDataAsync(PlayerManager playerManager) {
      PlayerManager.PlayerSnapshot snapshot = playerManager.snapshot();
      this.plugin.getServer().getScheduler().runTaskAsynchronously(this.plugin, () -> this.writeSnapshot(snapshot));
   }

   private void writeSnapshot(PlayerManager.PlayerSnapshot snapshot) {
      YamlConfiguration output = new YamlConfiguration();
      output.set("schema-version", 2);

      for (PlayerManager.PlayerRecord record : snapshot.records()) {
         String base = "players." + record.uuid() + ".";
         output.set(base + "password", record.passwordHash());
         output.set(base + "registration-date", record.data().getRegistrationDate());
         output.set(base + "last-login", record.data().getLastLogin());
         output.set(base + "login-count", record.data().getLoginCount());
         output.set(base + "last-ip", record.data().getLastIP());
         output.set(base + "email", record.email());
         output.set(base + "email-verified", record.emailVerified());
      }

      synchronized (this.ioLock) {
         try {
            output.save(this.configFile);
            this.dataConfig = output;
         } catch (IOException ex) {
            this.plugin.getLogger().severe("Could not save players.yml: " + ex.getMessage());
         }
      }
   }

   public void removePlayerData(UUID uuid) {
      synchronized (this.ioLock) {
         this.reloadConfig();
         this.getConfig().set("players." + uuid, null);
         this.saveConfig();
      }

      this.plugin.getLogger().info("Removed data from players.yml for " + uuid);
   }

   public boolean hasPlayerData(UUID uuid) {
      return this.getConfig().contains("players." + uuid);
   }

   public void backupData() {
      this.backupDataFile();
   }

   public File backupDataFile() {
      synchronized (this.ioLock) {
         File backupFile = new File(this.plugin.getDataFolder(), "players-backup-" + System.currentTimeMillis() + ".yml");

         File var10000;
         try {
            this.getConfig().save(backupFile);
            this.plugin.getLogger().info("Backup created: " + backupFile.getName());
            var10000 = backupFile;
         } catch (IOException ex) {
            this.plugin.getLogger().severe("Could not create backup: " + ex.getMessage());
            return null;
         }

         return var10000;
      }
   }

   public int getTotalRegisteredPlayers() {
      ConfigurationSection players = this.getConfig().getConfigurationSection("players");
      return players == null ? 0 : players.getKeys(false).size();
   }
}

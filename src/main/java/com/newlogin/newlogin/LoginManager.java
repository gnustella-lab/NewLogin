package com.newlogin.newlogin;

import java.net.InetSocketAddress;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class LoginManager {
   private static final SecureRandom RANDOM = new SecureRandom();
   private final NewLogin plugin;
   private final PlayerManager playerManager;
   private final Map<UUID, Boolean> loggedInPlayers = new ConcurrentHashMap<>();
   private final Map<UUID, Integer> loginAttempts = new ConcurrentHashMap<>();
   private final Map<UUID, Long> lockoutTime = new ConcurrentHashMap<>();
   private final Map<String, Integer> ipLoginAttempts = new ConcurrentHashMap<>();
   private final Map<String, Long> ipLockoutTime = new ConcurrentHashMap<>();
   private final Map<String, LoginManager.SessionData> sessions = new ConcurrentHashMap<>();
   private final Map<UUID, Location> savedLocations = new ConcurrentHashMap<>();
   private final Map<UUID, Boolean> invisiblePlayers = new ConcurrentHashMap<>();
   private final Map<UUID, Boolean> blindedPlayers = new ConcurrentHashMap<>();

   public LoginManager(NewLogin plugin, PlayerManager playerManager) {
      this.plugin = plugin;
      this.playerManager = playerManager;
   }

   public boolean isLoggedIn(UUID uuid) {
      return this.loggedInPlayers.getOrDefault(uuid, false);
   }

   public void setLoggedIn(UUID uuid, boolean loggedIn) {
      if (loggedIn) {
         this.loggedInPlayers.put(uuid, true);
         this.resetLoginAttempts(uuid);
      } else {
         this.loggedInPlayers.remove(uuid);
      }
   }

   public boolean isLockedOut(UUID uuid) {
      return this.isLocked(this.lockoutTime, uuid);
   }

   public boolean isIpLockedOut(String ip) {
      return this.isLocked(this.ipLockoutTime, ip);
   }

   private <T> boolean isLocked(Map<T, Long> lockouts, T key) {
      Long until = lockouts.get(key);
      if (until == null) {
         return false;
      } else if (System.currentTimeMillis() >= until) {
         lockouts.remove(key);
         return false;
      } else {
         return true;
      }
   }

   public int getRemainingLockoutTime(UUID uuid) {
      return this.remainingSeconds(this.lockoutTime.get(uuid));
   }

   public int getRemainingIpLockoutTime(String ip) {
      return this.remainingSeconds(this.ipLockoutTime.get(ip));
   }

   private int remainingSeconds(Long until) {
      return until == null ? 0 : (int)Math.max(0L, (until - System.currentTimeMillis()) / 1000L);
   }

   public void incrementLoginAttempts(UUID uuid) {
      this.incrementLoginAttempts(uuid, null);
   }

   public void incrementLoginAttempts(UUID uuid, String ip) {
      int attempts = this.loginAttempts.merge(uuid, 1, Integer::sum);
      if (attempts >= this.plugin.getConfigManager().getMaxLoginAttempts()) {
         this.lockoutTime.put(uuid, System.currentTimeMillis() + this.plugin.getConfigManager().getLockoutDuration() * 1000L);
      }

      if (ip != null && !ip.isBlank()) {
         int ipAttempts = this.ipLoginAttempts.merge(ip, 1, Integer::sum);
         if (ipAttempts >= this.plugin.getConfigManager().getMaxIpLoginAttempts()) {
            this.ipLockoutTime.put(ip, System.currentTimeMillis() + this.plugin.getConfigManager().getLockoutDuration() * 1000L);
         }
      }
   }

   public int getLoginAttempts(UUID uuid) {
      return this.loginAttempts.getOrDefault(uuid, 0);
   }

   public void resetLoginAttempts(UUID uuid) {
      this.loginAttempts.remove(uuid);
      this.lockoutTime.remove(uuid);
   }

   public void resetLoginAttempts(UUID uuid, String ip) {
      this.resetLoginAttempts(uuid);
      if (ip != null) {
         this.ipLoginAttempts.remove(ip);
         this.ipLockoutTime.remove(ip);
      }
   }

   public String hashPassword(String password, String ignoredSalt) {
      return PasswordHasher.hash(password, this.plugin.getConfigManager().getPasswordIterations());
   }

   public String generateSalt() {
      byte[] salt = new byte[16];
      RANDOM.nextBytes(salt);
      return Base64.getEncoder().encodeToString(salt);
   }

   public boolean checkPassword(UUID uuid, String password) {
      String stored = this.playerManager.getHashedPassword(uuid);
      PasswordHasher.VerificationResult result = PasswordHasher.verify(password, stored, this.plugin.getConfigManager().getPasswordIterations());
      if (result.valid() && result.needsRehash()) {
         this.playerManager.setHashedPassword(uuid, PasswordHasher.hash(password, this.plugin.getConfigManager().getPasswordIterations()));
         this.plugin.getDataManager().savePlayerDataAsync(this.playerManager);
      }

      return result.valid();
   }

   public boolean isPasswordValid(String password) {
      return this.getPasswordValidationError(password) == null;
   }

   public String getPasswordValidationError(String password) {
      if (password == null) {
         return this.plugin
            .getConfigManager()
            .formatMessage("password-too-short", "min", String.valueOf(this.plugin.getConfigManager().getMinPasswordLength()));
      }

      if (password.length() < this.plugin.getConfigManager().getMinPasswordLength()) {
         return this.plugin
            .getConfigManager()
            .formatMessage("password-too-short", "min", String.valueOf(this.plugin.getConfigManager().getMinPasswordLength()));
      }

      if (password.length() > this.plugin.getConfigManager().getMaxPasswordLength()) {
         return this.plugin.getConfigManager().formatMessage("password-too-long", "max", String.valueOf(this.plugin.getConfigManager().getMaxPasswordLength()));
      }

      if (this.plugin.getConfigManager().requireStrongPassword()) {
         boolean upper = password.chars().anyMatch(Character::isUpperCase);
         boolean lower = password.chars().anyMatch(Character::isLowerCase);
         boolean digit = password.chars().anyMatch(Character::isDigit);
         if (!upper || !lower || !digit) {
            return this.plugin.getConfigManager().getMessage("password-weak");
         }
      }

      return null;
   }

   public void kickUnregisteredPlayer(Player player) {
      int timeout = this.plugin.getConfigManager().getLoginTimeout();
      if (timeout > 0 && !player.hasPermission("newlogin.bypass.timeout")) {
         UUID uuid = player.getUniqueId();
         this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            Player online = Bukkit.getPlayer(uuid);
            if (online != null && online.isOnline() && !this.isLoggedIn(uuid)) {
               online.kick(this.plugin.getConfigManager().messageComponent("login-timeout-kick"));
            }
         }, timeout * 20L);
      }
   }

   public void createSession(UUID uuid, String ipAddress) {
      if (this.plugin.getConfigManager().enableAutoLogin()) {
         long expiry = System.currentTimeMillis() + this.plugin.getConfigManager().getSessionDuration() * 1000L;
         this.sessions.put(this.sessionKey(uuid, ipAddress), new LoginManager.SessionData(uuid, expiry));
      }
   }

   public boolean hasValidSession(UUID uuid, String ipAddress) {
      this.clearExpiredSessions();
      LoginManager.SessionData data = this.sessions.get(this.sessionKey(uuid, ipAddress));
      return data != null && data.playerUUID.equals(uuid) && data.expiryTime > System.currentTimeMillis();
   }

   public void removeSession(String ipAddress) {
      this.sessions.keySet().removeIf(key -> key.endsWith("@" + ipAddress));
   }

   public void clearExpiredSessions() {
      long now = System.currentTimeMillis();
      this.sessions.entrySet().removeIf(entry -> entry.getValue().expiryTime <= now);
   }

   private String sessionKey(UUID uuid, String ipAddress) {
      return uuid + "@" + (ipAddress == null ? "unknown" : ipAddress);
   }

   public void saveAndTeleportToLoginSpawn(Player player) {
      Location spawn = this.plugin.getConfigManager().getLoginSpawn();
      if (spawn != null) {
         this.savedLocations.putIfAbsent(player.getUniqueId(), player.getLocation());
         this.plugin.getServer().getScheduler().runTask(this.plugin, () -> player.teleport(spawn));
      }
   }

   public void restorePlayerLocation(Player player) {
      Location location = this.savedLocations.remove(player.getUniqueId());
      if (location != null) {
         this.plugin.getServer().getScheduler().runTask(this.plugin, () -> player.teleport(location));
      }
   }

   public boolean hasSavedLocation(UUID uuid) {
      return this.savedLocations.containsKey(uuid);
   }

   public Location getSavedLocation(UUID uuid) {
      return this.savedLocations.get(uuid);
   }

   public void setSavedLocation(UUID uuid, Location location) {
      this.savedLocations.put(uuid, location);
   }

   public void removeSavedLocation(UUID uuid) {
      this.savedLocations.remove(uuid);
   }

   public void setPlayerInvisible(Player player, boolean invisible) {
      UUID uuid = player.getUniqueId();
      if (invisible) {
         if (this.plugin.getConfigManager().enableLoginInvisibility()) {
            this.invisiblePlayers.put(uuid, true);
            player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, Integer.MAX_VALUE, 0, false, false));

            for (Player other : Bukkit.getOnlinePlayers()) {
               if (!other.equals(player)) {
                  other.hidePlayer(this.plugin, player);
               }
            }
         }
      } else {
         this.invisiblePlayers.remove(uuid);
         player.removePotionEffect(PotionEffectType.INVISIBILITY);

         for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(player)) {
               other.showPlayer(this.plugin, player);
            }
         }
      }
   }

   public boolean isPlayerInvisible(UUID uuid) {
      return this.invisiblePlayers.getOrDefault(uuid, false);
   }

   public void setPlayerBlind(Player player, boolean blind) {
      UUID uuid = player.getUniqueId();
      if (blind) {
         if (this.plugin.getConfigManager().enableLoginBlindness()) {
            this.blindedPlayers.put(uuid, true);
            player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, Integer.MAX_VALUE, 0, false, false));
         }
      } else {
         this.blindedPlayers.remove(uuid);
         player.removePotionEffect(PotionEffectType.BLINDNESS);
      }
   }

   public void hideNewPlayerFromUnloggedPlayers(Player player) {
      if (this.plugin.getConfigManager().enableLoginInvisibility()) {
         for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(player) && !this.isLoggedIn(other.getUniqueId())) {
               player.hidePlayer(this.plugin, other);
            }

            if (!other.equals(player) && !this.isLoggedIn(player.getUniqueId())) {
               other.hidePlayer(this.plugin, player);
            }
         }
      }
   }

   public void processSuccessfulLogin(Player player) {
      UUID uuid = player.getUniqueId();
      String ip = this.getAddress(player);
      this.setLoggedIn(uuid, true);
      this.resetLoginAttempts(uuid, ip);
      this.playerManager.updateLastLogin(uuid, ip, this.plugin.getConfigManager().shouldStoreLastIp());
      this.createSession(uuid, ip);
      if (this.plugin.getConfigManager().enableLoginSpawn()) {
         this.restorePlayerLocation(player);
      }

      this.setPlayerInvisible(player, false);
      this.setPlayerBlind(player, false);

      for (Player other : Bukkit.getOnlinePlayers()) {
         if (!other.equals(player)) {
            other.showPlayer(this.plugin, player);
            player.showPlayer(this.plugin, other);
         }
      }

      this.plugin.getDataManager().savePlayerDataAsync(this.playerManager);
   }

   public void processPlayerJoin(Player player) {
      UUID uuid = player.getUniqueId();
      String ip = this.getAddress(player);
      this.clearExpiredSessions();
      if (this.playerManager.isRegistered(uuid) && this.hasValidSession(uuid, ip)) {
         this.processSuccessfulLogin(player);
         player.sendMessage(this.plugin.getConfigManager().getMessage("auto-login-success"));
      } else {
         if (!this.isLoggedIn(uuid)) {
            player.sendMessage(this.plugin.getConfigManager().getMessage("welcome"));
            if (this.plugin.getConfigManager().enableLoginSpawn()) {
               this.saveAndTeleportToLoginSpawn(player);
            }

            this.setPlayerInvisible(player, true);
            this.setPlayerBlind(player, true);
            this.hideNewPlayerFromUnloggedPlayers(player);
            this.kickUnregisteredPlayer(player);
         }
      }
   }

   public void processPlayerQuit(Player player) {
      UUID uuid = player.getUniqueId();
      this.setLoggedIn(uuid, false);
      this.setPlayerInvisible(player, false);
      this.setPlayerBlind(player, false);
      this.savedLocations.remove(uuid);
   }

   public void processLogout(Player player) {
      this.setLoggedIn(player.getUniqueId(), false);
      if (this.plugin.getConfigManager().enableLoginSpawn()) {
         this.saveAndTeleportToLoginSpawn(player);
      }

      this.setPlayerInvisible(player, true);
      this.setPlayerBlind(player, true);
      this.hideNewPlayerFromUnloggedPlayers(player);
   }

   public void restoreAllOnlinePlayers() {
      for (Player player : Bukkit.getOnlinePlayers()) {
         this.setPlayerInvisible(player, false);
         this.setPlayerBlind(player, false);
         this.savedLocations.remove(player.getUniqueId());
      }
   }

   public String getAddress(Player player) {
      InetSocketAddress address = player.getAddress();
      return address != null && address.getAddress() != null ? address.getAddress().getHostAddress() : "unknown";
   }

   public static class SessionData {
      private final UUID playerUUID;
      private final long expiryTime;

      public SessionData(UUID playerUUID, long expiryTime) {
         this.playerUUID = playerUUID;
         this.expiryTime = expiryTime;
      }

      public UUID getPlayerUUID() {
         return this.playerUUID;
      }

      public long getExpiryTime() {
         return this.expiryTime;
      }
   }
}

package com.newlogin.newlogin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerManager {
   private final Map<UUID, String> registeredPlayers = new ConcurrentHashMap<>();
   private final Map<UUID, PlayerManager.PlayerData> playerData = new ConcurrentHashMap<>();
   private final Map<UUID, String> playerEmails = new ConcurrentHashMap<>();
   private final Map<UUID, Boolean> emailVerified = new ConcurrentHashMap<>();
   private final Map<UUID, PlayerManager.PendingEmailData> pendingEmails = new ConcurrentHashMap<>();
   private final Map<UUID, PlayerManager.PendingRecoveryData> pendingRecoveries = new ConcurrentHashMap<>();

   public boolean isRegistered(UUID uuid) {
      return this.registeredPlayers.containsKey(uuid);
   }

   public void registerPlayer(UUID uuid, String passwordHash) {
      this.registeredPlayers.put(uuid, passwordHash);
      this.playerData.putIfAbsent(uuid, new PlayerManager.PlayerData(System.currentTimeMillis()));
   }

   public void unregisterPlayer(UUID uuid) {
      this.registeredPlayers.remove(uuid);
      this.playerData.remove(uuid);
      this.playerEmails.remove(uuid);
      this.emailVerified.remove(uuid);
      this.pendingEmails.remove(uuid);
      this.pendingRecoveries.remove(uuid);
   }

   public String getHashedPassword(UUID uuid) {
      return this.registeredPlayers.get(uuid);
   }

   public void setHashedPassword(UUID uuid, String passwordHash) {
      if (!this.registeredPlayers.containsKey(uuid)) {
         throw new IllegalArgumentException("Player is not registered: " + uuid);
      }

      this.registeredPlayers.put(uuid, passwordHash);
   }

   public Map<UUID, String> getRegisteredPlayers() {
      return Collections.unmodifiableMap(this.registeredPlayers);
   }

   public int getRegisteredCount() {
      return this.registeredPlayers.size();
   }

   public void updateLastLogin(UUID uuid, String ipAddress, boolean storeLastIp) {
      PlayerManager.PlayerData data = this.playerData.computeIfAbsent(uuid, ignored -> new PlayerManager.PlayerData(System.currentTimeMillis()));
      data.setLastLogin(System.currentTimeMillis());
      data.incrementLoginCount();
      if (storeLastIp) {
         data.setLastIP(ipAddress);
      } else {
         data.setLastIP(null);
      }
   }

   public void updateLastLogin(UUID uuid) {
      this.updateLastLogin(uuid, null, false);
   }

   public PlayerManager.PlayerData getPlayerData(UUID uuid) {
      return this.playerData.get(uuid);
   }

   public void setPlayerData(UUID uuid, PlayerManager.PlayerData data) {
      this.playerData.put(uuid, data);
   }

   public String getPlayerEmail(UUID uuid) {
      return this.playerEmails.get(uuid);
   }

   public void setPlayerEmail(UUID uuid, String email) {
      if (email != null && !email.isBlank()) {
         this.playerEmails.put(uuid, normalizeEmail(email));
      } else {
         this.playerEmails.remove(uuid);
         this.emailVerified.remove(uuid);
      }
   }

   public void setEmailVerified(UUID uuid, boolean verified) {
      if (verified) {
         this.emailVerified.put(uuid, true);
      } else {
         this.emailVerified.remove(uuid);
      }
   }

   public boolean isEmailVerified(UUID uuid) {
      return this.emailVerified.getOrDefault(uuid, false);
   }

   public boolean isEmailInUse(String email, UUID exceptUuid) {
      String normalized = normalizeEmail(email);

      for (Entry<UUID, String> entry : this.playerEmails.entrySet()) {
         if (!entry.getKey().equals(exceptUuid) && entry.getValue().equalsIgnoreCase(normalized)) {
            return true;
         }
      }

      return false;
   }

   public UUID getPlayerByEmail(String email) {
      String normalized = normalizeEmail(email);

      for (Entry<UUID, String> entry : this.playerEmails.entrySet()) {
         if (entry.getValue().equalsIgnoreCase(normalized)) {
            return entry.getKey();
         }
      }

      return null;
   }

   public Map<UUID, String> getPlayerEmails() {
      return Collections.unmodifiableMap(this.playerEmails);
   }

   public void setPendingEmail(UUID uuid, String email, String code) {
      this.setPendingEmail(uuid, email, code, System.currentTimeMillis(), 900000L, 5);
   }

   public void setPendingEmail(UUID uuid, String email, String code, long timestamp, long expiryMillis, int maxAttempts) {
      this.pendingEmails.put(uuid, new PlayerManager.PendingEmailData(normalizeEmail(email), code, timestamp, expiryMillis, maxAttempts));
   }

   public PlayerManager.PendingEmailData getPendingEmailData(UUID uuid) {
      PlayerManager.PendingEmailData data = this.pendingEmails.get(uuid);
      if (data != null && data.isExpired()) {
         this.pendingEmails.remove(uuid);
         return null;
      } else {
         return data;
      }
   }

   public String getPendingEmail(UUID uuid) {
      PlayerManager.PendingEmailData data = this.getPendingEmailData(uuid);
      return data == null ? null : data.getEmail();
   }

   public String getPendingEmailCode(UUID uuid) {
      PlayerManager.PendingEmailData data = this.getPendingEmailData(uuid);
      return data == null ? null : data.getCode();
   }

   public void removePendingEmail(UUID uuid) {
      this.pendingEmails.remove(uuid);
   }

   public void setRecoveryCode(UUID uuid, String code) {
      this.setPendingRecovery(uuid, this.playerEmails.get(uuid), code, System.currentTimeMillis(), 900000L, 5);
   }

   public String getRecoveryCode(UUID uuid) {
      PlayerManager.PendingRecoveryData data = this.getPendingRecovery(uuid);
      return data == null ? null : data.getCode();
   }

   public void removeRecoveryCode(UUID uuid) {
      this.pendingRecoveries.remove(uuid);
   }

   public void setPendingRecovery(UUID uuid, String email, String code, long timestamp, long expiryMillis, int maxAttempts) {
      this.pendingRecoveries.put(uuid, new PlayerManager.PendingRecoveryData(normalizeEmail(email), code, timestamp, expiryMillis, maxAttempts));
   }

   public PlayerManager.PendingRecoveryData getPendingRecovery(UUID uuid) {
      PlayerManager.PendingRecoveryData data = this.pendingRecoveries.get(uuid);
      if (data != null && data.isExpired()) {
         this.pendingRecoveries.remove(uuid);
         return null;
      } else {
         return data;
      }
   }

   public PlayerManager.PlayerSnapshot snapshot() {
      List<PlayerManager.PlayerRecord> records = new ArrayList<>();

      for (Entry<UUID, String> entry : this.registeredPlayers.entrySet()) {
         UUID uuid = entry.getKey();
         PlayerManager.PlayerData data = this.playerData.get(uuid);
         PlayerManager.PlayerData dataCopy = data == null ? new PlayerManager.PlayerData(System.currentTimeMillis()) : data.copy();
         records.add(
            new PlayerManager.PlayerRecord(uuid, entry.getValue(), dataCopy, this.playerEmails.get(uuid), this.emailVerified.getOrDefault(uuid, false))
         );
      }

      return new PlayerManager.PlayerSnapshot(records);
   }

   public static String normalizeEmail(String email) {
      return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
   }

   public static class PendingEmailData {
      private final String email;
      private final String code;
      private final long timestamp;
      private final long expiryMillis;
      private final int maxAttempts;
      private int attempts;

      public PendingEmailData(String email, String code, long timestamp) {
         this(email, code, timestamp, 900000L, 5);
      }

      public PendingEmailData(String email, String code, long timestamp, long expiryMillis, int maxAttempts) {
         this.email = Objects.requireNonNull(email, "email");
         this.code = Objects.requireNonNull(code, "code");
         this.timestamp = timestamp;
         this.expiryMillis = expiryMillis;
         this.maxAttempts = maxAttempts;
      }

      public String getEmail() {
         return this.email;
      }

      public String getCode() {
         return this.code;
      }

      public long getTimestamp() {
         return this.timestamp;
      }

      public boolean isExpired() {
         return System.currentTimeMillis() - this.timestamp > this.expiryMillis;
      }

      public synchronized boolean matches(String submittedCode) {
         if (!this.isExpired() && this.attempts < this.maxAttempts) {
            boolean matches = this.code.equalsIgnoreCase(submittedCode);
            if (!matches) {
               this.attempts++;
            }

            return matches;
         } else {
            return false;
         }
      }

      public synchronized boolean attemptsExceeded() {
         return this.attempts >= this.maxAttempts;
      }
   }

   public static class PendingRecoveryData {
      private final String email;
      private final String code;
      private final long timestamp;
      private final long expiryMillis;
      private final int maxAttempts;
      private int attempts;

      public PendingRecoveryData(String email, String code, long timestamp, long expiryMillis, int maxAttempts) {
         this.email = Objects.requireNonNull(email, "email");
         this.code = Objects.requireNonNull(code, "code");
         this.timestamp = timestamp;
         this.expiryMillis = expiryMillis;
         this.maxAttempts = maxAttempts;
      }

      public String getEmail() {
         return this.email;
      }

      public String getCode() {
         return this.code;
      }

      public long getTimestamp() {
         return this.timestamp;
      }

      public boolean isExpired() {
         return System.currentTimeMillis() - this.timestamp > this.expiryMillis;
      }

      public synchronized boolean matches(String submittedCode) {
         if (!this.isExpired() && this.attempts < this.maxAttempts) {
            boolean matches = this.code.equalsIgnoreCase(submittedCode);
            if (!matches) {
               this.attempts++;
            }

            return matches;
         } else {
            return false;
         }
      }

      public synchronized boolean attemptsExceeded() {
         return this.attempts >= this.maxAttempts;
      }
   }

   public static class PlayerData {
      private final long registrationDate;
      private volatile long lastLogin;
      private volatile int loginCount;
      private volatile String lastIP;

      public PlayerData(long registrationDate) {
         this(registrationDate, registrationDate, 0, null);
      }

      public PlayerData(long registrationDate, long lastLogin) {
         this(registrationDate, lastLogin, 0, null);
      }

      public PlayerData(long registrationDate, long lastLogin, int loginCount, String lastIP) {
         this.registrationDate = registrationDate;
         this.lastLogin = lastLogin;
         this.loginCount = loginCount;
         this.lastIP = lastIP;
      }

      public long getRegistrationDate() {
         return this.registrationDate;
      }

      public long getLastLogin() {
         return this.lastLogin;
      }

      public void setLastLogin(long lastLogin) {
         this.lastLogin = lastLogin;
      }

      public int getLoginCount() {
         return this.loginCount;
      }

      public synchronized void incrementLoginCount() {
         this.loginCount++;
      }

      public void setLoginCount(int loginCount) {
         this.loginCount = loginCount;
      }

      public String getLastIP() {
         return this.lastIP;
      }

      public void setLastIP(String lastIP) {
         this.lastIP = lastIP;
      }

      public PlayerManager.PlayerData copy() {
         return new PlayerManager.PlayerData(this.registrationDate, this.lastLogin, this.loginCount, this.lastIP);
      }
   }

   public record PlayerRecord(UUID uuid, String passwordHash, PlayerManager.PlayerData data, String email, boolean emailVerified) {
   }

   public record PlayerSnapshot(List<PlayerManager.PlayerRecord> records) {
   }
}

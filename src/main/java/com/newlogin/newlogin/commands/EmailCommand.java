package com.newlogin.newlogin.commands;

import com.newlogin.newlogin.NewLogin;
import com.newlogin.newlogin.PasswordHasher;
import com.newlogin.newlogin.PlayerManager;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class EmailCommand implements CommandExecutor, TabCompleter {
   private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,63}$", 2);
   private static final char[] TOKEN_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
   private static final SecureRandom RANDOM = new SecureRandom();
   private final NewLogin plugin;
   private final Map<UUID, Long> playerSendCooldowns = new ConcurrentHashMap<>();
   private final Map<String, Long> ipSendCooldowns = new ConcurrentHashMap<>();

   public EmailCommand(NewLogin plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(this.plugin.getConfigManager().getMessage("player-only"));
         return true;
      } else {
         if (args.length == 0) {
            this.showHelp(player);
            return true;
         }

         String sub = args[0].toLowerCase(Locale.ROOT);

         return switch (sub) {
            case "recover" -> this.handleRecoverPassword(player, args);
            case "confirm" -> this.handleConfirmEmail(player, args);
            case "set" -> this.requirePrivateEmailCommand(player) && this.handleSetEmail(player, args);
            case "remove" -> this.requirePrivateEmailCommand(player) && this.handleRemoveEmail(player);
            case "show" -> this.requirePrivateEmailCommand(player) && this.handleShowEmail(player);
            default -> {
               this.showHelp(player);
               yield true;
            }
         };
      }
   }

   private void showHelp(Player player) {
      player.sendMessage(this.plugin.getConfigManager().color("&e/email set <email> &7- sends a confirmation code"));
      player.sendMessage(this.plugin.getConfigManager().color("&e/email confirm <code> [new_password] [confirm_password] &7- confirms email or recovery"));
      player.sendMessage(this.plugin.getConfigManager().color("&e/email recover <email> &7- sends a recovery code"));
      player.sendMessage(this.plugin.getConfigManager().color("&e/email show &7- shows your email"));
      player.sendMessage(this.plugin.getConfigManager().color("&e/email remove &7- removes your email"));
   }

   private boolean requirePrivateEmailCommand(Player player) {
      UUID uuid = player.getUniqueId();
      if (!this.plugin.getPlayerManager().isRegistered(uuid)) {
         player.sendMessage(this.plugin.getConfigManager().getMessage("not-registered"));
         return false;
      } else if (!this.plugin.getLoginManager().isLoggedIn(uuid)) {
         player.sendMessage(this.plugin.getConfigManager().getMessage("must-login"));
         return false;
      } else {
         return true;
      }
   }

   private boolean handleSetEmail(Player player, String[] args) {
      if (args.length != 2) {
         player.sendMessage(this.plugin.getConfigManager().color("&cUsage: &f/email set <email>"));
         return true;
      }

      String email = PlayerManager.normalizeEmail(args[1]);
      if (!this.isValidEmail(email)) {
         player.sendMessage(this.plugin.getConfigManager().getMessage("invalid-email"));
         return true;
      }

      if (this.plugin.getPlayerManager().isEmailInUse(email, player.getUniqueId())) {
         player.sendMessage(this.plugin.getConfigManager().getMessage("email-already-used"));
         return true;
      }

      if (!this.ensureEmailReady(player)) {
         return true;
      }

      if (!this.consumeSendCooldown(player)) {
         return true;
      }

      String code = this.generateToken(8);
      this.plugin
         .getPlayerManager()
         .setPendingEmail(
            player.getUniqueId(),
            email,
            code,
            System.currentTimeMillis(),
            this.plugin.getConfigManager().getEmailConfirmationExpirySeconds() * 1000L,
            this.plugin.getConfigManager().getEmailMaxCodeAttempts()
         );
      player.sendMessage(this.plugin.getConfigManager().getMessage("email-sending"));
      this.plugin
         .getEmailManager()
         .sendConfirmationEmail(email, player.getName(), code)
         .whenComplete(
            (sent, throwable) -> Bukkit.getScheduler()
               .runTask(
                  this.plugin,
                  () -> {
                     Player online = Bukkit.getPlayer(player.getUniqueId());
                     if (online != null) {
                        if (throwable == null && Boolean.TRUE.equals(sent)) {
                           online.sendMessage(
                              this.plugin.getConfigManager().formatMessage("email-confirmation-sent", "email", this.plugin.getEmailManager().maskEmail(email))
                           );
                        } else {
                           this.plugin.getPlayerManager().removePendingEmail(player.getUniqueId());
                           online.sendMessage(this.plugin.getConfigManager().getMessage("email-send-failed"));
                        }
                     }
                  }
               )
         );
      return true;
   }

   private boolean handleRemoveEmail(Player player) {
      this.plugin.getPlayerManager().setPlayerEmail(player.getUniqueId(), null);
      this.plugin.getPlayerManager().removePendingEmail(player.getUniqueId());
      this.plugin.getPlayerManager().removeRecoveryCode(player.getUniqueId());
      this.plugin.getDataManager().savePlayerDataAsync(this.plugin.getPlayerManager());
      player.sendMessage(this.plugin.getConfigManager().getMessage("email-removed"));
      return true;
   }

   private boolean handleShowEmail(Player player) {
      String email = this.plugin.getPlayerManager().getPlayerEmail(player.getUniqueId());
      if (email == null) {
         player.sendMessage(this.plugin.getConfigManager().getMessage("no-email-set"));
         return true;
      } else {
         player.sendMessage(this.plugin.getConfigManager().formatMessage("your-email", "email", this.plugin.getEmailManager().maskEmail(email)));
         return true;
      }
   }

   private boolean handleRecoverPassword(Player player, String[] args) {
      UUID uuid = player.getUniqueId();
      if (!this.plugin.getPlayerManager().isRegistered(uuid)) {
         player.sendMessage(this.plugin.getConfigManager().getMessage("not-registered"));
         return true;
      }

      if (this.plugin.getLoginManager().isLoggedIn(uuid)) {
         player.sendMessage(this.plugin.getConfigManager().getMessage("email-recover-logged-in"));
         return true;
      }

      if (args.length != 2) {
         player.sendMessage(this.plugin.getConfigManager().color("&cUsage: &f/email recover <email>"));
         return true;
      }

      String submittedEmail = PlayerManager.normalizeEmail(args[1]);
      if (!this.isValidEmail(submittedEmail)) {
         player.sendMessage(this.plugin.getConfigManager().getMessage("invalid-email"));
         return true;
      }

      String registeredEmail = this.plugin.getPlayerManager().getPlayerEmail(uuid);
      if (registeredEmail == null) {
         player.sendMessage(this.plugin.getConfigManager().getMessage("no-email-set"));
         return true;
      }

      if (!this.plugin.getPlayerManager().isEmailVerified(uuid) || !registeredEmail.equalsIgnoreCase(submittedEmail)) {
         player.sendMessage(this.plugin.getConfigManager().getMessage("email-not-match"));
         return true;
      }

      if (!this.ensureEmailReady(player)) {
         return true;
      }

      if (!this.consumeSendCooldown(player)) {
         return true;
      }

      String code = this.generateToken(12);
      this.plugin
         .getPlayerManager()
         .setPendingRecovery(
            uuid,
            registeredEmail,
            code,
            System.currentTimeMillis(),
            this.plugin.getConfigManager().getEmailRecoveryExpirySeconds() * 1000L,
            this.plugin.getConfigManager().getEmailMaxCodeAttempts()
         );
      player.sendMessage(this.plugin.getConfigManager().getMessage("email-sending"));
      this.plugin
         .getEmailManager()
         .sendRecoveryEmail(registeredEmail, player.getName(), code)
         .whenComplete(
            (sent, throwable) -> Bukkit.getScheduler()
               .runTask(
                  this.plugin,
                  () -> {
                     Player online = Bukkit.getPlayer(uuid);
                     if (online != null) {
                        if (throwable == null && Boolean.TRUE.equals(sent)) {
                           online.sendMessage(
                              this.plugin
                                 .getConfigManager()
                                 .formatMessage("recovery-email-sent", "email", this.plugin.getEmailManager().maskEmail(registeredEmail))
                           );
                        } else {
                           this.plugin.getPlayerManager().removeRecoveryCode(uuid);
                           online.sendMessage(this.plugin.getConfigManager().getMessage("email-send-failed"));
                        }
                     }
                  }
               )
         );
      return true;
   }

   private boolean handleConfirmEmail(Player player, String[] args) {
      UUID uuid = player.getUniqueId();
      if (!this.plugin.getPlayerManager().isRegistered(uuid)) {
         player.sendMessage(this.plugin.getConfigManager().getMessage("not-registered"));
         return true;
      }

      if (args.length < 2) {
         player.sendMessage(this.plugin.getConfigManager().color("&cUsage: &f/email confirm <code> [new_password] [confirm_password]"));
         return true;
      }

      String code = args[1].trim().toUpperCase(Locale.ROOT);
      PlayerManager.PendingEmailData pendingEmail = this.plugin.getPlayerManager().getPendingEmailData(uuid);
      if (pendingEmail != null) {
         return this.confirmPendingEmail(player, pendingEmail, code);
      }

      PlayerManager.PendingRecoveryData recovery = this.plugin.getPlayerManager().getPendingRecovery(uuid);
      if (recovery != null) {
         return this.confirmRecovery(player, recovery, code, args);
      }

      player.sendMessage(this.plugin.getConfigManager().getMessage("invalid-code"));
      return true;
   }

   private boolean confirmPendingEmail(Player player, PlayerManager.PendingEmailData pendingEmail, String code) {
      UUID uuid = player.getUniqueId();
      if (!pendingEmail.matches(code)) {
         if (pendingEmail.attemptsExceeded()) {
            this.plugin.getPlayerManager().removePendingEmail(uuid);
            player.sendMessage(this.plugin.getConfigManager().getMessage("code-attempts-exceeded"));
         } else {
            player.sendMessage(this.plugin.getConfigManager().getMessage("invalid-code"));
         }

         return true;
      } else {
         this.plugin.getPlayerManager().setPlayerEmail(uuid, pendingEmail.getEmail());
         this.plugin.getPlayerManager().setEmailVerified(uuid, true);
         this.plugin.getPlayerManager().removePendingEmail(uuid);
         this.plugin.getDataManager().savePlayerDataAsync(this.plugin.getPlayerManager());
         player.sendMessage(
            this.plugin.getConfigManager().formatMessage("email-confirmed", "email", this.plugin.getEmailManager().maskEmail(pendingEmail.getEmail()))
         );
         return true;
      }
   }

   private boolean confirmRecovery(Player player, PlayerManager.PendingRecoveryData recovery, String code, String[] args) {
      UUID uuid = player.getUniqueId();
      if (args.length != 4) {
         player.sendMessage(this.plugin.getConfigManager().getMessage("recovery-confirm-usage"));
         return true;
      }

      if (!args[2].equals(args[3])) {
         player.sendMessage(this.plugin.getConfigManager().getMessage("passwords-not-match"));
         return true;
      }

      String validationError = this.plugin.getLoginManager().getPasswordValidationError(args[2]);
      if (validationError != null) {
         player.sendMessage(validationError);
         return true;
      }

      if (!recovery.matches(code)) {
         if (recovery.attemptsExceeded()) {
            this.plugin.getPlayerManager().removeRecoveryCode(uuid);
            player.sendMessage(this.plugin.getConfigManager().getMessage("code-attempts-exceeded"));
         } else {
            player.sendMessage(this.plugin.getConfigManager().getMessage("invalid-code"));
         }

         return true;
      } else {
         this.plugin.getPlayerManager().setHashedPassword(uuid, PasswordHasher.hash(args[2], this.plugin.getConfigManager().getPasswordIterations()));
         this.plugin.getPlayerManager().removeRecoveryCode(uuid);
         this.plugin.getLoginManager().setLoggedIn(uuid, false);
         this.plugin.getDataManager().savePlayerDataAsync(this.plugin.getPlayerManager());
         player.sendMessage(this.plugin.getConfigManager().getMessage("password-recovered"));
         if (this.plugin.getConfigManager().logPasswordChanges()) {
            this.plugin.getLogger().info(player.getName() + " reset their password using a recovery code.");
         }

         return true;
      }
   }

   private boolean ensureEmailReady(Player player) {
      if (this.plugin.getConfigManager().isEmailSystemEnabled() && this.plugin.getEmailManager().isInitialized()) {
         return true;
      }

      player.sendMessage(this.plugin.getConfigManager().getMessage("email-system-disabled"));
      return false;
   }

   private boolean consumeSendCooldown(Player player) {
      long now = System.currentTimeMillis();
      long playerRemaining = this.remaining(this.playerSendCooldowns.get(player.getUniqueId()), now);
      String ip = this.plugin.getLoginManager().getAddress(player);
      long ipRemaining = this.remaining(this.ipSendCooldowns.get(ip), now);
      long remaining = Math.max(playerRemaining, ipRemaining);
      if (remaining > 0L) {
         player.sendMessage(this.plugin.getConfigManager().formatMessage("command-cooldown", "time", String.valueOf(remaining)));
         return false;
      } else {
         this.playerSendCooldowns.put(player.getUniqueId(), now + this.plugin.getConfigManager().getEmailPlayerCooldownSeconds() * 1000L);
         this.ipSendCooldowns.put(ip, now + this.plugin.getConfigManager().getEmailIpCooldownSeconds() * 1000L);
         return true;
      }
   }

   private long remaining(Long until, long now) {
      return until != null && until > now ? Math.max(1L, (until - now) / 1000L) : 0L;
   }

   private boolean isValidEmail(String email) {
      return email != null && EMAIL_PATTERN.matcher(email).matches();
   }

   private String generateToken(int length) {
      StringBuilder builder = new StringBuilder(length);

      for (int i = 0; i < length; i++) {
         builder.append(TOKEN_ALPHABET[RANDOM.nextInt(TOKEN_ALPHABET.length)]);
      }

      return builder.toString();
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         List<String> values = new ArrayList<>(List.of("recover", "confirm"));
         if (sender instanceof Player player && this.plugin.getLoginManager().isLoggedIn(player.getUniqueId())) {
            values.add("set");
            values.add("remove");
            values.add("show");
         }

         return values;
      } else {
         return List.of();
      }
   }
}

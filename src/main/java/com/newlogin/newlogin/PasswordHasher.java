package com.newlogin.newlogin;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PasswordHasher {
   public static final String PREFIX = "$newlogin$v2$pbkdf2-sha256$";
   private static final int SALT_BYTES = 16;
   private static final int KEY_BITS = 256;
   private static final SecureRandom RANDOM = new SecureRandom();

   private PasswordHasher() {
   }

   public static String hash(String password, int iterations) {
      if (password == null) {
         throw new IllegalArgumentException("password cannot be null");
      }

      int safeIterations = Math.max(iterations, 100000);
      byte[] salt = new byte[16];
      RANDOM.nextBytes(salt);
      byte[] derived = derive(password, salt, safeIterations);
      return "$newlogin$v2$pbkdf2-sha256$"
         + safeIterations
         + "$"
         + Base64.getEncoder().encodeToString(salt)
         + "$"
         + Base64.getEncoder().encodeToString(derived);
   }

   public static PasswordHasher.VerificationResult verify(String password, String storedHash, int configuredIterations) {
      if (password == null || storedHash == null || storedHash.isBlank()) {
         return PasswordHasher.VerificationResult.invalid();
      } else if (storedHash.startsWith("$newlogin$v2$pbkdf2-sha256$")) {
         return verifyCurrent(password, storedHash, configuredIterations);
      } else {
         return storedHash.contains(":") ? verifyLegacySalted(password, storedHash) : verifyLegacyUnsalted(password, storedHash);
      }
   }

   public static boolean isCurrentFormat(String storedHash) {
      return storedHash != null && storedHash.startsWith("$newlogin$v2$pbkdf2-sha256$");
   }

   private static PasswordHasher.VerificationResult verifyCurrent(String password, String storedHash, int configuredIterations) {
      String[] parts = storedHash.split("\\$");
      if (parts.length != 7) {
         return PasswordHasher.VerificationResult.invalid();
      }

      try {
         int storedIterations = Integer.parseInt(parts[4]);
         byte[] salt = Base64.getDecoder().decode(parts[5]);
         byte[] expected = Base64.getDecoder().decode(parts[6]);
         byte[] actual = derive(password, salt, storedIterations);
         boolean valid = MessageDigest.isEqual(expected, actual);
         boolean needsRehash = valid && storedIterations < Math.max(configuredIterations, 100000);
         return new PasswordHasher.VerificationResult(valid, needsRehash);
      } catch (IllegalArgumentException ex) {
         return PasswordHasher.VerificationResult.invalid();
      }
   }

   private static PasswordHasher.VerificationResult verifyLegacySalted(String password, String storedHash) {
      String[] parts = storedHash.split(":", 2);
      if (parts.length != 2) {
         return PasswordHasher.VerificationResult.invalid();
      }

      String salt = parts[0];
      String expected = parts[1];
      String actual = sha256Hex(salt + password);
      boolean valid = MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
      return new PasswordHasher.VerificationResult(valid, valid);
   }

   private static PasswordHasher.VerificationResult verifyLegacyUnsalted(String password, String storedHash) {
      String actual = sha256Hex(password);
      boolean valid = MessageDigest.isEqual(storedHash.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
      return new PasswordHasher.VerificationResult(valid, valid);
   }

   private static byte[] derive(String password, byte[] salt, int iterations) {
      try {
         PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, 256);
         return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
      } catch (InvalidKeySpecException | NoSuchAlgorithmException ex) {
         throw new IllegalStateException("PBKDF2WithHmacSHA256 is unavailable", ex);
      }
   }

   public static String legacySaltedHash(String password, String salt) {
      return salt + ":" + sha256Hex(salt + password);
   }

   public static String legacyUnsaltedHash(String password) {
      return sha256Hex(password);
   }

   private static String sha256Hex(String value) {
      try {
         MessageDigest digest = MessageDigest.getInstance("SHA-256");
         byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
         StringBuilder builder = new StringBuilder(hash.length * 2);

         for (byte b : hash) {
            builder.append(String.format("%02x", b));
         }

         return builder.toString();
      } catch (GeneralSecurityException ex) {
         throw new IllegalStateException("SHA-256 is unavailable", ex);
      }
   }

   public record VerificationResult(boolean valid, boolean needsRehash) {
      public static PasswordHasher.VerificationResult invalid() {
         return new PasswordHasher.VerificationResult(false, false);
      }
   }
}

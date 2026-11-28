package com.newlogin.newlogin;

import com.newlogin.newlogin.config.ConfigManager;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import javax.net.ssl.SSLSocketFactory;

public class EmailManager {
   private final NewLogin plugin;
   private final ExecutorService executor;
   private volatile boolean initialized;

   public EmailManager(NewLogin plugin) {
      this.plugin = plugin;
      AtomicInteger threadId = new AtomicInteger();
      ThreadFactory factory = runnable -> {
         Thread thread = new Thread(runnable, "NewLogin-SMTP-" + threadId.incrementAndGet());
         thread.setDaemon(true);
         return thread;
      };
      this.executor = Executors.newFixedThreadPool(2, factory);
      this.reload();
   }

   public void reload() {
      ConfigManager config = this.plugin.getConfigManager();
      if (!config.isEmailSystemEnabled()) {
         this.initialized = false;
      } else {
         boolean valid = !config.getSmtpHost().isBlank() && config.getSmtpPort() >= 1 && config.getSmtpPort() <= 65535 && !config.getEmailFrom().isBlank();
         this.initialized = valid;
         if (!valid) {
            this.plugin.getLogger().warning("Email system is enabled, but SMTP/from is incomplete.");
         }
      }
   }

   public boolean isInitialized() {
      return this.initialized;
   }

   public CompletableFuture<Boolean> sendConfirmationEmail(String to, String playerName, String code) {
      String body = this.buildConfirmationEmailBody(playerName, code);
      return this.sendEmailAsync(to, this.plugin.getConfigManager().getEmailSubjectConfirmation(), body);
   }

   public CompletableFuture<Boolean> sendRecoveryEmail(String to, String playerName, String code) {
      String body = this.buildRecoveryEmailBody(playerName, code);
      return this.sendEmailAsync(to, this.plugin.getConfigManager().getEmailSubjectRecovery(), body);
   }

   public CompletableFuture<Boolean> sendEmailAsync(String to, String subject, String htmlBody) {
      return !this.initialized ? CompletableFuture.completedFuture(false) : CompletableFuture.supplyAsync(() -> {
         try {
            this.sendEmail(to, subject, htmlBody);
            if (this.plugin.getConfigManager().isDebugEnabled()) {
               this.plugin.getLogger().info("Email sent to " + this.maskEmail(to));
            }

            return true;
         } catch (Exception ex) {
            this.plugin.getLogger().warning("Failed to send email to " + this.maskEmail(to) + ": " + ex.getMessage());
            return false;
         }
      }, this.executor);
   }

   private void sendEmail(String to, String subject, String htmlBody) throws IOException {
      ConfigManager config = this.plugin.getConfigManager();
      String host = config.getSmtpHost();
      int port = config.getSmtpPort();
      boolean tls = config.isSmtpTlsEnabled();
      boolean implicitTls = tls && port == 465;
      SSLSocketFactory sslSocketFactory = (SSLSocketFactory)SSLSocketFactory.getDefault();
      Socket socket = new Socket();
      socket.connect(new InetSocketAddress(host, port), config.getSmtpConnectionTimeoutMillis());
      socket.setSoTimeout(config.getSmtpReadTimeoutMillis());
      if (implicitTls) {
         socket = sslSocketFactory.createSocket(socket, host, port, true);
      }

      EmailManager.SmtpConnection smtp = new EmailManager.SmtpConnection(socket);

      try {
         smtp.expect(220);
         smtp.command("EHLO localhost", 250);
         if (tls && !implicitTls) {
            smtp.command("STARTTLS", 220);
            Socket tlsSocket = sslSocketFactory.createSocket(socket, host, port, true);
            tlsSocket.setSoTimeout(config.getSmtpReadTimeoutMillis());
            smtp = new EmailManager.SmtpConnection(tlsSocket);
            smtp.command("EHLO localhost", 250);
         }

         this.authenticateIfNeeded(smtp, config);
         smtp.command("MAIL FROM:<" + this.extractAddress(config.getEmailFrom()) + ">", 250);
         smtp.command("RCPT TO:<" + this.extractAddress(to) + ">", 250, 251);
         smtp.command("DATA", 354);
         smtp.writeData(this.buildMessage(config.getEmailFrom(), to, subject, htmlBody));
         smtp.expect(250);
         smtp.command("QUIT", 221);
      } finally {
         smtp.close();
      }
   }

   private void authenticateIfNeeded(EmailManager.SmtpConnection smtp, ConfigManager config) throws IOException {
      String username = config.getSmtpUsername();
      if (username != null && !username.isBlank()) {
         smtp.command("AUTH LOGIN", 334);
         smtp.command(Base64.getEncoder().encodeToString(username.getBytes(StandardCharsets.UTF_8)), 334);
         smtp.command(Base64.getEncoder().encodeToString(config.getSmtpPassword().getBytes(StandardCharsets.UTF_8)), 235);
      }
   }

   private String buildMessage(String from, String to, String subject, String htmlBody) {
      StringBuilder builder = new StringBuilder();
      builder.append("From: ").append(this.formatAddress(from)).append("\r\n");
      builder.append("To: ").append(this.formatAddress(to)).append("\r\n");
      builder.append("Subject: ").append(this.encodeHeader(subject)).append("\r\n");
      builder.append("Date: ").append(DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now())).append("\r\n");
      builder.append("MIME-Version: 1.0\r\n");
      builder.append("Content-Type: text/html; charset=UTF-8\r\n");
      builder.append("Content-Transfer-Encoding: 8bit\r\n");
      builder.append("\r\n");
      builder.append(htmlBody);
      return builder.toString();
   }

   private String buildConfirmationEmailBody(String playerName, String code) {
      return "<html><body>\n<h2>Email confirmation</h2>\n<p>Hello, %s.</p>\n<p>Use the code below on the server to confirm your email:</p>\n<h1 style=\"letter-spacing:2px;\">%s</h1>\n<p>If you did not request this, please ignore this email.</p>\n</body></html>\n"
         .formatted(this.escapeHtml(playerName), this.escapeHtml(code));
   }

   private String buildRecoveryEmailBody(String playerName, String code) {
      return "<html><body>\n<h2>Password recovery</h2>\n<p>Hello, %s.</p>\n<p>Use this code on the server to set a new password:</p>\n<h1 style=\"letter-spacing:2px;\">%s</h1>\n<p>The code expires in a few minutes. If you did not request this, please ignore this email.</p>\n</body></html>\n"
         .formatted(this.escapeHtml(playerName), this.escapeHtml(code));
   }

   public String maskEmail(String email) {
      if (email != null && email.contains("@")) {
         int at = email.indexOf(64);
         String local = email.substring(0, at);
         String domain = email.substring(at);
         return local.length() <= 2 ? local.charAt(0) + "***" + domain : local.charAt(0) + "***" + local.charAt(local.length() - 1) + domain;
      } else {
         return "***";
      }
   }

   private String extractAddress(String address) {
      String trimmed = address.trim();
      int start = trimmed.indexOf(60);
      int end = trimmed.indexOf(62);
      return start >= 0 && end > start ? trimmed.substring(start + 1, end).trim() : trimmed;
   }

   private String formatAddress(String address) {
      String extracted = this.extractAddress(address);
      return "<" + extracted.replace("\r", "").replace("\n", "") + ">";
   }

   private String encodeHeader(String value) {
      String safe = value == null ? "" : value.replace("\r", "").replace("\n", "");
      boolean ascii = safe.chars().allMatch(ch -> ch >= 32 && ch <= 126);
      return ascii ? safe : "=?UTF-8?B?" + Base64.getEncoder().encodeToString(safe.getBytes(StandardCharsets.UTF_8)) + "?=";
   }

   private String escapeHtml(String value) {
      return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
   }

   public void shutdown() {
      this.executor.shutdownNow();
   }

   private static final class SmtpConnection {
      private final Socket socket;
      private final BufferedReader reader;
      private final BufferedWriter writer;

      private SmtpConnection(Socket socket) throws IOException {
         this.socket = socket;
         this.reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
         this.writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
      }

      void command(String command, int... expectedCodes) throws IOException {
         this.writer.write(command);
         this.writer.write("\r\n");
         this.writer.flush();
         this.expect(expectedCodes);
      }

      void writeData(String message) throws IOException {
         for (String line : message.replace("\r\n", "\n").replace("\r", "\n").split("\n", -1)) {
            if (line.startsWith(".")) {
               this.writer.write(46);
            }

            this.writer.write(line);
            this.writer.write("\r\n");
         }

         this.writer.write(".\r\n");
         this.writer.flush();
      }

      void expect(int... expectedCodes) throws IOException {
         EmailManager.SmtpResponse response = this.readResponse();

         for (int expected : expectedCodes) {
            if (response.code == expected) {
               return;
            }
         }

         throw new IOException("SMTP returned " + response.code + " instead of " + Arrays.toString(expectedCodes) + ": " + response.message);
      }

      private EmailManager.SmtpResponse readResponse() throws IOException {
         StringBuilder message = new StringBuilder();
         int code = -1;

         String line;
         do {
            line = this.reader.readLine();
            if (line == null) {
               throw new IOException("SMTP connection closed by the server.");
            }

            if (line.length() >= 3) {
               try {
                  code = Integer.parseInt(line.substring(0, 3));
               } catch (NumberFormatException ignored) {
                  code = -1;
               }
            }

            message.append(line).append('\n');
         } while (line.length() >= 4 && line.charAt(3) == '-');

         return new EmailManager.SmtpResponse(code, message.toString().trim());
      }

      void close() {
         try {
            this.socket.close();
         } catch (IOException var2) {
         }
      }
   }

   private record SmtpResponse(int code, String message) {
   }
}

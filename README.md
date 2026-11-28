# NewLogin 4.0.2 (decompiled source)

Java source recovered from the compiled `NewLogin-4.0.2.jar` Minecraft server plugin.

## How this source was obtained

The original artifact was extracted and then decompiled with **Vineflower 1.12.0** running on a Temurin JRE 21. The result was reorganised into a standard Maven project layout. No source code was available from the original build; everything under `src/main/java` is reconstructed from bytecode.

Please note:

- Comments from the original source are not present in bytecode and cannot be recovered.
- A few implementation details (synthetic methods, compiler-generated helpers) may differ from the original source, although the decompilation completed without errors and all 26 classes from the JAR are represented.
- Use this code in accordance with the licensing terms of the original plugin.

## Project information

| Field | Value |
| --- | --- |
| Artifact | `com.newlogin:newlogin:4.0.2` |
| Plugin name | NewLogin |
| Main class | `com.newlogin.newlogin.NewLogin` |
| API version | 1.21 (Paper) |
| Original build JDK | 25, targeting Java 21 release |
| Decompiler | Vineflower 1.12.0 |

## Features (as implemented in the code)

- Player registration and login with PBKDF2-HMAC-SHA256 password hashing (`$newlogin$v2$pbkdf2-sha256$` format), plus verification of two legacy hash formats.
- Login timeout, IP and per-player lockout, optional invisibility/blindness while unauthenticated, and spawn/location restoration.
- Email confirmation and password recovery over SMTP, with optional STARTTLS.
- Administrative commands for reload, info, list, stats, force login/logout, spawn and backup.

## Building

Requirements: **JDK 21** and **Maven 3.9+**. The Paper API dependency is declared in `pom.xml` and is resolved from the PaperMC Maven repository.

```bash
mvn clean package
```

The built plugin jar will be written to `target/NewLogin-4.0.2.jar`.

## Layout

```
pom.xml                     Maven project descriptor recovered from the JAR
src/main/java/...           Decompiled Java sources (17 files, 26 types)
src/main/resources/...      plugin.yml and config.yml from the original JAR
```

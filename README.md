# NewLogin 4.1.0 (decompiled source)

[![Build](https://github.com/gnustella-lab/NewLogin/actions/workflows/build.yml/badge.svg)](https://github.com/gnustella-lab/NewLogin/actions/workflows/build.yml)

Java source recovered from the compiled `NewLogin-4.0.2.jar` Minecraft server plugin and released as **4.1.0**, modernized for Paper 26.3 / Java 25 and built automatically with GitHub Actions.

## How this source was obtained

The original artifact was extracted and then decompiled with **Vineflower 1.12.0** running on a Temurin JRE 21. The result was reorganised into a standard Maven project layout. No source code was available from the original build; everything under `src/main/java` is reconstructed from bytecode.

Please note:

- Comments from the original source are not present in bytecode and cannot be recovered.
- A few implementation details (synthetic methods, compiler-generated helpers) may differ from the original source, although the decompilation completed without errors and all 26 classes from the JAR are represented.
- Use this code in accordance with the licensing terms of the original plugin.

## Project information

| Field | Value |
| --- | --- |
| Artifact | `com.newlogin:newlogin:4.1.0` |
| Plugin name | NewLogin |
| Main class | `com.newlogin.newlogin.NewLogin` |
| API version | 26.3 (Paper) |
| Original target | Java 21 (original 4.0.2 artifact) |
| Current target | Java 25, Paper API `26.3.build.263-stable` |
| Decompiler | Vineflower 1.12.0 |

## Features (as implemented in the code)

- Player registration and login with PBKDF2-HMAC-SHA256 password hashing (`$newlogin$v2$pbkdf2-sha256$` format), plus verification of two legacy hash formats.
- Login timeout, IP and per-player lockout, optional invisibility/blindness while unauthenticated, and spawn/location restoration.
- Email confirmation and password recovery over SMTP, with optional STARTTLS.
- Administrative commands for reload, info, list, stats, force login/logout, spawn and backup.

## Building

Requirements: **JDK 25** and **Maven 3.9+**. The Paper API dependency is declared in `pom.xml` and is resolved from the PaperMC Maven repository.

```bash
mvn clean package
```

The built plugin jar will be written to `target/NewLogin-4.1.0.jar`.

The same command runs in CI on every push and pull request via `.github/workflows/build.yml` (Temurin JDK 25 on `ubuntu-latest`); the resulting jar is uploaded as a workflow artifact.

## Layout

```
pom.xml                     Maven project descriptor recovered from the JAR
src/main/java/...           Decompiled Java sources (17 files, 26 types)
src/main/resources/...      plugin.yml and config.yml from the original JAR
```

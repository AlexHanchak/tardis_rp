# Telegram Portfolio & Cheatsheet Bot (`tardis_rp`)

<p align="center">
  <img src="https://img.shields.io/badge/Java-23-orange.svg" alt="Java 23">
  <img src="https://img.shields.io/badge/Spring_Boot-3.4.3-brightgreen.svg" alt="Spring Boot 3.4.3">
  <img src="https://img.shields.io/badge/Telegram_Bot_API-6.9.7.1-blue.svg" alt="Telegram Bot API">
  <img src="https://img.shields.io/badge/License-MIT-lightgrey.svg" alt="License">
</p>

A Telegram bot built with Java 23 and Spring Boot 3.4.3 that acts as a developer card, a quick cheatsheet for web development and cybersecurity tools, and a message forwarder to the owner.

## Features

- **Interactive Inline Menus**: Navigate sections with `/start`, `Back`, and `Main Menu` buttons.
- **Portfolio & Contact Info**: Displays developer overview, contact details, and portfolio link (`https://hanchak-tech.netlify.app`).
- **Topic Catalog & Snippets**:
  - **Web Development**: Java, Python, JavaScript, PHP.
  - **Cybersecurity**: Nmap, Wireshark, Wi-Fi, Aircrack-ng, Metasploit, Burp Suite, sqlmap, John the Ripper, Hashcat, Hydra, Gobuster, Netcat, OWASP ZAP, Nikto, Maltego, theHarvester.
- **Direct Message Forwarding**: Non-command text messages sent to the bot are forwarded to the configured admin chat ID with sender details.

## Tech Stack

- **Java 23**
- **Spring Boot 3.4.3** (Starter, Actuator)
- **TelegramBots Spring Boot Starter 6.9.7.1**
- **Lombok** & **SLF4J / Logback**
- **Maven** (`./mvnw`)

## Project Structure

```text
src/main/java/com/tardis_han/RP_public/
├── RpPublicApplication.java
└── bot/
    ├── BotConfig.java
    ├── CallbackHandler.java
    ├── MessageHandler.java
    ├── MyTelegramBot.java
    └── service/
        ├── BotService.java
        ├── ExampleCatalogService.java
        ├── MenuService.java
        └── MessageService.java
```
## Configuration & Run
Environment Variables
Set the required variables before starting the application:

- export TELEGRAM_BOT_TOKEN="your_bot_token_from_botfather"
- export TELEGRAM_BOT_USERNAME="YourBotUsername"
- export TELEGRAM_ADMIN_CHAT_ID="your_telegram_chat_id" # optional

## Build and Start
Run tests:
- ./mvnw clean test

# Start the bot:
- ./mvnw spring-boot:run

# License
MIT License. See LICENSE for details.
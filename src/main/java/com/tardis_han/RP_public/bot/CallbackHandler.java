package com.tardis_han.RP_public.bot;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.bots.AbsSender;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import com.tardis_han.RP_public.bot.service.ExampleCatalogService;
import com.tardis_han.RP_public.bot.service.MenuService;
import com.tardis_han.RP_public.bot.service.MessageService;

@Service
public class CallbackHandler {

    private static final Logger logger = LoggerFactory.getLogger(CallbackHandler.class);

    // Web-Bereiche für die Rücknavigation über den "Back"-Button
    private static final Set<String> WEB_TOPICS = Set.of("java", "python", "javascript", "php");

    private final MessageService messageService;
    private final MenuService menuService;
    private final ExampleCatalogService catalogService;
    private final AbsSender sender;

    public CallbackHandler(
            MessageService messageService,
            MenuService menuService,
            ExampleCatalogService catalogService,
            @Lazy AbsSender sender
    ) {
        this.messageService = messageService;
        this.menuService = menuService;
        this.catalogService = catalogService;
        this.sender = sender;
    }

    public void processCallback(Update update) {
        if (update == null || !update.hasCallbackQuery() || update.getCallbackQuery().getMessage() == null) {
            logger.warn("Ungültiges Callback-Update erhalten");
            return;
        }

        String callbackData = update.getCallbackQuery().getData();
        long chatId = update.getCallbackQuery().getMessage().getChatId();

        logger.debug("Verarbeite Callback '{}' für chatId={}", callbackData, chatId);

        switch (callbackData) {
            case "about_me" -> sendMessageWithBack(
                    chatId,
                    "I am a developer working with Java, Python, JavaScript/React, and C, with practical experience in web development and cybersecurity.",
                    "main_menu"
            );

            case "contact" -> sendMessageWithBack(
                    chatId,
                    "You can contact me on Telegram: @Lex_TARDIS or email: ohanchak@gmail.com\nPortfolio: https://hanchak-tech.netlify.app",
                    "main_menu"
            );

            case "web_and_security" -> sendWebAndSecurityMenu(chatId);
            case "web" -> sendSubMenu(chatId, "Select a language:", "java", "python", "javascript", "php");
            case "security" -> sendSubMenu(
                    chatId,
                    "Choose a topic:",
                    "wifi", "wireshark", "aircrack-ng", "nmap", "metasploit", "burp_suite",
                    "sqlmap", "john_the_ripper", "hashcat", "hydra", "gobuster", "netcat",
                    "owasp_zap", "nikto", "maltego", "the_harvester"
            );
            case "main_menu" -> menuService.sendStartMenu(chatId);

            default -> {
                if (callbackData.contains("_detail_")) {
                    handleDetailCallback(chatId, callbackData);
                } else if (catalogService.hasTopic(callbackData)) {
                    sendTopicMenu(chatId, callbackData);
                } else {
                    messageService.sendMessage(chatId, "Unknown command: " + callbackData);
                    logger.warn("Unbekannter Callback-Befehl: {}", callbackData);
                }
            }
        }
    }

    private void handleDetailCallback(long chatId, String callbackData) {
        String[] parts = callbackData.split("_detail_", 2);
        if (parts.length != 2) {
            messageService.sendMessage(chatId, "Invalid callback format.");
            logger.warn("Ungültiges Callback-Format: {}", callbackData);
            return;
        }

        String topic = parts[0];
        try {
            int index = Integer.parseInt(parts[1]);
            sendExampleDetail(chatId, topic, index);
        } catch (NumberFormatException e) {
            messageService.sendMessage(chatId, "Invalid example index.");
            logger.warn("Ungültiger Beispiel-Index im Callback: {}", callbackData);
        }
    }

    private void sendTopicMenu(long chatId, String topic) {
        String description = catalogService.getDescription(topic);
        List<String> titles = catalogService.getExampleTitles(topic);

        List<List<InlineKeyboardButton>> buttons = new ArrayList<>();
        for (int index = 0; index < titles.size(); index++) {
            buttons.add(List.of(menuService.createButton(titles.get(index), topic + "_detail_" + index)));
        }

        String backCallback = WEB_TOPICS.contains(topic) ? "web" : "security";
        buttons.add(List.of(
                menuService.createButton("🔙 Back", backCallback),
                menuService.createButton("🏠 Main Menu", "main_menu")
        ));

        SendMessage message = SendMessage.builder()
                .chatId(String.valueOf(chatId))
                .text(description)
                .replyMarkup(new InlineKeyboardMarkup(buttons))
                .build();

        send(message);
    }

    private void sendExampleDetail(long chatId, String topic, int index) {
        if (!catalogService.hasTopic(topic)) {
            messageService.sendMessage(chatId, "Topic not found.");
            logger.warn("Unbekanntes Thema bei Beispielabfrage: {}", topic);
            return;
        }

        Optional<ExampleCatalogService.ExampleItem> exampleOpt = catalogService.getExample(topic, index);
        if (exampleOpt.isEmpty()) {
            messageService.sendMessage(chatId, "Example not found.");
            logger.warn("Beispiel-Index außerhalb des Bereichs: topic={}, index={}", topic, index);
            return;
        }

        ExampleCatalogService.ExampleItem item = exampleOpt.get();
        SendMessage message = SendMessage.builder()
                .chatId(String.valueOf(chatId))
                .text("*" + item.title() + "*\n```\n" + item.code() + "\n```")
                .parseMode("Markdown")
                .replyMarkup(new InlineKeyboardMarkup(List.of(
                        List.of(
                                menuService.createButton("🔙 Back", topic),
                                menuService.createButton("🏠 Main Menu", "main_menu")
                        )
                )))
                .build();

        send(message);
    }

    private void sendWebAndSecurityMenu(long chatId) {
        SendMessage message = SendMessage.builder()
                .chatId(String.valueOf(chatId))
                .text("Choose a section:")
                .replyMarkup(new InlineKeyboardMarkup(List.of(
                        List.of(menuService.createButton("Web development", "web")),
                        List.of(menuService.createButton("Cybersecurity", "security")),
                        List.of(menuService.createButton("🏠 Main Menu", "main_menu"))
                )))
                .build();

        send(message);
    }

    private void sendSubMenu(long chatId, String text, String... options) {
        List<List<InlineKeyboardButton>> buttons = new ArrayList<>();
        List<InlineKeyboardButton> row = new ArrayList<>();
        for (String option : options) {
            row.add(menuService.createButton(option.replace("_", " "), option));
            if (row.size() == 2) {
                buttons.add(row);
                row = new ArrayList<>();
            }
        }
        if (!row.isEmpty()) {
            buttons.add(row);
        }

        buttons.add(List.of(menuService.createButton("🔙 Back", "web_and_security")));

        SendMessage message = SendMessage.builder()
                .chatId(String.valueOf(chatId))
                .text(text)
                .replyMarkup(new InlineKeyboardMarkup(buttons))
                .build();

        send(message);
    }

    private void sendMessageWithBack(long chatId, String text, String backCallback) {
        SendMessage message = SendMessage.builder()
                .chatId(String.valueOf(chatId))
                .text(text)
                .replyMarkup(new InlineKeyboardMarkup(List.of(
                        List.of(menuService.createButton("🔙 Back", backCallback))
                )))
                .build();

        send(message);
    }

    private void send(SendMessage message) {
        if (sender == null) {
            logger.error("AbsSender ist null, Callback-Antwort für chatId={} konnte nicht gesendet werden", message.getChatId());
            return;
        }
        try {
            sender.execute(message);
        } catch (TelegramApiException e) {
            logger.error("Fehler beim Senden der Callback-Nachricht an chatId={}: {}", message.getChatId(), e.getMessage(), e);
        }
    }
}
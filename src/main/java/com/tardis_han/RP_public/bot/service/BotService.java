package com.tardis_han.RP_public.bot.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.bots.AbsSender;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

@Service
public class BotService {

    private static final Logger logger = LoggerFactory.getLogger(BotService.class);

    private final AbsSender sender;
    private final Long adminChatId;

    // Optionaler Admin-Chat-ID erlaubt den Betrieb auch ohne gesetzte Variable
    public BotService(
            @Lazy AbsSender sender,
            @Value("${telegram.admin.chat-id:}") String adminChatIdRaw
    ) {
        this.sender = sender;
        this.adminChatId = parseAdminChatId(adminChatIdRaw);
    }

    public void forwardUserMessageToAdmin(Message message) {
        if (message == null || !message.hasText()) {
            logger.warn("Leere oder nicht-textuelle Nachricht kann nicht weitergeleitet werden");
            return;
        }

        long userChatId = message.getChatId();
        String text = message.getText().trim();
        User from = message.getFrom();

        String senderInfo = formatSenderInfo(from, userChatId);
        logger.info("Nachricht von Benutzer erhalten ({}): {}", senderInfo, text);

        if (adminChatId == null) {
            logger.warn("telegram.admin.chat-id ist nicht gesetzt; Nachricht von {} wird nur geloggt", senderInfo);
            sendToUser(userChatId, "Message received. Use /start to open the menu.");
            return;
        }

        // Leitet die Anfrage inklusive Absenderdaten an den Admin-Chat weiter
        String adminNotification = """
                📩 Neue Nachricht über den Bot
                Von: %s
                Chat-ID: %d

                %s
                """.formatted(senderInfo, userChatId, text).trim();

        sendText(adminChatId, adminNotification);
        sendToUser(userChatId, "Your message has been sent. I will reply directly when possible. Use /start for the menu.");
    }

    public void sendToUser(long chatId, String text) {
        sendText(chatId, text);
    }

    private void sendText(long chatId, String text) {
        if (sender == null) {
            logger.error("AbsSender ist null, Nachricht an chatId={} konnte nicht gesendet werden", chatId);
            return;
        }

        SendMessage out = SendMessage.builder()
                .chatId(String.valueOf(chatId))
                .text(text)
                .build();

        try {
            sender.execute(out);
        } catch (TelegramApiException e) {
            logger.error("Fehler beim Senden der Nachricht an chatId={}: {}", chatId, e.getMessage(), e);
        }
    }

    private String formatSenderInfo(User from, long fallbackChatId) {
        if (from == null) {
            return "ID " + fallbackChatId;
        }

        StringBuilder sb = new StringBuilder();
        if (from.getFirstName() != null && !from.getFirstName().isBlank()) {
            sb.append(from.getFirstName());
        }
        if (from.getLastName() != null && !from.getLastName().isBlank()) {
            if (!sb.isEmpty()) {
                sb.append(" ");
            }
            sb.append(from.getLastName());
        }
        if (from.getUserName() != null && !from.getUserName().isBlank()) {
            if (!sb.isEmpty()) {
                sb.append(" ");
            }
            sb.append("(@").append(from.getUserName()).append(")");
        }
        if (sb.isEmpty()) {
            sb.append("User");
        }
        sb.append(" [id=").append(from.getId()).append("]");
        return sb.toString();
    }

    private Long parseAdminChatId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            logger.warn("Ungültige telegram.admin.chat-id '{}', Weiterleitung deaktiviert", raw);
            return null;
        }
    }
}
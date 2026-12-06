package com.tardis_han.RP_public.bot.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.bots.AbsSender;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

@Service
public class MessageService {

    private static final Logger logger = LoggerFactory.getLogger(MessageService.class);

    // Verzögerte Injektion verhindert Zirkelabhängigkeiten beim Starten des Kontexts
    private final AbsSender sender;

    public MessageService(@Lazy AbsSender sender) {
        this.sender = sender;
    }

    public void sendMessage(long chatId, String text) {
        if (sender == null) {
            logger.error("AbsSender ist null, Nachricht an chatId={} konnte nicht gesendet werden", chatId);
            return;
        }

        // Sendet Klartext-Nachrichten direkt ohne ParseMode-Konflikte
        SendMessage message = SendMessage.builder()
                .chatId(String.valueOf(chatId))
                .text(text)
                .build();

        try {
            sender.execute(message);
        } catch (TelegramApiException e) {
            logger.error("Fehler beim Senden der Nachricht an chatId={}: {}", chatId, e.getMessage(), e);
        }
    }
}
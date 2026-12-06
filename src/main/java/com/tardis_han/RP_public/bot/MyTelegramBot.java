package com.tardis_han.RP_public.bot;

import com.tardis_han.RP_public.bot.service.BotService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

@Component
public class MyTelegramBot extends TelegramLongPollingBot {

    private static final Logger logger = LoggerFactory.getLogger(MyTelegramBot.class);

    private final String botUsername;
    private final MessageHandler messageHandler;
    private final CallbackHandler callbackHandler;
    private final BotService botService;

    public MyTelegramBot(
            @Value("${telegram.bot.token}") String botToken,
            @Value("${telegram.bot.username}") String botUsername,
            @Lazy MessageHandler messageHandler,
            @Lazy CallbackHandler callbackHandler,
            @Lazy BotService botService
    ) {
        super(botToken);
        this.botUsername = botUsername;
        this.messageHandler = messageHandler;
        this.callbackHandler = callbackHandler;
        this.botService = botService;
    }

    @Override
    public String getBotUsername() {
        return botUsername;
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (update == null) {
            logger.warn("Leeres Update-Objekt erhalten");
            return;
        }

        // Textnachrichten an MessageHandler und Callback-Klicks an CallbackHandler weiterleiten
        if (update.hasMessage() && update.getMessage().hasText()) {
            messageHandler.processMessage(update);
        } else if (update.hasCallbackQuery()) {
            logger.debug("Callback-Abfrage erhalten: {}", update.getCallbackQuery().getData());
            if (botService.handleCallbackQuery(update.getCallbackQuery())) {
                return;
            }
            callbackHandler.processCallback(update);
        }
    }

    public void sendMessage(SendMessage message) {
        if (message == null) {
            logger.warn("Versuch, eine null-Nachricht zu senden");
            return;
        }
        try {
            execute(message);
        } catch (TelegramApiException e) {
            logger.error("Fehler beim Senden der Nachricht an chatId={}: {}", message.getChatId(), e.getMessage(), e);
        }
    }
}
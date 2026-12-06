package com.tardis_han.RP_public.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

@Configuration
public class BotConfig {

    private static final Logger logger = LoggerFactory.getLogger(BotConfig.class);

    // Registriert den Long-Polling-Bot zentral über die TelegramBotsApi
    @Bean
    public TelegramBotsApi telegramBotsApi(MyTelegramBot bot) {
        try {
            TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);
            botsApi.registerBot(bot);
            logger.info("Telegram-Bot '{}' erfolgreich registriert", bot.getBotUsername());
            return botsApi;
        } catch (TelegramApiException e) {
            logger.error("Fehler bei der Registrierung des Telegram-Bots: {}", e.getMessage(), e);
            throw new IllegalStateException("TelegramBotsApi-Registrierung fehlgeschlagen", e);
        }
    }
}
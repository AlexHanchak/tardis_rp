package com.tardis_han.RP_public.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.objects.Update;

import com.tardis_han.RP_public.bot.service.BotService;
import com.tardis_han.RP_public.bot.service.MenuService;

@Service
public class MessageHandler {

    private static final Logger logger = LoggerFactory.getLogger(MessageHandler.class);

    private final MenuService menuService;
    private final BotService botService;

    public MessageHandler(@Lazy MenuService menuService, BotService botService) {
        this.menuService = menuService;
        this.botService = botService;
    }

    public void processMessage(Update update) {
        if (update == null || !update.hasMessage() || !update.getMessage().hasText()) {
            logger.warn("Ungültiges Update ohne Textnachricht erhalten");
            return;
        }

        var message = update.getMessage();
        long chatId = message.getChatId();
        String messageText = message.getText().trim();

        // Startbefehl öffnet das Hauptmenü, andere Texte werden zur Weiterleitung übergeben
        if ("/start".equals(messageText)) {
            menuService.sendStartMenu(chatId);
        } else {
            botService.forwardUserMessageToAdmin(message);
        }
    }
}
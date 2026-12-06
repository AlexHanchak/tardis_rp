package com.tardis_han.RP_public.bot.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.bots.AbsSender;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

@Service
public class MenuService {

    private static final Logger logger = LoggerFactory.getLogger(MenuService.class);
    private static final String PORTFOLIO_URL = "https://hanchak-tech.netlify.app";

    private final AbsSender sender;

    public MenuService(@Lazy AbsSender sender) {
        this.sender = sender;
    }

    public void sendStartMenu(long chatId) {
        if (sender == null) {
            logger.error("AbsSender ist null, Startmenü für chatId={} konnte nicht gesendet werden", chatId);
            return;
        }

        // Einheitliches Hauptmenü mit aktuellem Portfolio-Link
        SendMessage message = SendMessage.builder()
                .chatId(String.valueOf(chatId))
                .text("Welcome! Choose an option:")
                .replyMarkup(new InlineKeyboardMarkup(List.of(
                        List.of(createUrlButton("To the website", PORTFOLIO_URL)),
                        List.of(createButton("About me", "about_me")),
                        List.of(createButton("Contact with me", "contact")),
                        List.of(createButton("Web development and cybersecurity", "web_and_security"))
                )))
                .build();

        try {
            sender.execute(message);
        } catch (TelegramApiException e) {
            logger.error("Fehler beim Senden des Startmenüs an chatId={}: {}", chatId, e.getMessage(), e);
        }
    }

    public InlineKeyboardButton createButton(String text, String callbackData) {
        InlineKeyboardButton button = new InlineKeyboardButton(text);
        button.setCallbackData(callbackData);
        return button;
    }

    public InlineKeyboardButton createUrlButton(String text, String url) {
        InlineKeyboardButton button = new InlineKeyboardButton(text);
        button.setUrl(url);
        return button;
    }
}
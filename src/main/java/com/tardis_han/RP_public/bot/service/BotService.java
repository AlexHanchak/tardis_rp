package com.tardis_han.RP_public.bot.service;

import com.tardis_han.RP_public.admin.AdminService;
import com.tardis_han.RP_public.admin.SystemMonitorService;
import com.tardis_han.RP_public.bot.CallbackHandler;
import com.tardis_han.RP_public.bot.MessageHandler;
import com.tardis_han.RP_public.bot.MyTelegramBot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.bots.AbsSender;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.util.List;

@Service
public class BotService {

    private static final Logger logger = LoggerFactory.getLogger(BotService.class);
    private static final String CALLBACK_ADMIN_SYS = "ADMIN_SYS";

    private final AbsSender sender;
    private final Long adminChatId;
    private final AdminService adminService;
    private final SystemMonitorService systemMonitorService;

    public BotService(
            @Lazy AbsSender sender,
            @Value("${telegram.admin.chat-id:}") String adminChatIdRaw,
            AdminService adminService,
            SystemMonitorService systemMonitorService
    ) {
        this.sender = sender;
        this.adminChatId = parseAdminChatId(adminChatIdRaw);
        this.adminService = adminService;
        this.systemMonitorService = systemMonitorService;
    }

    public void forwardUserMessageToAdmin(Message message) {
        if (message == null || !message.hasText()) {
            logger.warn("Leere oder nicht-textuelle Nachricht kann nicht weitergeleitet werden");
            return;
        }

        long userChatId = message.getChatId();
        String text = message.getText().trim();

        if ("/admin".equals(text) || "Админка".equals(text)) {
            if (!adminService.isAdmin(userChatId)) {
                sendToUser(userChatId, "Доступ запрещён.");
                return;
            }
            sendAdminPanel(userChatId);
            return;
        }

        User from = message.getFrom();
        String senderInfo = formatSenderInfo(from, userChatId);
        logger.info("Nachricht von Benutzer erhalten ({}): {}", senderInfo, text);

        if (adminChatId == null) {
            logger.warn("telegram.admin.chat-id ist nicht gesetzt; Nachricht von {} wird nur geloggt", senderInfo);
            sendToUser(userChatId, "Message received. Use /start to open the menu.");
            return;
        }

        String adminNotification = """
                📩 Neue Nachricht über den Bot
                Von: %s
                Chat-ID: %d

                %s
                """.formatted(senderInfo, userChatId, text).trim();

        sendText(adminChatId, adminNotification);
        sendToUser(userChatId, "Your message has been sent. I will reply directly when possible. Use /start for the menu.");
    }

    public boolean handleCallbackQuery(CallbackQuery callbackQuery) {
        if (callbackQuery == null || callbackQuery.getData() == null || callbackQuery.getMessage() == null) {
            return false;
        }
        if (!CALLBACK_ADMIN_SYS.equals(callbackQuery.getData())) {
            return false;
        }

        long chatId = callbackQuery.getMessage().getChatId();
        if (!adminService.isAdmin(chatId)) {
            sendToUser(chatId, "Доступ запрещён.");
            return true;
        }

        sendText(chatId, systemMonitorService.getSystemReport());
        return true;
    }

    private void sendAdminPanel(long chatId) {
        if (sender == null) {
            logger.error("AbsSender ist null, Admin-Panel an chatId={} konnte nicht gesendet werden", chatId);
            return;
        }

        InlineKeyboardButton sysButton = InlineKeyboardButton.builder()
                .text("🌡 Температура и статус")
                .callbackData(CALLBACK_ADMIN_SYS)
                .build();

        InlineKeyboardMarkup markup = InlineKeyboardMarkup.builder()
                .keyboard(List.of(List.of(sysButton)))
                .build();

        SendMessage out = SendMessage.builder()
                .chatId(String.valueOf(chatId))
                .text("Админ-панель tardis:")
                .replyMarkup(markup)
                .build();

        try {
            sender.execute(out);
        } catch (TelegramApiException e) {
            logger.error("Fehler beim Senden des Admin-Panels an chatId={}: {}", chatId, e.getMessage(), e);
        }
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

    package com.tardis_han.RP_public.bot;

import com.tardis_han.RP_public.bot.service.BotService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

    @Component
    public class MyTelegramBot extends TelegramLongPollingBot {

        private static final Logger logger = LoggerFactory.getLogger(com.tardis_han.RP_public.bot.MyTelegramBot.class);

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

        private void answerCallback(CallbackQuery callbackQuery, String text) {
            if (sender == null || callbackQuery == null || callbackQuery.getId() == null) {
                return;
            }
            AnswerCallbackQuery answer = AnswerCallbackQuery.builder()
                    .callbackQueryId(callbackQuery.getId())
                    .text(text)
                    .showAlert(false)
                    .build();
            try {
                sender.execute(answer);
            } catch (TelegramApiException e) {
                logger.debug("Fehler beim Beantworten des CallbackQuery {}: {}", callbackQuery.getId(), e.getMessage());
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
}
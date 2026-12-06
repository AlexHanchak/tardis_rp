package com.tardis_han.RP_public.bot.service;

import com.tardis_han.RP_public.admin.AdminService;
import com.tardis_han.RP_public.admin.SystemMonitorService;
import com.tardis_han.RP_public.quiz.QuizService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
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
    private static final int QUIZ_ROUND_SIZE = 3;

    private final AbsSender sender;
    private final Long adminChatId;
    private final AdminService adminService;
    private final SystemMonitorService systemMonitorService;
    private final QuizService quizService;

    public BotService(
            @Lazy AbsSender sender,
            @Value("${telegram.admin.chat-id:}") String adminChatIdRaw,
            AdminService adminService,
            SystemMonitorService systemMonitorService,
            QuizService quizService
    ) {
        this.sender = sender;
        this.adminChatId = parseAdminChatId(adminChatIdRaw);
        this.adminService = adminService;
        this.systemMonitorService = systemMonitorService;
        this.quizService = quizService;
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

        if ("/quiz".equals(text) || text.startsWith("/quiz ")) {
            sendMessages(quizService.startQuiz(userChatId, QUIZ_ROUND_SIZE));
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

        String data = callbackQuery.getData();
        long chatId = callbackQuery.getMessage().getChatId();

        if (CALLBACK_ADMIN_SYS.equals(data)) {
            if (!adminService.isAdmin(chatId)) {
                answerCallback(callbackQuery, "Доступ запрещён");
                sendToUser(chatId, "Доступ запрещён.");
                return true;
            }
            answerCallback(callbackQuery, "Обновляю метрики...");
            sendText(chatId, systemMonitorService.getSystemReport());
            return true;
        }

        if (quizService.isQuizCallback(data)) {
            answerCallback(callbackQuery, "");
            sendMessages(quizService.handleCallback(chatId, data));
            return true;
        }

        return false;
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

    private void sendMessages(List<SendMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return;
        }
        if (sender == null) {
            logger.error("AbsSender ist null, Nachrichtenliste konnte nicht gesendet werden");
            return;
        }
        for (SendMessage msg : messages) {
            if (msg == null) {
                continue;
            }
            try {
                sender.execute(msg);
            } catch (TelegramApiException e) {
                logger.error("Fehler beim Senden der Nachricht an chatId={}: {}", msg.getChatId(), e.getMessage(), e);
            }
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
}
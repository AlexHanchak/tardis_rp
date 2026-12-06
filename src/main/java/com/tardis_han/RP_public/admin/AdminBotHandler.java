package com.tardis_han.RP_public.admin;

import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;

import java.util.List;

@Service
public class AdminBotHandler {

    private static final String CALLBACK_ADMIN_SYS = "ADMIN_SYS";

    private final AdminService adminService;
    private final SystemMonitorService systemMonitorService;

    public AdminBotHandler(AdminService adminService, SystemMonitorService systemMonitorService) {
        this.adminService = adminService;
        this.systemMonitorService = systemMonitorService;
    }

    /**
     * Вызывай из основного обработчика сообщений, если пришла команда /admin или текст кнопки "Админка".
     * Возвращает true, если апдейт обработан как админский.
     */
    public boolean handleAdminCommand(Message message, java.util.function.Consumer<SendMessage> sender) {
        if (message == null || !message.hasText()) {
            return false;
        }
        String text = message.getText().trim();
        if (!"/admin".equals(text) && !"Админка".equals(text)) {
            return false;
        }

        Long chatId = message.getChatId();
        if (!adminService.isAdmin(chatId)) {
            sender.accept(SendMessage.builder()
                    .chatId(chatId.toString())
                    .text("Доступ запрещён.")
                    .build());
            return true;
        }

        sender.accept(buildAdminPanelMessage(chatId));
        return true;
    }

    /**
     * Вызывай из обработчика callback_query.
     * Возвращает true, если callback относится к админ-панели.
     */
    public boolean handleCallbackQuery(CallbackQuery callbackQuery, java.util.function.Consumer<SendMessage> sender) {
        if (callbackQuery == null || callbackQuery.getData() == null || callbackQuery.getMessage() == null) {
            return false;
        }

        String data = callbackQuery.getData();
        if (!CALLBACK_ADMIN_SYS.equals(data)) {
            return false;
        }

        Long chatId = callbackQuery.getMessage().getChatId();
        if (!adminService.isAdmin(chatId)) {
            sender.accept(SendMessage.builder()
                    .chatId(chatId.toString())
                    .text("Доступ запрещён.")
                    .build());
            return true;
        }

        String report = systemMonitorService.getSystemReport();
        sender.accept(SendMessage.builder()
                .chatId(chatId.toString())
                .text(report)
                .parseMode("Markdown")
                .build());
        return true;
    }

    public boolean tryHandleUpdate(Update update, java.util.function.Consumer<SendMessage> sender) {
        if (update == null) {
            return false;
        }
        if (update.hasMessage()) {
            return handleAdminCommand(update.getMessage(), sender);
        }
        if (update.hasCallbackQuery()) {
            return handleCallbackQuery(update.getCallbackQuery(), sender);
        }
        return false;
    }

    private SendMessage buildAdminPanelMessage(Long chatId) {
        InlineKeyboardButton sysButton = InlineKeyboardButton.builder()
                .text("🌡 Температура и статус")
                .callbackData(CALLBACK_ADMIN_SYS)
                .build();

        InlineKeyboardMarkup markup = InlineKeyboardMarkup.builder()
                .keyboard(List.of(List.of(sysButton)))
                .build();

        return SendMessage.builder()
                .chatId(chatId.toString())
                .text("Админ-панель tardis:")
                .replyMarkup(markup)
                .build();
    }
}
package com.tardis_han.RP_public.admin;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class AdminService {

    private final Long adminChatId;

    public AdminService(@Value("${telegram.admin.chat-id:0}") Long adminChatId) {
        this.adminChatId = adminChatId;
    }

    public boolean isAdmin(Long chatId) {
        return chatId != null && adminChatId != null && adminChatId != 0L && adminChatId.equals(chatId);
    }
}
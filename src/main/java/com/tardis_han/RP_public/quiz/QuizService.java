package com.tardis_han.RP_public.quiz;

import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class QuizService {

    public static final String CALLBACK_QUIZ_START = "QUIZ_START";
    public static final String CALLBACK_QUIZ_ANS_PREFIX = "QUIZ_ANS:";

    private final Map<Long, QuizSession> sessions = new ConcurrentHashMap<>();
    private final List<QuizQuestion> questionBank = defaultQuestions();

    public List<SendMessage> startQuiz(long chatId, int roundSize) {
        List<QuizQuestion> copy = new ArrayList<>(questionBank);
        Collections.shuffle(copy);
        List<QuizQuestion> round = copy.subList(0, Math.min(roundSize, copy.size()));

        QuizSession session = new QuizSession(round);
        sessions.put(chatId, session);

        List<SendMessage> messages = new ArrayList<>();
        messages.add(SendMessage.builder()
                .chatId(String.valueOf(chatId))
                .text("Quiz started: " + session.getTotal() + " questions. Logic breakdown follows each answer.")
                .build());
        messages.add(buildQuestionMessage(chatId, session));
        return messages;
    }

    public boolean isQuizCallback(String data) {
        return data != null && (CALLBACK_QUIZ_START.equals(data) || data.startsWith(CALLBACK_QUIZ_ANS_PREFIX));
    }

    public List<SendMessage> handleCallback(long chatId, String data) {
        if (CALLBACK_QUIZ_START.equals(data)) {
            return startQuiz(chatId, 3);
        }

        QuizSession session = sessions.get(chatId);
        if (session == null || !session.hasNext()) {
            return List.of(SendMessage.builder()
                    .chatId(String.valueOf(chatId))
                    .text("No active quiz round. Start a new one via /quiz or the button below.")
                    .replyMarkup(restartMarkup())
                    .build());
        }

        // Format: QUIZ_ANS:<questionIndex>:<optionIndex>
        String[] parts = data.split(":");
        if (parts.length != 3) {
            return List.of();
        }

        int expectedQuestionIndex;
        int chosenOption;
        try {
            expectedQuestionIndex = Integer.parseInt(parts[1]);
            chosenOption = Integer.parseInt(parts[2]);
        } catch (NumberFormatException e) {
            return List.of();
        }

        if (expectedQuestionIndex != session.getCurrentIndex()) {
            return List.of(SendMessage.builder()
                    .chatId(String.valueOf(chatId))
                    .text("This question is already closed. Use the current question below.")
                    .build());
        }

        QuizQuestion current = session.currentQuestion();
        boolean correct = session.answerCurrent(chosenOption);
        String verdict = correct
                ? "Correct."
                : "Incorrect. Right answer: " + current.options().get(current.correctIndex());
        String feedback = verdict + "\nExplanation: " + current.explanation();

        List<SendMessage> out = new ArrayList<>();
        out.add(SendMessage.builder()
                .chatId(String.valueOf(chatId))
                .text(feedback)
                .build());

        if (session.hasNext()) {
            out.add(buildQuestionMessage(chatId, session));
        } else {
            sessions.remove(chatId);
            out.add(SendMessage.builder()
                    .chatId(String.valueOf(chatId))
                    .text("Round finished. Score: " + session.getScore() + " / " + session.getTotal() + ".")
                    .replyMarkup(restartMarkup())
                    .build());
        }
        return out;
    }

    private SendMessage buildQuestionMessage(long chatId, QuizSession session) {
        QuizQuestion q = session.currentQuestion();
        int index = session.getCurrentIndex();
        int qNum = index + 1;

        StringBuilder text = new StringBuilder()
                .append("[").append(q.topic()).append("] Question ").append(qNum).append("/").append(session.getTotal()).append("\n")
                .append(q.prompt()).append("\n\n");

        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        for (int i = 0; i < q.options().size(); i++) {
            String opt = q.options().get(i);
            text.append(i + 1).append(") ").append(opt).append("\n");

            InlineKeyboardButton btn = InlineKeyboardButton.builder()
                    .text(String.valueOf(i + 1))
                    .callbackData(CALLBACK_QUIZ_ANS_PREFIX + index + ":" + i)
                    .build();
            rows.add(List.of(btn));
        }

        return SendMessage.builder()
                .chatId(String.valueOf(chatId))
                .text(text.toString().trim())
                .replyMarkup(InlineKeyboardMarkup.builder().keyboard(rows).build())
                .build();
    }

    private InlineKeyboardMarkup restartMarkup() {
        InlineKeyboardButton btn = InlineKeyboardButton.builder()
                .text("Play again")
                .callbackData(CALLBACK_QUIZ_START)
                .build();
        return InlineKeyboardMarkup.builder().keyboard(List.of(List.of(btn))).build();
    }

    private List<QuizQuestion> defaultQuestions() {
        return List.of(
                new QuizQuestion(
                        "java-1",
                        "Java / Spring",
                        "Why does @Lazy on a constructor injection point often break a circular dependency in Spring?",
                        List.of(
                                "It injects a lazy proxy and defers target bean initialization until first use",
                                "It switches the bean scope to prototype",
                                "It disables component scanning for that package",
                                "It replaces reflection with static imports"
                        ),
                        0,
                        "@Lazy supplies a deferred proxy/reference so Spring can finish wiring constructors before initializing the dependent bean."
                ),
                new QuizQuestion(
                        "linux-1",
                        "Linux / Pi",
                        "Which Linux kernel file exposes thermal_zone0 temperature in millidegrees Celsius?",
                        List.of(
                                "/proc/cpuinfo",
                                "/sys/class/thermal/thermal_zone0/temp",
                                "/etc/os-release",
                                "/proc/loadavg"
                        ),
                        1,
                        "Sysfs exposes SoC temperature at /sys/class/thermal/thermal_zone0/temp (for example, 48500 equals 48.5 C)."
                ),
                new QuizQuestion(
                        "tg-1",
                        "Telegram Bot API",
                        "Why should a bot call answerCallbackQuery after receiving a callback_query?",
                        List.of(
                                "To delete the message containing the inline keyboard",
                                "To encrypt callback_data over HTTPS",
                                "To clear the loading spinner on the button and optionally show a short notice",
                                "To restart the long-polling loop"
                        ),
                        2,
                        "Answering callback_query acknowledges the click to Telegram so the client stops showing the spinner on the button."
                ),
                new QuizQuestion(
                        "http-1",
                        "Web / HTTP",
                        "Which HTTP status code is standard when a client sends a request with invalid syntax or validation errors?",
                        List.of(
                                "201 Created",
                                "204 No Content",
                                "400 Bad Request",
                                "502 Bad Gateway"
                        ),
                        2,
                        "400 Bad Request indicates a client-side request error, whereas 5xx codes signal upstream or server failures."
                )
        );
    }
}
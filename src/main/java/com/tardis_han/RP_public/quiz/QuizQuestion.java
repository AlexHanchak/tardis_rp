package com.tardis_han.RP_public.quiz;

import java.util.List;

public record QuizQuestion(
        String id,
        String topic,
        String prompt,
        List<String> options,
        int correctIndex,
        String explanation
) {
}
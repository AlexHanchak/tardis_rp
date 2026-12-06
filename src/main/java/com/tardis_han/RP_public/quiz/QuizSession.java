package com.tardis_han.RP_public.quiz;

import java.util.List;

public class QuizSession {
    private final List<QuizQuestion> questions;
    private int currentIndex;
    private int score;

    public QuizSession(List<QuizQuestion> questions) {
        this.questions = questions;
        this.currentIndex = 0;
        this.score = 0;
    }

    public boolean hasNext() {
        return currentIndex < questions.size();
    }

    public QuizQuestion currentQuestion() {
        return questions.get(currentIndex);
    }

    public int getCurrentIndex() {
        return currentIndex;
    }

    public boolean answerCurrent(int optionIndex) {
        QuizQuestion q = currentQuestion();
        boolean isCorrect = optionIndex == q.correctIndex();
        if (isCorrect) {
            score++;
        }
        currentIndex++;
        return isCorrect;
    }

    public int getScore() {
        return score;
    }

    public int getTotal() {
        return questions.size();
    }
}
package com.fanlong.ideal.domain.rules;

import java.util.List;

public final class ClarifyingQuestionRules {

    private ClarifyingQuestionRules() {
    }

    public static boolean hasOpenQuestions(List<String> questions) {
        return questions != null && questions.stream()
                .anyMatch(question -> question != null && !question.isBlank());
    }
}

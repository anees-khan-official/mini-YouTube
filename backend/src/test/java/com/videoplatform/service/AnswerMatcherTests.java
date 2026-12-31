package com.videoplatform.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.videoplatform.dto.AdminRequests.Answer;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The assistant answers the questions the owner wrote, without any AI. */
class AnswerMatcherTests {

    private static final List<Answer> ANSWERS = List.of(
            new Answer("What is Java?", "Java is a programming language."),
            new Answer("What is JavaScript?", "JavaScript runs in the browser."),
            new Answer("Difference between Java and Python", "Java is compiled, Python is interpreted."),
            new Answer("Who is the Prime Minister of Pakistan?", "Ask a current source."),
            new Answer("How do I upload a video?", "Press the camera button."),
            new Answer("How are you?", "I am fine."));

    private String ask(String message) {
        return AnswerMatcher.find(message, ANSWERS).orElse(null);
    }

    @Test
    void theSameQuestionInOtherWordsFindsItsAnswer() {
        assertThat(ask("what is java")).isEqualTo("Java is a programming language.");
        assertThat(ask("java kya hai")).isEqualTo("Java is a programming language.");
        assertThat(ask("Tell me about Java please")).isEqualTo("Java is a programming language.");
        assertThat(ask("prime minister of pakistan kon hai")).isEqualTo("Ask a current source.");
    }

    @Test
    void aMisspelledWordStillCounts() {
        assertThat(ask("what is jva")).isNull(); // too short to guess
        assertThat(ask("what is javascrpt")).isEqualTo("JavaScript runs in the browser.");
        assertThat(ask("video kaise uplaod karen")).isEqualTo("Press the camera button.");
        assertThat(ask("primeminister of pakistan")).isNull();
    }

    @Test
    void theClosestQuestionWinsAndSimilarNamesAreNotMixedUp() {
        assertThat(ask("what is javascript")).isEqualTo("JavaScript runs in the browser.");
        assertThat(ask("java and python difference")).isEqualTo("Java is compiled, Python is interpreted.");
    }

    @Test
    void anUnrelatedQuestionFindsNothing() {
        assertThat(ask("what is the capital of France")).isNull();
        assertThat(ask("asdfgh")).isNull();
        assertThat(ask("???")).isNull();
        assertThat(AnswerMatcher.find("what is java", List.of())).isEmpty();
    }

    @Test
    void aQuestionMadeOfLittleWordsOnlyStillWorks() {
        assertThat(ask("how are you")).isEqualTo("I am fine.");
    }
}

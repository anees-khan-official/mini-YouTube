package com.videoplatform.service;

import com.videoplatform.dto.AdminRequests.Answer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Finds the question the owner wrote that a visitor's message is asking. No AI is involved: the
 * words of both are compared after the little words ("what is", "kya hai") are left out, and a
 * misspelled word still counts when it is only a letter or two away.
 */
final class AnswerMatcher {

    private static final Pattern NOT_A_WORD = Pattern.compile("[^\\p{L}\\p{N}+#]+");

    /** English and Roman Urdu words that do not say what the question is about. */
    private static final Set<String> LITTLE = Set.copyOf(List.of(
            "a", "an", "the", "is", "are", "was", "were", "am", "be", "of", "in", "on", "at", "to", "for", "and", "or",
            "with", "from", "by", "as", "it", "its", "this", "that", "these", "those", "me", "my", "you", "your", "i",
            "we", "us", "do", "does", "did", "can", "could", "would", "should", "will", "what", "whats", "who",
            "whom", "which", "when", "where", "why", "how", "about", "tell", "please", "pls", "plz", "explain",
            "define", "meaning", "mean", "give", "show", "some", "any", "there", "here", "like",
            "kya", "kia", "hai", "hain", "hy", "hia", "he", "ho", "hota", "hoti", "hote", "ka", "ki", "ke", "ko", "se",
            "mein", "me", "main", "mai", "par", "pe", "aur", "ya", "yeh", "ye", "woh", "wo", "kaun", "kon", "kab",
            "kahan", "kaha", "kyun", "kyu", "kaise", "kese", "kaisy", "kasy", "batao", "bata", "bataye", "btao", "do",
            "dein", "den", "karo", "kare", "kar", "karna", "karni", "karty", "karte", "sakta", "sakty", "sakte",
            "sakti", "mujhe", "mujy", "mjhe", "hum", "ham", "aap", "ap", "tum", "tumhara", "apna", "apni", "mera",
            "meri", "mary", "bare", "baray", "barey", "bareme", "baare", "k", "ky", "between", "karen", "karein", "krein", "krna"));

    /** How sure a match must be: the share of the question's words that the message has. */
    private static final double COVERAGE = 0.75;

    private AnswerMatcher() {
    }

    /** The answer of the best matching question, if any is close enough. */
    static Optional<String> find(String message, List<Answer> answers) {
        if (message == null || answers == null || answers.isEmpty()) {
            return Optional.empty();
        }
        List<String> asked = words(message);
        if (asked.isEmpty()) {
            return Optional.empty();
        }
        Answer best = null;
        double bestScore = 0;
        for (Answer candidate : answers) {
            double score = score(asked, words(candidate.question()));
            if (score > bestScore) {
                best = candidate;
                bestScore = score;
            }
        }
        return best == null ? Optional.empty() : Optional.of(best.answer());
    }

    /** 0 when the question is not the one asked; otherwise higher for a closer one. */
    private static double score(List<String> asked, List<String> question) {
        if (question.isEmpty()) {
            return 0;
        }
        double matched = 0;
        int found = 0;
        for (String word : question) {
            double best = 0;
            for (String other : asked) {
                best = Math.max(best, similarity(word, other));
            }
            matched += best;
            if (best > 0) {
                found++;
            }
        }
        double coverage = matched / question.size();
        double precision = found == 0 ? 0 : Math.min(1.0, matched / asked.size());
        // a short message may name just part of a longer question, but then it must be all about it
        boolean enough = coverage >= COVERAGE || (coverage >= 0.5 && precision >= 0.99 && found >= 2);
        return enough ? coverage + precision / 2 : 0;
    }

    /** 1 for the same word, 0.85 for a typo away, otherwise 0. */
    private static double similarity(String a, String b) {
        if (a.equals(b)) {
            return 1;
        }
        int shortest = Math.min(a.length(), b.length());
        boolean plain = a.chars().allMatch(Character::isLetter) && b.chars().allMatch(Character::isLetter);
        if (!plain || shortest < 4) {
            return 0;
        }
        int allowed = shortest >= 7 ? 2 : 1;
        return distance(a, b, allowed) <= allowed ? 0.85 : 0;
    }

    /** The edit distance, where swapping two neighbouring letters ("uplaod") costs one. */
    private static int distance(String a, String b, int max) {
        if (Math.abs(a.length() - b.length()) > max) {
            return max + 1;
        }
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            d[i][0] = i;
        }
        for (int j = 0; j <= b.length(); j++) {
            d[0][j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
                }
            }
        }
        return d[a.length()][b.length()];
    }

    /** The words that say what the text is about, in their basic form. */
    static List<String> words(String text) {
        List<String> all = new ArrayList<>();
        List<String> meaningful = new ArrayList<>();
        for (String raw : NOT_A_WORD.split(text.toLowerCase(Locale.ROOT))) {
            if (raw.isEmpty()) {
                continue;
            }
            String word = raw.length() > 3 && raw.endsWith("s") && !raw.endsWith("ss") ? raw.substring(0, raw.length() - 1) : raw;
            all.add(word);
            if (!LITTLE.contains(raw) && !LITTLE.contains(word)) {
                meaningful.add(word);
            }
        }
        // "how are you" is all little words: then they are the question
        return meaningful.isEmpty() ? all : meaningful;
    }
}

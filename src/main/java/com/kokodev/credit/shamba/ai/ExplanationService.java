package com.kokodev.credit.shamba.ai;

import com.kokodev.credit.shamba.scoring.CreditScore;
import com.kokodev.credit.shamba.scoring.ScoreBand;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Turns a CreditScore into plain language using a local LLM (Ollama).
 *
 * The AI only EXPLAINS. It receives the finished score, band, amounts and reasons,
 * and is told not to change them. If the model is unavailable, disabled, or its
 * answer mentions a different score, a deterministic template is used instead,
 * so the API always returns an explanation.
 */
@Slf4j
@Service
public class ExplanationService {

    static final String TEMPLATE = "template";

    static final String SYSTEM_PROMPT = """
            You explain credit decisions for a farmers' SACCO in Kenya.
            Rules:
            - Use ONLY the facts given. Never change or recalculate the score, band or amounts.
            - Be clear, respectful and brief. No jargon.
            - Never promise a loan; an officer makes the final decision.
            Reply in exactly this format and nothing else:
            OFFICER: <2-3 sentences for the loan officer>
            FARMER: <2-3 sentences for the farmer, in the requested language>
            """;

    private static final Pattern OFFICER = Pattern.compile("OFFICER:\\s*(.+?)(?=\\n\\s*FARMER:|$)", Pattern.DOTALL);
    private static final Pattern FARMER = Pattern.compile("FARMER:\\s*(.+)$", Pattern.DOTALL);
    private static final Pattern SCORE_MENTION = Pattern.compile("score(?: of| is)?\\s*(\\d{1,3})", Pattern.CASE_INSENSITIVE);

    private final ChatClient chatClient;
    private final String modelName;

    @Autowired
    public ExplanationService(ObjectProvider<ChatClient.Builder> builders,
                              @Value("${shamba.ai.explanations.enabled:true}") boolean enabled,
                              @Value("${spring.ai.ollama.chat.options.model:llama3.2}") String modelName) {
        ChatClient.Builder builder = enabled ? builders.getIfAvailable() : null;
        this.chatClient = builder != null ? builder.build() : null;
        this.modelName = modelName;
        log.info("[ExplanationService] AI explanations {}", chatClient != null ? "enabled (" + modelName + ")" : "disabled");
    }

    /** For tests: null chatClient means template only. */
    ExplanationService(ChatClient chatClient, String modelName) {
        this.chatClient = chatClient;
        this.modelName = modelName;
    }

    public Explanation explain(CreditScore score, String language) {
        String lang = "sw".equalsIgnoreCase(language) ? "sw" : "en";
        if (chatClient == null) {
            return template(score, lang);
        }
        try {
            String reply = chatClient.prompt()
                    .system(SYSTEM_PROMPT)
                    .user(facts(score, lang))
                    .call()
                    .content();
            Explanation parsed = parse(reply, lang, modelName);
            if (parsed == null || contradictsScore(parsed, score)) {
                log.warn("[ExplanationService] Unusable AI reply, using template. Reply: {}", reply);
                return template(score, lang);
            }
            return parsed;
        } catch (Exception e) {
            log.warn("[ExplanationService] AI unavailable ({}), using template.", e.getMessage());
            return template(score, lang);
        }
    }

    /** The facts given to the model: only our computed result, nothing user-typed. */
    static String facts(CreditScore s, String lang) {
        String factors = s.factors().stream()
                .map(f -> "- " + f.factor() + ": " + f.rawScore() + "/100 — " + f.reason())
                .collect(Collectors.joining("\n"));
        return """
                Language for FARMER: %s
                Score: %d/100
                Decision band: %s
                Human review required: %s
                Requested: KES %,d
                Recommended maximum: KES %,d
                Loan adjustments: %s
                Factors:
                %s
                Steps to improve: %s
                """.formatted(
                "sw".equals(lang) ? "Swahili" : "English",
                s.score(), describe(s.band()), s.humanReviewRequired() ? "yes" : "no",
                s.requestedLoanKes(), s.recommendedMaxLoanKes(),
                s.loanAdjustments().isEmpty() ? "none" : String.join(" ", s.loanAdjustments()),
                factors,
                s.improvementSteps().isEmpty() ? "none" : String.join(" ", s.improvementSteps()));
    }

    static Explanation parse(String reply, String lang, String model) {
        if (reply == null) return null;
        Matcher officer = OFFICER.matcher(reply);
        Matcher farmer = FARMER.matcher(reply);
        if (!officer.find() || !farmer.find()) return null;
        String o = officer.group(1).trim();
        String f = farmer.group(1).trim();
        if (o.isEmpty() || f.isEmpty()) return null;
        return new Explanation(o, f, lang, model);
    }

    /** Guardrail: reject an explanation that states a different score. */
    static boolean contradictsScore(Explanation e, CreditScore s) {
        Matcher m = SCORE_MENTION.matcher(e.officerSummary() + " " + e.farmerMessage());
        while (m.find()) {
            if (Integer.parseInt(m.group(1)) != s.score()) return true;
        }
        return false;
    }

    static Explanation template(CreditScore s, String lang) {
        String reasons = s.topReasons().stream().map(r -> r.replaceAll("\\.$", "")).collect(Collectors.joining("; "));
        String officer = String.format("Score %d/100 (%s). Main factors: %s.%s",
                s.score(), describe(s.band()), reasons,
                s.humanReviewRequired() ? " Please review before deciding." :
                        String.format(" Recommended maximum: KES %,d.", s.recommendedMaxLoanKes()));
        String farmer;
        if ("sw".equals(lang)) {
            farmer = s.humanReviewRequired()
                    ? "Ombi lako litakaguliwa na afisa wa mikopo. " + firstStep(s)
                    : String.format("Unaweza kustahili mkopo wa hadi KES %,d. Afisa wa mikopo atathibitisha.",
                    s.recommendedMaxLoanKes());
        } else {
            farmer = s.humanReviewRequired()
                    ? "A loan officer will review your application. " + firstStep(s)
                    : String.format("You may qualify for a loan of up to KES %,d. A loan officer will confirm.",
                    s.recommendedMaxLoanKes());
        }
        return new Explanation(officer, farmer.trim(), lang, TEMPLATE);
    }

    private static String firstStep(CreditScore s) {
        return s.improvementSteps().isEmpty() ? "" : s.improvementSteps().get(0);
    }

    private static String describe(ScoreBand band) {
        return switch (band) {
            case APPROVE -> "approve";
            case APPROVE_REDUCED -> "approve a reduced amount";
            case REFER -> "refer to a loan officer";
            case NOT_NOW -> "not now, officer review required";
        };
    }

}

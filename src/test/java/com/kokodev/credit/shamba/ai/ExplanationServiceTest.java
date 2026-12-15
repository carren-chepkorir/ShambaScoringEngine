package com.kokodev.credit.shamba.ai;

import com.kokodev.credit.shamba.scoring.CreditScore;
import com.kokodev.credit.shamba.scoring.FactorScore;
import com.kokodev.credit.shamba.scoring.ScoreBand;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ExplanationServiceTest {

    private static CreditScore score(int value, ScoreBand band) {
        return new CreditScore(value, band,
                List.of(new FactorScore("Repayment history", 100, 0.35, 35, "Repaid all 3 previous loan(s).")),
                List.of("Repaid all 3 previous loan(s)."),
                25_000, band.requiresHumanReview() ? 0 : 21_000,
                List.of("Reduced by 15% because of high soil acidity in this county."),
                band.requiresHumanReview(),
                band.requiresHumanReview() ? List.of("Repay a small loan on time to build your credit record.") : List.of());
    }

    private static ChatClient replying(String reply) {
        ChatClient client = mock(ChatClient.class, RETURNS_DEEP_STUBS);
        when(client.prompt().system(anyString()).user(anyString()).call().content()).thenReturn(reply);
        return client;
    }

    @Test
    void withoutAiUsesTheTemplate() {
        Explanation e = new ExplanationService(null, "llama3.2").explain(score(81, ScoreBand.APPROVE), "en");
        assertEquals(ExplanationService.TEMPLATE, e.generatedBy());
        assertTrue(e.officerSummary().contains("81/100"));
        assertTrue(e.farmerMessage().contains("KES 21,000"));
    }

    @Test
    void templateSupportsSwahili() {
        Explanation e = new ExplanationService(null, "llama3.2").explain(score(40, ScoreBand.NOT_NOW), "sw");
        assertEquals("sw", e.language());
        assertTrue(e.farmerMessage().startsWith("Ombi lako litakaguliwa"));
    }

    @Test
    void usesTheModelsReplyWhenWellFormed() {
        ExplanationService service = new ExplanationService(
                replying("OFFICER: Strong record, score 81.\nFARMER: You may qualify for up to KES 21,000."), "llama3.2");
        Explanation e = service.explain(score(81, ScoreBand.APPROVE), "en");
        assertEquals("llama3.2", e.generatedBy());
        assertEquals("Strong record, score 81.", e.officerSummary());
    }

    @Test
    void rejectsAReplyThatChangesTheScore() {
        ExplanationService service = new ExplanationService(
                replying("OFFICER: The score is 95.\nFARMER: Great news."), "llama3.2");
        assertEquals(ExplanationService.TEMPLATE, service.explain(score(81, ScoreBand.APPROVE), "en").generatedBy());
    }

    @Test
    void fallsBackWhenReplyIsMalformed() {
        ExplanationService service = new ExplanationService(replying("Sure! Here is an explanation."), "llama3.2");
        assertEquals(ExplanationService.TEMPLATE, service.explain(score(81, ScoreBand.APPROVE), "en").generatedBy());
    }

    @Test
    void fallsBackWhenOllamaIsDown() {
        ChatClient client = mock(ChatClient.class);
        when(client.prompt()).thenThrow(new RuntimeException("Connection refused"));
        Explanation e = new ExplanationService(client, "llama3.2").explain(score(81, ScoreBand.APPROVE), "en");
        assertEquals(ExplanationService.TEMPLATE, e.generatedBy());
    }

    @Test
    void factsContainOnlyTheComputedResult() {
        String facts = ExplanationService.facts(score(81, ScoreBand.APPROVE), "sw");
        assertTrue(facts.contains("Score: 81/100"));
        assertTrue(facts.contains("Swahili"));
        assertTrue(facts.contains("high soil acidity"));
    }
}

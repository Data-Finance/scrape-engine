package it.datafinance.scrape_engine.adapter.out.openai;

import it.datafinance.scrape_engine.adapter.out.openai.config.OpenAiProperties;
import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.math.BigDecimal;
import java.net.URI;
import org.jspecify.annotations.Nullable;

/** Builders shared by the OpenAI adapter tests. */
public final class OpenAiTestSupport {

  public static final String SUCCESS_RESPONSE =
      """
      {"id":"resp_abc","object":"response","status":"completed","error":null,"incomplete_details":null,"model":"gpt-6-luna",
       "output":[{"type":"message","id":"msg_1","status":"completed","role":"assistant","phase":"final_answer",
         "content":[{"type":"output_text","annotations":[],"text":"{\\"fund_name\\":\\"Eurizon Investo Smart 10\\",\\"validity_date\\":\\"14/02/2026\\",\\"isin\\":\\"IT0005506610\\",\\"summary_risk_indicator\\":3,\\"recommended_holding_period_years\\":5,\\"entry_cost_pct\\":0.0,\\"exit_cost_before_period_pct\\":0.0,\\"ongoing_management_costs_pct\\":1.52,\\"transaction_costs_pct\\":0.1}"}]}],
       "usage":{"input_tokens":5210,"input_tokens_details":{"cached_tokens":0},"output_tokens":120,"output_tokens_details":{"reasoning_tokens":0},"total_tokens":5330}}
      """;

  private OpenAiTestSupport() {}

  public static OpenAiProperties properties(String apiKey, String baseUrl) {
    return new OpenAiProperties(apiKey, URI.create(baseUrl), 512);
  }

  public static OpenAiProperties properties() {
    return properties("sk-test", "https://api.openai.com/v1");
  }

  /** A prompt that leaves every optional setting empty. */
  public static ExtractionPrompt prompt() {
    return prompt(null, null, null);
  }

  public static ExtractionPrompt prompt(
      @Nullable String reasoningEffort,
      @Nullable BigDecimal temperature,
      @Nullable Integer maxOutputTokens) {
    return new ExtractionPrompt(
        Issuer.EURIZON,
        3,
        "gpt-test",
        reasoningEffort,
        temperature,
        maxOutputTokens,
        "system text",
        "user text",
        4);
  }
}

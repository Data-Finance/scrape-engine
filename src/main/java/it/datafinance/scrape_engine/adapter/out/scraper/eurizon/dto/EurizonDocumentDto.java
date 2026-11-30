package it.datafinance.scrape_engine.adapter.out.scraper.eurizon.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

/** One row of the document datasets embedded in the Eurizon documentation page. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EurizonDocumentDto(
    @JsonProperty("ProductCode") String productCode,
    @JsonProperty("Name") @Nullable String name,
    @JsonProperty("DocType") String docType,
    @JsonProperty("EncryptedFileId") @Nullable String encryptedFileId) {}

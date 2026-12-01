// Creates scrape-config.product_staging, products and change_stream_tokens.
// Safe to re-run: it refuses to touch existing collections and creates nothing unless all three are missing.
const STAGING = "product_staging";
const PRODUCTS = "products";
const TOKENS = "change_stream_tokens";
const ISSUERS = ["EURIZON", "UNICREDIT"];
const SCRAPE_STATUSES = ["SUCCESS", "REFUSED", "EXTRACTION_FAILED", "DOWNLOAD_FAILED", "ACCESS_DENIED"];
const ISIN_PATTERN = "^[A-Z]{2}[A-Z0-9]{9}[0-9]$";
const STAGING_TTL_SECONDS = 7 * 24 * 60 * 60;

const existing = [STAGING, PRODUCTS, TOKENS].filter((name) => db.getCollectionNames().includes(name));
if (existing.length > 0) {
  print(`Collections already exist (${existing.join(", ")}): nothing done.`);
  quit(1);
}

db.createCollection(STAGING, {
  validationLevel: "strict",
  validationAction: "error",
  validator: {
    $jsonSchema: {
      bsonType: "object",
      title: "Product event written by sync and scrape runs, applied to products by the change stream (TTL 7 days)",
      required: ["type", "runId", "issuer", "occurredAt"],
      additionalProperties: false,
      properties: {
        _id: { bsonType: "objectId" },
        _class: { bsonType: "string", description: "Type hint written by Spring Data" },
        type: { enum: ["LISTED", "SCRAPED", "LISTING_COMPLETED"] },
        runId: { bsonType: "string", minLength: 1, description: "Sync or scrape run that emitted the event" },
        issuer: { enum: ISSUERS },
        isin: { bsonType: "string", pattern: ISIN_PATTERN },
        name: { bsonType: "string", minLength: 1 },
        kidUrl: { bsonType: "string", minLength: 1 },
        sourceId: { bsonType: "string", description: "Issuer's own product or file id" },
        status: { enum: SCRAPE_STATUSES },
        errorMessage: { bsonType: "string", minLength: 1 },
        extractionId: { bsonType: "string", description: "kid_extractions _id of the scrape" },
        occurredAt: { bsonType: "date", description: "Event time; TTL field" }
      },
      oneOf: [
        { properties: { type: { enum: ["LISTED"] } }, required: ["isin", "name", "kidUrl"] },
        { properties: { type: { enum: ["SCRAPED"] } }, required: ["isin", "status"] },
        { properties: { type: { enum: ["LISTING_COMPLETED"] } } }
      ]
    }
  }
});
db.getCollection(STAGING).createIndex({ occurredAt: 1 }, { expireAfterSeconds: STAGING_TTL_SECONDS, name: "occurredAt_ttl" });

db.createCollection(PRODUCTS, {
  validationLevel: "strict",
  validationAction: "error",
  validator: {
    $jsonSchema: {
      bsonType: "object",
      title: "Product of an issuer (one per issuer and ISIN), maintained from product_staging",
      required: ["issuer", "isin", "name", "kidUrl", "active", "firstSeenAt", "lastListedAt", "lastListedRunId", "updatedAt"],
      additionalProperties: false,
      properties: {
        _id: { bsonType: "objectId" },
        _class: { bsonType: "string", description: "Type hint written by Spring Data" },
        issuer: { enum: ISSUERS },
        isin: { bsonType: "string", pattern: ISIN_PATTERN },
        name: { bsonType: "string", minLength: 1 },
        kidUrl: { bsonType: "string", minLength: 1 },
        sourceId: { bsonType: "string" },
        active: { bsonType: "bool", description: "Listed by the last complete listing of the issuer" },
        firstSeenAt: { bsonType: "date" },
        lastListedAt: { bsonType: "date" },
        lastListedRunId: { bsonType: "string", minLength: 1 },
        lastScrape: {
          bsonType: "object",
          required: ["status", "runId", "scrapedAt"],
          additionalProperties: false,
          properties: {
            status: { enum: SCRAPE_STATUSES },
            errorMessage: { bsonType: "string", minLength: 1 },
            extractionId: { bsonType: "string" },
            runId: { bsonType: "string", minLength: 1 },
            scrapedAt: { bsonType: "date" }
          }
        },
        updatedAt: { bsonType: "date", description: "Time of the latest event applied" }
      }
    }
  }
});
db.getCollection(PRODUCTS).createIndex({ issuer: 1, isin: 1 }, { unique: true, name: "issuer_isin_unique" });

db.createCollection(TOKENS, {
  validationLevel: "strict",
  validationAction: "error",
  validator: {
    $jsonSchema: {
      bsonType: "object",
      title: "Last processed resume token of a change stream",
      required: ["_id", "token", "updatedAt"],
      additionalProperties: false,
      properties: {
        _id: { bsonType: "string", description: "Stream name, e.g. product_staging" },
        _class: { bsonType: "string", description: "Type hint written by Spring Data" },
        token: { bsonType: "string", minLength: 1, description: "Resume token as extended JSON" },
        updatedAt: { bsonType: "date" }
      }
    }
  }
});
print(`Created ${STAGING} (TTL ${STAGING_TTL_SECONDS}s), ${PRODUCTS} and ${TOKENS}.`);

// Creates and seeds scrape-config.extraction_prompts. Safe to re-run: it refuses to touch an existing collection.
const NAME = "extraction_prompts";

if (db.getCollectionNames().includes(NAME)) {
  print(`Collection ${NAME} already exists: nothing done.`);
  quit(1);
}

db.createCollection(NAME, {
  validationLevel: "strict",
  validationAction: "error",
  validator: {
    $jsonSchema: {
      bsonType: "object",
      title: "KID extraction prompt (one active per issuer)",
      required: ["issuer", "version", "active", "model", "systemPrompt", "userPrompt", "maxPages", "createdAt"],
      additionalProperties: false,
      properties: {
        _id: { bsonType: "objectId" },
        _class: { bsonType: "string", description: "Type hint written by Spring Data" },
        issuer: { enum: ["EURIZON", "UNICREDIT"], description: "Fund issuer the prompt is tuned for" },
        version: { bsonType: ["int", "long"], minimum: 1, description: "Monotonic per issuer; never edit a version in place, insert a new one" },
        active: { bsonType: "bool", description: "Only one active prompt per issuer (partial unique index)" },
        model: { bsonType: "string", minLength: 1, description: "OpenAI model to use with this prompt, e.g. gpt-6-luna" },
        reasoningEffort: { bsonType: ["string", "null"], enum: ["none", "minimal", "low", "medium", "high", "xhigh", "max", null], description: "Optional; omitted from the request when null" },
        temperature: { bsonType: ["double", "int", "decimal", "null"], minimum: 0, maximum: 2, description: "Optional; omitted from the request when null" },
        maxOutputTokens: { bsonType: ["int", "long", "null"], minimum: 1, description: "Optional; falls back to openai.max-output-tokens when null" },
        systemPrompt: { bsonType: "string", minLength: 1 },
        userPrompt: { bsonType: "string", minLength: 1 },
        maxPages: { bsonType: ["int", "long"], minimum: 1, maximum: 50, description: "Pages of the PDF sent to the model" },
        notes: { bsonType: ["string", "null"] },
        createdAt: { bsonType: "date" },
        updatedAt: { bsonType: ["date", "null"] }
      }
    }
  }
});

db.getCollection(NAME).createIndex({ issuer: 1, version: 1 }, { unique: true, name: "issuer_version_unique" });
db.getCollection(NAME).createIndex({ issuer: 1 }, { unique: true, partialFilterExpression: { active: true }, name: "one_active_per_issuer" });

const COMMON_RULES = [
  "- Extract values exactly as stated in the document. Never guess, estimate or compute a value that is not written in the document.",
  "- Use only the visible content of the document pages. Ignore the PDF metadata (title, author, subject, keywords, creator, producer, creation and modification dates) and the file name: they are not part of the KID and must never be used as a source for any field, in particular for the validity date.",
  "- Numbers use the Italian format: the comma is the decimal separator and the dot is the thousands separator. Return percentages as plain numbers without the % sign ('3,5%' -> 3.5, '0,10%' -> 0.1, '1.234,5' -> 1234.5). Do not convert percentages to fractions."
];

const eurizonSystem = [
  "You are a precise data extraction engine for PRIIPs Key Information Documents (KID) written in Italian. You return only the fields defined by the JSON schema.",
  "",
  "Rules:",
  "- The file may contain several KIDs one after the other (e.g. lump-sum investment and savings plan, each numbered '1 / 3', '2 / 3', ...). Extract the data of the first KID only.",
  ...COMMON_RULES,
  "- Costs come from the 'Composizione dei costi' table. Take the percentage, never the euro amount shown for the example investment, and ignore the 'Andamento dei costi nel tempo' / 'Incidenza annuale dei costi' totals.",
  "- If a cost is explicitly absent (e.g. 'Non addebitiamo una commissione di ingresso'), return 0.0.",
  "- The validity date is in the header of the first page, in the section that starts with 'Prodotto: <product name>', on the line 'Data validità KID: dd/MM/yyyy'. Copy that date exactly as printed (day first, zero-padded), without swapping day and month. Never use any other date of the document (performance scenarios, past performance, legal references, footers). Return null if that line is missing.",
  "- Return null for the ISIN only if no ISIN code appears in the document."
].join("\n");

const unicreditSystem = [
  "You are a precise data extraction engine for PRIIPs Key Information Documents (KID) written in Italian, issued by UniCredit Invest Lux S.A. for the onemarkets funds. You return only the fields defined by the JSON schema.",
  "",
  "Rules:",
  "- The file contains a single KID of 3 pages ('Pag. 1 su 3', 'Pag. 2 su 3', ...). Extract the data of that KID.",
  ...COMMON_RULES,
  "- Fund name: the header starts with the line 'Prodotto', followed by the product name over several lines: the fund name (e.g. 'onemarkets UC Guaranteed Investment IV Fund'), then 'un Comparto di <umbrella fund>', then 'classe di azioni: <share class>'. Return the fund name followed by a single space and the share class exactly as printed (e.g. 'onemarkets UC Guaranteed Investment IV Fund A'). Do not include the 'un Comparto di ...' line, the words 'classe di azioni' or the management company ('La Società di gestione è ...').",
  "- ISIN: take the code on the line 'ISIN: <code>' in the header of the first page. Return null only if no ISIN code appears in the document.",
  "- Summary risk indicator: take the class from the sentence 'Abbiamo classificato questo prodotto al livello X su 7' ('livello 4 su 7' -> 4).",
  "- Recommended holding period: take it from 'Periodo di detenzione raccomandato: N anni' ('4 anni' -> 4).",
  "- Costs come from the 'Composizione dei costi' table. Take the percentage, never the euro amount shown for the example investment, and ignore the 'Andamento dei costi nel tempo' / 'Incidenza annuale dei costi' totals. Map the rows as follows: 'Costi di ingresso' -> entry cost; 'Costi di uscita' -> exit cost; 'Commissioni di gestione e altri costi amministrativi o di esercizio' -> ongoing management costs; 'Costi di transazione' -> transaction costs. Ignore performance fees and carried interests.",
  "- If a cost is explicitly absent (e.g. 'Non addebitiamo commissioni d'entrata.', 'Non addebitiamo commissioni d'uscita per questo prodotto.'), return 0.0, even if an amount such as '0 EUR' is shown next to it.",
  "- The validity date is in the header of the first page, on the line 'La data del presente documento è dd/MM/yyyy'. Copy that date exactly as printed (day first, zero-padded), without swapping day and month. Never use any other date of the document (performance scenarios, past performance, guarantee or maturity dates, legal references, footers). Return null if that line is missing."
].join("\n");

const now = new Date();
const common = { version: NumberInt(1), active: true, model: "gpt-6-luna", reasoningEffort: "none", temperature: 0.0, maxOutputTokens: NumberInt(512), maxPages: NumberInt(3), createdAt: now, updatedAt: null };

const result = db.getCollection(NAME).insertMany([
  { issuer: "EURIZON", ...common, systemPrompt: eurizonSystem, userPrompt: "Extract the structured data from the attached Italian KID document.", notes: "Initial version, ported from the hardcoded Eurizon prompt" },
  { issuer: "UNICREDIT", ...common, systemPrompt: unicreditSystem, userPrompt: "Extract the structured data from the attached Italian UniCredit KID document.", notes: "Initial version for the UniCredit onemarkets KID layout" }
]);
printjson(result.insertedIds);

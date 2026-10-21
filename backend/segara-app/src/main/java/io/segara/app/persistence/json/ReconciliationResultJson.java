package io.segara.app.persistence.json;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import io.segara.domain.reconciliation.LedgerPosting;
import io.segara.domain.reconciliation.ReconciliationBreak;
import io.segara.domain.reconciliation.ReconciliationBreakType;
import io.segara.domain.reconciliation.ReconciliationResult;
import io.segara.domain.reconciliation.statement.StatementLine;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Portable JSON encoding for a reconciliation result. Plain text is used for
 * the column so the same mapping works on H2 and Postgres (matching the outbox
 * convention).
 */
@Component
public class ReconciliationResultJson {

    private final ObjectMapper objectMapper;

    public ReconciliationResultJson(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String write(ReconciliationResult result) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("matchedCount", result.matchedCount());
        root.set("ledgerClosingBalance", money(result.ledgerClosingBalance()));
        root.set("statementClosingBalance", money(result.statementClosingBalance()));
        root.put("balanced", result.balanced());

        ArrayNode statementLines = root.putArray("unmatchedStatement");
        for (StatementLine line : result.unmatchedStatementLines()) {
            ObjectNode node = statementLines.addObject();
            node.put("date", line.date().toString());
            node.put("reference", line.reference());
            node.set("amount", money(line.amount()));
            node.put("description", line.description());
        }

        ArrayNode ledgerPostings = root.putArray("unmatchedLedger");
        for (LedgerPosting posting : result.unmatchedLedgerPostings()) {
            ObjectNode node = ledgerPostings.addObject();
            node.put("entryId", posting.entryId());
            node.put("date", posting.date().toString());
            node.put("reference", posting.reference());
            node.set("amount", money(posting.amount()));
            node.put("description", posting.description());
        }

        ArrayNode breaks = root.putArray("breaks");
        for (ReconciliationBreak reconciliationBreak : result.breaks()) {
            ObjectNode node = breaks.addObject();
            node.put("type", reconciliationBreak.type().name());
            node.put("reference", reconciliationBreak.reference());
            node.put("date", reconciliationBreak.date() == null
                    ? null
                    : reconciliationBreak.date().toString());
            node.set("amount", reconciliationBreak.amount() == null
                    ? null
                    : money(reconciliationBreak.amount()));
            node.put("details", reconciliationBreak.details());
        }

        try {
            return objectMapper.writeValueAsString(root);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("failed to serialize reconciliation result", ex);
        }
    }

    public ReconciliationResult read(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            if (root == null || !root.isObject()) {
                throw new IllegalStateException("stored reconciliation result is not an object");
            }

            List<StatementLine> unmatchedStatement = new ArrayList<>();
            JsonNode statementNodes = root.path("unmatchedStatement");
            if (statementNodes.isArray()) {
                for (JsonNode node : statementNodes) {
                    unmatchedStatement.add(new StatementLine(
                            LocalDate.parse(text(node, "date")),
                            textOrNull(node, "reference"),
                            readMoney(node.path("amount")),
                            text(node, "description")));
                }
            }

            List<LedgerPosting> unmatchedLedger = new ArrayList<>();
            JsonNode postingNodes = root.path("unmatchedLedger");
            if (postingNodes.isArray()) {
                for (JsonNode node : postingNodes) {
                    unmatchedLedger.add(new LedgerPosting(
                            text(node, "entryId"),
                            textOrNull(node, "reference"),
                            LocalDate.parse(text(node, "date")),
                            readMoney(node.path("amount")),
                            text(node, "description")));
                }
            }

            List<ReconciliationBreak> breaks = new ArrayList<>();
            JsonNode breakNodes = root.path("breaks");
            if (breakNodes.isArray()) {
                for (JsonNode node : breakNodes) {
                    JsonNode amountNode = node.path("amount");
                    Money amount = amountNode.isMissingNode() || amountNode.isNull()
                            ? null
                            : readMoney(amountNode);
                    String dateText = textOrNull(node, "date");
                    breaks.add(new ReconciliationBreak(
                            ReconciliationBreakType.valueOf(text(node, "type")),
                            textOrNull(node, "reference"),
                            dateText == null ? null : LocalDate.parse(dateText),
                            amount,
                            text(node, "details")));
                }
            }

            return new ReconciliationResult(
                    root.path("matchedCount").asInt(),
                    unmatchedStatement,
                    unmatchedLedger,
                    breaks,
                    readMoney(root.path("ledgerClosingBalance")),
                    readMoney(root.path("statementClosingBalance")));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("failed to read reconciliation result", ex);
        }
    }

    private ObjectNode money(Money money) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("amount", money.amount().toPlainString());
        node.put("assetCode", money.asset().code());
        node.put("assetScale", money.asset().scale());
        return node;
    }

    private Money readMoney(JsonNode node) {
        if (node == null || !node.isObject()) {
            throw new IllegalStateException("stored reconciliation amount is missing");
        }
        return Money.of(
                new BigDecimal(text(node, "amount")),
                new Asset(text(node, "assetCode"), node.path("assetScale").asInt()));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            throw new IllegalStateException(
                    "stored reconciliation result is missing field: " + field);
        }
        return value.asText();
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        return value.asText();
    }
}

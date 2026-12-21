package monopoly.simulation.json;

import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import monopoly.simulation.TournamentConfig;
import monopoly.simulation.TournamentReport;
import monopoly.simulation.TournamentRun;
import monopoly.simulation.TournamentRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static monopoly.bot.PurchaseStrategy.AGGRESSIVE;
import static monopoly.bot.PurchaseStrategy.CAUTIOUS;
import static org.junit.jupiter.api.Assertions.*;

class TournamentJsonTest {
    private static final String VALID = """
            {
              "strategies": ["AGGRESSIVE", "CAUTIOUS"],
              "workers": 3,
              "commandLimit": 5000,
              "seed": -9223372036854775808,
              "games": 1
            }
            """;

    @Test
    void shouldPreserveStrategyOrderAndExactLongSeed() {
        TournamentConfig config = TournamentConfigJson.parse(VALID);
        assertEquals(new TournamentConfig(1, Long.MIN_VALUE, List.of(AGGRESSIVE, CAUTIOUS), 5000, 3), config);
    }

    @Test
    void shouldDecodeEscapesInFieldsAndStrategyNames() {
        String encoded = VALID.replace("\"games\"", "\"gam" + "\\" + "u0065s\"")
                .replace("CAUTIOUS", "CAUTIO" + "\\" + "u0055S");
        assertEquals(TournamentConfigJson.parse(VALID), TournamentConfigJson.parse(encoded));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "1.5", "01", "2147483648", "null", "\"1\""})
    void shouldRejectInvalidGameCounts(String count) {
        String invalid = VALID.replace("\"games\": 1", "\"games\": " + count);
        assertThrows(IllegalArgumentException.class, () -> TournamentConfigJson.parse(invalid));
    }

    @Test
    void shouldRejectUnknownOrRepeatedStrategies() {
        assertThrows(IllegalArgumentException.class, () -> TournamentConfigJson.parse(VALID.replace("CAUTIOUS", "OTHER")));
        assertThrows(IllegalArgumentException.class, () -> TournamentConfigJson.parse(VALID.replace("CAUTIOUS", "AGGRESSIVE")));
    }

    @Test
    void shouldRejectMissingUnknownAndDuplicateFields() {
        String workers = "\"workers\": 3,";
        assertThrows(IllegalArgumentException.class, () -> TournamentConfigJson.parse(VALID.replace(workers, "")));
        assertThrows(IllegalArgumentException.class, () -> TournamentConfigJson.parse(VALID.replace("workers", "threads")));
        assertThrows(IllegalArgumentException.class, () -> TournamentConfigJson.parse(VALID.replace(workers, workers + workers)));
    }

    @Test
    void shouldRejectExcessInputAndLongOverflow() {
        assertThrows(IllegalArgumentException.class, () -> TournamentConfigJson.parse(VALID + "{}"));
        assertThrows(IllegalArgumentException.class, () -> TournamentConfigJson.parse(VALID.replace(
                "-9223372036854775808", "9223372036854775808")));
    }

    @Test
    void shouldWriteUndefinedMetricsAsNullWhenNoPartyCompletes() {
        TournamentConfig config = new TournamentConfig(2, 7026, List.of(CAUTIOUS, AGGRESSIVE), 1, 4);
        String json = TournamentReportJson.format(config, new TournamentRunner().runDetailed(config));
        assertTrue(json.contains("\"workers\": 4"));
        assertTrue(json.contains("\"workersUsed\": 2"));
        assertTrue(json.contains("\"mode\": \"parallel\""));
        assertTrue(json.contains("\"winner\": null"));
        assertTrue(json.contains("\"completedGames\": 0"));
        assertTrue(json.contains("\"incompleteGames\": 2"));
        assertTrue(json.contains("\"averageTurns\": null"));
        assertTrue(json.contains("\"winShare\": null"));
    }

    @Test
    void shouldWriteNumericMetricsAndFullCellDetails() {
        TournamentConfig config = new TournamentConfig(2, 7026, List.of(AGGRESSIVE, CAUTIOUS), 5000, 1);
        TournamentReport report = new TournamentReport(2, 2, OptionalDouble.of(12.5),
                Map.of(AGGRESSIVE, 1L, CAUTIOUS, 1L),
                List.of(new TournamentReport.CellIncome(39, 3_000_000_000L)));
        String json = TournamentReportJson.format(config, new TournamentRun(1, List.of(), report));
        assertTrue(json.contains("\"strategies\": [\"AGGRESSIVE\", \"CAUTIOUS\"]"));
        assertTrue(json.contains("\"averageTurns\": 12.5"));
        assertTrue(json.contains("\"strategy\": \"AGGRESSIVE\", \"wins\": 1, \"winShare\": 0.5"));
        assertTrue(json.contains("\"cellIndex\": 39, \"name\": \"Boardwalk\", \"rent\": 3000000000"));
    }
}

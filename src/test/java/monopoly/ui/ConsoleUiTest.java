package monopoly.ui;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ConsoleUiTest {
    @Test
    void shouldShowWelcomeAndExitNormally() {
        String output = run("0\n");
        assertTrue(output.contains("Монополия — учебный проект"));
        assertTrue(output.contains("Начать новую игру"));
        assertTrue(output.contains("До встречи!"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "1\n", "1\n2\n", "1\n2\nАнна\n", "1\n2\nАнна\nБорис\n", "1\n2\nАнна\nБорис\n7026\n", "1\n2\nА\nБ\n7026\n0\n"})
    void shouldHandleEndOfInputDuringSetupOrGame(String input) {
        assertTrue(run(input).contains("Ввод завершён. Приложение закрыто."));
    }

    @Test
    void shouldRetryInvalidMenuCountNameSeedAndTurnInput() {
        String output = run("текст\n9\n1\n1\n7\nдва\n2\n  \n Анна \nБорис\nabc\n9223372036854775808\n7026\n-1\nкубики\n2\n0\n1\n0\n");
        assertTrue(output.contains("Введите целое число от 0 до 1."));
        assertTrue(output.contains("Введите целое число от 2 до 6."));
        assertTrue(output.contains("Имя не должно быть пустым."));
        assertTrue(output.contains("Seed должен быть целым числом"));
        assertTrue(output.contains("Анна (p1), баланс 1500"));
        assertTrue(output.contains("Недвижимости нет."));
        assertTrue(output.contains("До встречи!"));
    }

    @ParameterizedTest
    @ValueSource(longs = {Long.MIN_VALUE, -1, 0, Long.MAX_VALUE})
    void shouldAcceptAllLongSeeds(long seed) {
        String output = run("1\n2\nА\nБ\n" + seed + "\n0\n1\n0\n");
        assertTrue(output.contains("Seed — " + seed));
        assertTrue(output.contains("До встречи!"));
    }

    @Test
    void shouldDistinguishPlayersWithSameNamesByIds() {
        String output = run("1\n2\nАлекс\nАлекс\n7026\n2\n0\n1\n0\n");
        assertTrue(output.contains("Алекс (p1)"));
        assertTrue(output.contains("Алекс (p2)"));
    }

    @Test
    void shouldPlayPurchaseAndAuctionWithInvalidBidsWithoutCrashing() {
        String output = run("1\n2\nАнна\nБорис\n7026\n"
                + "1\n1\n1\n" // Анна бросает 1+2, покупает Baltic, завершает ход
                + "1\n2\n" // Борис бросает 3+6, отказывается от Connecticut
                + "1\n1\n9\n1501\nставка\n10\n" // Анна повышает с исправлениями
                + "1\n2\n20\n" // Борис перебивает
                + "2\n" // Анна выходит, продажа за 20
                + "1\n" // Борис завершает ход
                + "3\n4\n" // имущество и полный журнал Анны
                + "0\n0\n0\n1\n0\n"); // отмена выхода, затем выход
        assertTrue(output.contains("Анна (p1) бросает 1 + 2 = 3"));
        assertTrue(output.contains("Анна (p1) покупает [3] Baltic Avenue за 60"));
        assertTrue(output.contains("Ставка должна быть не меньше 10."));
        assertTrue(output.contains("Введите целое число от 0 до 1440."));
        assertTrue(output.contains("Аукцион [9] Connecticut Avenue завершён: победил Борис (p2), цена 20"));
        assertTrue(output.contains("Борис (p2), баланс 1480"));
        assertTrue(output.contains("Анна (p1), баланс 1440"));
        assertTrue(output.contains("=== Журнал событий ==="));
        assertFalse(output.contains("Действие не выполнено"));
        assertTrue(output.contains("До встречи!"));
    }

    @Test
    void shouldCancelAuctionParticipantAndBidSelection() {
        String output = run("1\n2\nА\nБ\n7026\n1\n2\n1\n0\n1\n1\n0\n2\n1\n2\n0\n1\n0\n");
        assertFalse(output.contains("Ставка 10 от"));
        assertTrue(output.contains("завершён: без продажи"));
        assertTrue(output.contains("До встречи!"));
    }

    @Test
    void shouldResetJournalForNewGame() {
        String output = run("1\n2\nА\nБ\n7026\n1\n0\n1\n1\n2\nВ\nГ\n7026\n3\n0\n1\n0\n");
        assertTrue(output.contains("Событий пока нет."));
        assertTrue(output.contains("В (p1), баланс 1500"));
        assertTrue(output.contains("До встречи!"));
    }

    @Test
    void shouldMortgageAndRedeemOwnedPropertyThroughChangingMenu() {
        String output = run("1\n2\nАнна\nБорис\n7026\n1\n1\n2\n2\n3\n0\n1\n0\n");
        assertTrue(output.contains("Анна (p1) закладывает [3] Baltic Avenue, получает 30"));
        assertTrue(output.contains("Анна (p1) выкупает [3] Baltic Avenue за 33"));
        assertTrue(output.contains("Анна (p1), баланс 1437"));
        assertFalse(output.contains("Действие не выполнено"));
        assertTrue(output.contains("До встречи!"));
    }

    @Test
    void shouldKeepTranscriptReproducibleWithReadOnlyViews() {
        String script = "1\n2\nА\nБ\n7026\n3\n2\n1\n1\n1\n1\n0\n1\n0\n";
        assertEquals(run(script), run(script));
        assertTrue(run(script).contains("Б (p2) бросает 3 + 6 = 9"));
    }

    @Test
    void shouldAcceptSixPlayersWithUniqueIds() {
        String output = run("1\n6\nА\nБ\nВ\nГ\nД\nЕ\n0\n2\n0\n1\n0\n");
        assertTrue(output.contains("Е (p6), баланс 1500"));
        assertTrue(output.contains("До встречи!"));
    }

    @Test
    void shouldRejectMissingStreams() {
        ConsoleUi ui = new ConsoleUi();
        assertThrows(NullPointerException.class, () -> ui.run(null, new PrintStream(new ByteArrayOutputStream())));
        assertThrows(NullPointerException.class, () -> ui.run(new ByteArrayInputStream(new byte[0]), null));
    }

    private String run(String script) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (PrintStream output = new PrintStream(buffer, true, StandardCharsets.UTF_8)) {
            new ConsoleUi().run(new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), output);
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }
}

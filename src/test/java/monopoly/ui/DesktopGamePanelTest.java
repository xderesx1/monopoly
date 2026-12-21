package monopoly.ui;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import monopoly.bot.PurchaseStrategy;
import monopoly.command.auction.RaiseBidCommand;
import monopoly.command.auction.WithdrawFromAuctionCommand;
import monopoly.model.Player;
import monopoly.state.TurnPhase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class DesktopGamePanelTest {
    @Test
    void shouldLayOutFortyClickableCellsAroundTheSquareCenter() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPanel center = new JPanel();
            List<Integer> clicks = new ArrayList<>();
            DesktopBoard board = new DesktopBoard(clicks::add, center);
            board.setSize(840, 620);
            board.doLayout();
            List<JButton> cells = components(board, JButton.class);
            assertEquals(40, cells.size());
            assertEquals(center.getWidth(), center.getHeight());
            for (int i = 0; i < cells.size(); i++) {
                Rectangle cell = cells.get(i).getBounds();
                Rectangle next = cells.get((i + 1) % cells.size()).getBounds();
                assertFalse(cell.intersects(center.getBounds()));
                boolean adjacentHorizontally = cell.y == next.y
                        && (cell.x + cell.width == next.x || next.x + next.width == cell.x);
                boolean adjacentVertically = cell.x == next.x
                        && (cell.y + cell.height == next.y || next.y + next.height == cell.y);
                assertTrue(adjacentHorizontally || adjacentVertically, "Клетка " + i);
            }
            assertTrue(cells.get(0).getWidth() > cells.get(1).getWidth());
            assertTrue(cells.get(0).getHeight() > cells.get(39).getHeight());
            cells.get(30).doClick(0);
            assertEquals(List.of(30), clicks);
        });
    }

    @Test
    void shouldRollBuyAndAdvanceThroughTheVisibleButtons() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DesktopGamePanel game = new DesktopGamePanel();
            click(game, "Бросить кубики");
            assertEquals(3, game.snapshot().game().getCurrentPlayer().getPosition());
            assertEquals(TurnPhase.AWAITING_PURCHASE, game.snapshot().phase());
            assertFalse(components(game, JButton.class).stream().anyMatch(button -> button.getText().equals("Завершить ход")));

            click(game, "Купить ");
            assertEquals("p1", game.snapshot().game().getOwner(3).orElseThrow().getId());
            assertEquals(1440, game.snapshot().game().getPlayer("p1").getBalance());
            click(game, "Завершить ход");
            assertEquals("p2", game.snapshot().game().getCurrentPlayer().getId());
            assertTrue(hasText(game, "покупает [3]"));
        });
    }

    @Test
    void shouldShowAuctionActionsAndReflectWinningBid() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DesktopGamePanel game = new DesktopGamePanel();
            click(game, "Бросить кубики");
            click(game, "Отказаться от покупки");
            assertEquals(TurnPhase.AWAITING_AUCTION, game.snapshot().phase());
            assertTrue(components(game, JButton.class).stream().anyMatch(button -> button.getText().startsWith("Повысить ставку")));

            game.execute(new RaiseBidCommand("p2", 10));
            game.execute(new WithdrawFromAuctionCommand("p1"));
            assertEquals("p2", game.snapshot().game().getOwner(3).orElseThrow().getId());
            assertEquals(TurnPhase.TURN_END, game.snapshot().phase());
            assertTrue(hasText(game, "цена 10"));
        });
    }

    @Test
    void shouldResetJournalAndShowPlayersAfterStartingAnotherGame() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DesktopGamePanel game = new DesktopGamePanel();
            click(game, "Бросить кубики");
            assertTrue(hasText(game, "1 + 2"));
            game.startGame(List.of(new Player("a", "Первый"), new Player("b", "Второй"), new Player("c", "Третий")), -12);
            assertEquals(3, game.snapshot().game().getPlayers().size());
            assertEquals(0, game.snapshot().game().getCurrentPlayer().getPosition());
            assertTrue(hasText(game, "Партия началась. Seed -12"));
            assertFalse(hasText(game, "1 + 2"));
            assertTrue(components(game, JButton.class).stream().anyMatch(button -> button.getText().contains("Третий")));
        });
    }

    @Test
    void shouldPlayBotAuctionStepAfterTheHumanWithdraws() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DesktopGamePanel game = new DesktopGamePanel();
            game.startGame(List.of(new Player("p1", "Анна"), new Player("p2", "Борис")), 7026,
                    Map.of("p2", PurchaseStrategy.AGGRESSIVE));
            click(game, "Бросить кубики");
            click(game, "Отказаться от покупки");
            click(game, "Выйти из аукциона");
            assertEquals(List.of("p2"), game.snapshot().auction().orElseThrow().getActiveParticipants());
            assertFalse(components(game, JButton.class).stream().anyMatch(button -> button.getText().startsWith("Повысить ставку")));

            click(game, "Шаг бота");
            assertEquals("p2", game.snapshot().game().getOwner(3).orElseThrow().getId());
            assertEquals(1490, game.snapshot().game().getPlayer("p2").getBalance());
            assertEquals("p1", game.snapshot().game().getCurrentPlayer().getId());
            assertEquals(TurnPhase.TURN_END, game.snapshot().phase());
        });
    }

    @Test
    void shouldExecuteBotActionsAutomaticallyAndWaitForTheHuman() throws Exception {
        AtomicReference<DesktopGamePanel> panel = new AtomicReference<>();
        CountDownLatch humanTurn = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            DesktopGamePanel game = new DesktopGamePanel();
            panel.set(game);
            game.startGame(List.of(new Player("p1", "Анна"), new Player("p2", "Борис")), 7026,
                    Map.of("p1", PurchaseStrategy.CAUTIOUS));
            JTextArea log = components(game, JTextArea.class).stream()
                    .filter(area -> area.getText().startsWith("Партия началась")).findFirst().orElseThrow();
            log.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent event) {
                    if (log.getText().contains("Начался ход Борис")) {
                        humanTurn.countDown();
                    }
                }

                @Override
                public void removeUpdate(DocumentEvent event) { }

                @Override
                public void changedUpdate(DocumentEvent event) { }
            });
            click(game, "Автоходы");
        });
        try {
            assertTrue(humanTurn.await(5, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> {
                DesktopGamePanel game = panel.get();
                assertEquals("p2", game.snapshot().game().getCurrentPlayer().getId());
                assertEquals(TurnPhase.AWAITING_ROLL, game.snapshot().phase());
                assertEquals("p1", game.snapshot().game().getOwner(3).orElseThrow().getId());
                assertTrue(components(game, JButton.class).stream().anyMatch(button -> button.getText().equals("Бросить кубики")));
            });
        } finally {
            SwingUtilities.invokeAndWait(() -> click(panel.get(), "Пауза"));
        }
    }

    @Test
    void shouldRunLoadedJsonTournamentInBackgroundAndSaveReport(@TempDir Path directory) throws Exception {
        Path config = directory.resolve("settings.json");
        Path report = directory.resolve("report.json");
        String configuration = """
                {"games": 2, "seed": 7026, "strategies": ["CAUTIOUS", "AGGRESSIVE"],
                 "commandLimit": 1, "workers": 2}
                """;
        Files.writeString(config, configuration);
        AtomicReference<DesktopTournamentPanel> panel = new AtomicReference<>();
        CountDownLatch ready = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            DesktopTournamentPanel tournament = new DesktopTournamentPanel();
            panel.set(tournament);
            assertDoesNotThrow(() -> tournament.loadConfiguration(config));
            JButton save = components(tournament, JButton.class).stream()
                    .filter(button -> button.getText().startsWith("Сохранить")).findFirst().orElseThrow();
            assertFalse(save.isEnabled());
            save.addPropertyChangeListener("enabled", event -> {
                if (save.isEnabled()) {
                    ready.countDown();
                }
            });
            click(tournament, "Запустить турнир");
        });

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            DesktopTournamentPanel tournament = panel.get();
            assertTrue(hasText(tournament, "Достигли лимита: 2"));
            assertThrows(IllegalArgumentException.class, () -> tournament.saveReport(config));
            assertDoesNotThrow(() -> tournament.saveReport(report));
        });
        String output = Files.readString(report);
        assertTrue(output.contains("\"workersUsed\": 2"));
        assertTrue(output.contains("\"gameResults\""));
        assertEquals(configuration, Files.readString(config));
    }

    private void click(Container root, String text) {
        components(root, JButton.class).stream().filter(button -> button.getText().startsWith(text))
                .findFirst().orElseThrow().doClick(0);
    }

    private boolean hasText(Container root, String text) {
        return components(root, JTextArea.class).stream().anyMatch(area -> area.getText().contains(text));
    }

    private <T extends Component> List<T> components(Container root, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component component : root.getComponents()) {
            if (type.isInstance(component)) {
                found.add(type.cast(component));
            }
            if (component instanceof Container child) {
                found.addAll(components(child, type));
            }
        }
        return found;
    }
}

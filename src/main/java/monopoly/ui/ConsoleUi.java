package monopoly.ui;

import java.io.InputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import monopoly.command.GameCommand;
import monopoly.command.auction.RaiseBidCommand;
import monopoly.command.finance.DeclareBankruptcyCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;
import monopoly.engine.GameSnapshot;
import monopoly.event.GameEvent;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.state.TurnPhase;

/** Консольное приложение, передающее решения игроков движку в виде команд. */
public class ConsoleUi {
    /** Запускает приложение со стандартными потоками ввода и вывода. */
    public void run() {
        run(System.in, System.out);
    }

    /**
     * Запускает меню новых партий и обрабатывает завершение входного потока.
     * Потоки остаются открытыми и принадлежат вызывающему коду.
     * @param input поток построчного ввода
     * @param output поток для сообщений и меню
     * @throws NullPointerException если один из потоков равен null
     */
    public void run(InputStream input, PrintStream output) {
        Objects.requireNonNull(input, "Поток ввода обязателен");
        Objects.requireNonNull(output, "Поток вывода обязателен");
        ConsoleInput reader = new ConsoleInput(input, output);
        ConsoleRenderer renderer = new ConsoleRenderer(output);
        output.println("Монополия — учебный проект");
        try {
            while (true) {
                output.println("\n1. Начать новую игру\n0. Выход");
                if (reader.integer("Ваш выбор — ", 0, 1) == 0) {
                    output.println("До встречи!");
                    return;
                }
                int count = reader.integer("Количество игроков (2–6) — ", GameState.MIN_PLAYERS, GameState.MAX_PLAYERS);
                List<Player> players = new ArrayList<>();
                for (int i = 1; i <= count; i++) {
                    players.add(new Player("p" + i, reader.name(i)));
                }
                long seed = reader.seed();
                output.println("Новая партия. Seed — " + seed + ". Для повторения сохраните seed и решения игроков.");
                play(new GameEngine(players, seed), reader, renderer, output);
            }
        } catch (ConsoleInput.EndOfInputException exception) {
            output.println("\nВвод завершён. Приложение закрыто.");
        }
    }

    private void play(GameEngine engine, ConsoleInput reader, ConsoleRenderer renderer, PrintStream output) {
        ConsoleActions actions = new ConsoleActions();
        List<GameEvent> journal = new ArrayList<>();
        while (true) {
            GameSnapshot snapshot = engine.getSnapshot();
            renderer.status(snapshot);
            List<ConsoleActions.Group> groups = actions.available(snapshot);
            for (int i = 0; i < groups.size(); i++) {
                output.println((i + 1) + ". " + groups.get(i).label());
            }
            int properties = groups.size() + 1;
            int history = groups.size() + 2;
            output.println(properties + ". Просмотреть игроков и имущество");
            output.println(history + ". Журнал событий");
            output.println("0. Вернуться в главное меню");
            int selected = reader.integer("Ваш выбор — ", 0, history);
            if (selected == 0) {
                if (snapshot.phase() == TurnPhase.GAME_OVER
                        || reader.integer("Завершить текущую партию без сохранения? 1 — да, 0 — продолжить: ", 0, 1) == 1) {
                    return;
                }
            } else if (selected == properties) {
                renderer.properties(snapshot);
            } else if (selected == history) {
                renderer.events(journal, snapshot.game(), true);
            } else {
                GameCommand command = select(groups.get(selected - 1), reader, output);
                if (command instanceof RaiseBidCommand bid) {
                    int maximum = snapshot.game().getPlayer(bid.playerId()).getBalance();
                    int amount;
                    do {
                        amount = reader.integer("Ставка от " + bid.amount() + " до " + maximum + " (0 — назад) — ", 0, maximum);
                        if (amount > 0 && amount < bid.amount()) {
                            output.println("Ставка должна быть не меньше " + bid.amount() + ".");
                        }
                    } while (amount > 0 && amount < bid.amount());
                    command = amount == 0 ? null : new RaiseBidCommand(bid.playerId(), amount);
                }
                if (command instanceof DeclareBankruptcyCommand) {
                    String debtor = ConsoleText.player(snapshot.game(), actions.financialPlayer(snapshot));
                    if (reader.integer("Объявить банкротство " + debtor + "? 1 — да, 0 — назад: ", 0, 1) == 0) {
                        command = null;
                    }
                }
                if (command != null) {
                    execute(engine, command, journal, renderer, output);
                }
            }
        }
    }

    private GameCommand select(ConsoleActions.Group group, ConsoleInput reader, PrintStream output) {
        if (group.choices().size() == 1) {
            return group.choices().get(0).command();
        }
        output.println("\n" + group.label());
        for (int i = 0; i < group.choices().size(); i++) {
            output.println((i + 1) + ". " + group.choices().get(i).label());
        }
        output.println("0. Назад");
        int selected = reader.integer("Ваш выбор — ", 0, group.choices().size());
        return selected == 0 ? null : group.choices().get(selected - 1).command();
    }

    private void execute(GameEngine engine, GameCommand command, List<GameEvent> journal,
                         ConsoleRenderer renderer, PrintStream output) {
        try {
            ActionResult result = engine.execute(command);
            journal.addAll(result.events());
            renderer.events(result.events(), result.snapshot().game(), false);
        } catch (IllegalArgumentException | IllegalStateException | ArithmeticException exception) {
            output.println("Действие не выполнено: " + exception.getMessage());
        }
    }
}

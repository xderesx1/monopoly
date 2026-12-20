package monopoly;

import monopoly.ui.ConsoleSimulation;
import monopoly.ui.ConsoleTournament;
import monopoly.ui.ConsoleTournamentJson;
import monopoly.ui.ConsoleUi;

/**
 * Точка входа консольного приложения.
 */
public class Main {
    /**
     * Запускает консольный интерфейс.
     *
     * @param args аргументы командной строки для режимов --bots, --tournament или --tournament-json
     */
    public static void main(String[] args) {
        if (args.length > 0 && "--bots".equals(args[0])) {
            new ConsoleSimulation().run(args.length > 1 ? args[1] : null);
            return;
        }
        if (args.length > 0 && "--tournament".equals(args[0])) {
            new ConsoleTournament().run(args.length > 1 ? args[1] : null);
            return;
        }
        if (args.length > 0 && "--tournament-json".equals(args[0])) {
            new ConsoleTournamentJson().run(args);
            return;
        }
        new ConsoleUi().run();
    }
}

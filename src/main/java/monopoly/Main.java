package monopoly;

import monopoly.ui.ConsoleSimulation;
import monopoly.ui.ConsoleTournament;
import monopoly.ui.ConsoleTournamentJson;
import monopoly.ui.ConsoleUi;
import monopoly.ui.DesktopUi;

/**
 * Точка входа приложения.
 */
public class Main {
    /**
     * Запускает выбранный интерфейс.
     *
     * @param args аргументы командной строки для режимов --gui, --bots, --tournament или --tournament-json
     */
    public static void main(String[] args) {
        if (args.length > 0 && "--gui".equals(args[0])) {
            new DesktopUi().run();
            return;
        }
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

package monopoly.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import monopoly.simulation.TournamentConfig;
import monopoly.simulation.TournamentRun;
import monopoly.simulation.TournamentRunner;
import monopoly.simulation.json.TournamentConfigJson;
import monopoly.simulation.json.TournamentReportJson;

/** Запускает турнир с настройками и отчётом в файлах JSON. */
public final class ConsoleTournamentJson {
    /**
     * Читает настройки, проводит турнир и записывает отчёт в UTF-8.
     * @param configFile путь к файлу настроек
     * @param reportFile путь к выходному файлу
     */
    public void run(String configFile, String reportFile) {
        try {
            Path input = Path.of(configFile).toAbsolutePath().normalize();
            Path output = Path.of(reportFile).toAbsolutePath().normalize();
            if (input.equals(output) || (Files.exists(output) && Files.isSameFile(input, output))) {
                throw new IllegalArgumentException("Для настроек и отчёта нужны разные файлы");
            }

            TournamentConfig config = TournamentConfigJson.parse(Files.readString(input));
            TournamentRun run = new TournamentRunner().runDetailed(config);
            Files.writeString(output, TournamentReportJson.format(config, run));
            System.out.printf("Отчёт записан в %s. Завершено партий: %d из %d. Потоков: %d.%n", output,
                    run.report().completedGames(), run.report().games(), run.workersUsed());
        } catch (IOException | IllegalArgumentException | IllegalStateException exception) {
            System.out.println("Ошибка JSON-турнира: " + exception.getMessage());
        }
    }

    /** Проверяет аргументы режима и запускает работу с файлами. */
    public void run(String[] args) {
        if (args.length != 3) {
            System.out.println("Использование: --tournament-json <настройки.json> <отчёт.json>");
            return;
        }
        run(args[1], args[2]);
    }
}

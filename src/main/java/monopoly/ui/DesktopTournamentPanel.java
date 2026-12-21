package monopoly.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import monopoly.bot.PurchaseStrategy;
import monopoly.model.board.Board;
import monopoly.simulation.TournamentConfig;
import monopoly.simulation.TournamentReport;
import monopoly.simulation.TournamentRun;
import monopoly.simulation.TournamentRunner;
import monopoly.simulation.json.TournamentConfigJson;
import monopoly.simulation.json.TournamentReportJson;

import static monopoly.ui.DesktopStyle.*;

/** Редактор JSON-настроек и панель запуска турнира в фоновом потоке. */
final class DesktopTournamentPanel extends JPanel {
    private static final String DEFAULT_CONFIG = """
            {
              "games": 1000,
              "seed": 7026,
              "strategies": ["CAUTIOUS", "AGGRESSIVE"],
              "commandLimit": 50000,
              "workers": 1
            }
            """;

    private final JTextArea input = textArea();
    private final JTextArea summary = textArea();
    private final JLabel status = label("Готов к запуску", 13, Font.PLAIN, MUTED);
    private final JProgressBar progress = new JProgressBar();
    private final JButton open = button("Открыть JSON", false);
    private final JButton run = button("Запустить турнир", true);
    private final JButton cancel = button("Остановить", false);
    private final JButton save = button("Сохранить JSON-отчёт", false);
    private Path configFile;
    private SwingWorker<CompletedTournament, Void> worker;
    private CompletedTournament completed;
    private JDialog window;

    DesktopTournamentPanel() {
        super(new BorderLayout(0, 15));
        setBackground(BG);
        setBorder(BorderFactory.createEmptyBorder(18, 19, 18, 19));
        setPreferredSize(new Dimension(900, 520));
        add(label("Турнир ботов", 26, Font.BOLD, TEXT), BorderLayout.NORTH);

        input.setEditable(true);
        input.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        input.setText(DEFAULT_CONFIG);
        input.setCaretPosition(0);
        input.getAccessibleContext().setAccessibleName("JSON-настройки турнира");
        summary.getAccessibleContext().setAccessibleName("Результаты турнира");

        JPanel content = panel(new GridLayout(1, 2, 14, 0), BG);
        content.add(column("Настройки JSON", input));
        content.add(column("Результаты", summary));
        add(content, BorderLayout.CENTER);

        open.addActionListener(event -> chooseConfigFile());
        run.addActionListener(event -> startTournament());
        cancel.addActionListener(event -> cancelTournament());
        save.addActionListener(event -> chooseReportFile());
        JPanel buttons = panel(new FlowLayout(FlowLayout.LEFT, 7, 0), BG);
        buttons.add(open);
        buttons.add(run);
        buttons.add(cancel);
        buttons.add(save);
        JPanel footer = panel(new BorderLayout(0, 10), BG);
        footer.add(buttons, BorderLayout.NORTH);
        footer.add(status, BorderLayout.CENTER);
        progress.setVisible(false);
        progress.setPreferredSize(new Dimension(150, 12));
        footer.add(progress, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
        setRunning(false);
    }

    private JPanel column(String title, JTextArea content) {
        JPanel column = panel(new BorderLayout(0, 8), PANEL);
        column.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(11, 12, 10, 12)));
        column.add(label(title, 16, Font.BOLD, TEXT), BorderLayout.NORTH);
        column.add(scroll(content), BorderLayout.CENTER);
        return column;
    }

    void showWindow(Component owner) {
        if (window == null) {
            window = new JDialog(SwingUtilities.getWindowAncestor(owner), "JSON-турнир");
            window.setDefaultCloseOperation(JDialog.HIDE_ON_CLOSE);
            window.setContentPane(this);
            window.setMinimumSize(new Dimension(750, 430));
            window.pack();
            window.setLocationRelativeTo(owner);
        }
        window.setVisible(true);
        window.toFront();
    }

    private void chooseConfigFile() {
        JFileChooser chooser = chooser("Открыть настройки турнира");
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                loadConfiguration(chooser.getSelectedFile().toPath());
            } catch (IOException | IllegalArgumentException exception) {
                status.setText("Ошибка настроек: " + exception.getMessage());
            }
        }
    }

    void loadConfiguration(Path path) throws IOException {
        String json = Files.readString(path);
        TournamentConfigJson.parse(json);
        configFile = path.toAbsolutePath().normalize();
        input.setText(json);
        input.setCaretPosition(0);
        completed = null;
        summary.setText("");
        save.setEnabled(false);
        status.setText("Загружено: " + configFile.getFileName());
    }

    private void startTournament() {
        if (worker != null) {
            return;
        }
        TournamentConfig config;
        try {
            config = TournamentConfigJson.parse(input.getText());
        } catch (IllegalArgumentException exception) {
            status.setText("Ошибка настроек: " + exception.getMessage());
            return;
        }

        completed = null;
        summary.setText("");
        status.setText("Выполняется турнир · " + config.games() + " партий");
        setRunning(true);
        worker = new SwingWorker<>() {
            @Override
            protected CompletedTournament doInBackground() {
                TournamentRun result = new TournamentRunner().runDetailed(config);
                return new CompletedTournament(result, TournamentReportJson.format(config, result));
            }

            @Override
            protected void done() {
                showResult(this);
            }
        };
        worker.execute();
    }

    private void showResult(SwingWorker<CompletedTournament, Void> task) {
        try {
            completed = task.get();
            summary.setText(formatSummary(completed.run()));
            summary.setCaretPosition(0);
            status.setText("Готово · JSON-отчёт можно сохранить");
        } catch (CancellationException exception) {
            status.setText("Турнир остановлен");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            status.setText("Получение результата прервано");
        } catch (ExecutionException exception) {
            status.setText("Ошибка турнира: " + exception.getCause().getMessage());
        } finally {
            worker = null;
            setRunning(false);
        }
    }

    private void cancelTournament() {
        if (worker != null) {
            worker.cancel(true);
        }
    }

    private void setRunning(boolean running) {
        input.setEditable(!running);
        open.setEnabled(!running);
        run.setEnabled(!running);
        cancel.setEnabled(running);
        save.setEnabled(!running && completed != null);
        progress.setIndeterminate(running);
        progress.setVisible(running);
    }

    private String formatSummary(TournamentRun result) {
        TournamentReport report = result.report();
        StringJoiner text = new StringJoiner("\n");
        text.add("Потоков: " + result.workersUsed());
        text.add("Партий: " + report.games());
        text.add("Завершено: " + report.completedGames());
        text.add("Достигли лимита: " + report.incompleteGames());
        text.add(report.averageTurns().isPresent()
                ? String.format(Locale.ROOT, "Средняя длительность: %.2f хода", report.averageTurns().getAsDouble())
                : "Средняя длительность: нет завершённых партий");
        text.add("").add("Победы стратегий");
        for (PurchaseStrategy strategy : PurchaseStrategy.values()) {
            var share = report.winShare(strategy);
            String percentage = share.isPresent() ? String.format(Locale.ROOT, "%.2f%%", share.getAsDouble() * 100) : "нет данных";
            text.add(strategy.name() + " — " + report.winsByStrategy().get(strategy) + " · " + percentage);
        }
        text.add("").add("Клетки с наибольшей выплаченной арендой");
        Board board = Board.createClassic();
        report.rentRanking().stream().limit(5).forEach(item ->
                text.add(ConsoleText.cell(board.getCell(item.cellIndex())) + " · " + item.rent() + " ¤"));
        return text.toString();
    }

    private void chooseReportFile() {
        JFileChooser chooser = chooser("Сохранить отчёт турнира");
        chooser.setSelectedFile(new java.io.File("tournament-report.json"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path path = chooser.getSelectedFile().toPath();
        if (Files.exists(path) && JOptionPane.showConfirmDialog(this, "Заменить существующий файл?",
                "Сохранить отчёт", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            saveReport(path);
            status.setText("Отчёт сохранён: " + path.getFileName());
        } catch (IOException | IllegalArgumentException exception) {
            status.setText("Не удалось сохранить: " + exception.getMessage());
        }
    }

    void saveReport(Path path) throws IOException {
        if (completed == null) {
            throw new IllegalStateException("Дождитесь окончания турнира");
        }
        Path output = path.toAbsolutePath().normalize();
        if (configFile != null && (configFile.equals(output)
                || (Files.exists(configFile) && Files.exists(output) && Files.isSameFile(configFile, output)))) {
            throw new IllegalArgumentException("Для настроек и отчёта нужны разные файлы");
        }
        Files.writeString(output, completed.json());
    }

    private JFileChooser chooser(String title) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter("Файлы JSON", "json"));
        return chooser;
    }

    private record CompletedTournament(TournamentRun run, String json) {
    }
}

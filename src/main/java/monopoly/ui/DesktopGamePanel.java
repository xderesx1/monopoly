package monopoly.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import monopoly.bot.PurchaseStrategy;
import monopoly.command.GameCommand;
import monopoly.command.auction.RaiseBidCommand;
import monopoly.command.finance.DeclareBankruptcyCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;
import monopoly.engine.GameSnapshot;
import monopoly.event.GameEvent;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.board.Cell;
import monopoly.model.card.DeckType;
import monopoly.model.property.PropertyCell;
import monopoly.model.property.Street;
import monopoly.simulation.DecisionOrder;
import monopoly.state.TurnPhase;

import static monopoly.ui.DesktopStyle.*;

/** Собирает игровое окно и выполняет команды, выбранные через его элементы. */
final class DesktopGamePanel extends JPanel {
    private final ConsoleActions turnActions = new ConsoleActions();
    private final EventText eventText = new EventText();
    private final DesktopBoard board;
    private final JLabel seedLabel = label("", 13, Font.BOLD, MUTED);
    private final JLabel bankLabel = label("", 13, Font.PLAIN, MUTED);
    private final JLabel cellTitle = label("", 17, Font.BOLD, TEXT);
    private final JTextArea cellDetails = textArea();
    private final JLabel phaseTitle = label("", 23, Font.BOLD, TEXT);
    private final JTextArea turnDetails = textArea();
    private final JPanel actions = verticalPanel(PANEL);
    private final JPanel players = verticalPanel(PANEL);
    private final JTextArea journal = textArea();
    private final JPanel botControls = panel(new FlowLayout(FlowLayout.LEFT, 5, 0), PANEL);
    private final JButton toggleBots = button("Автоходы", true);
    private final JButton stepBot = button("Шаг бота", false);
    private final Timer botTimer = new Timer(150, event -> playBotStep());
    private DesktopTournamentPanel tournamentPanel;
    private Map<String, PurchaseStrategy> bots = Map.of();
    private boolean autoPlay;
    private GameEngine engine;
    private GameSnapshot snapshot;
    private int selectedCell;
    private int eventCount;

    DesktopGamePanel() {
        super(new BorderLayout(0, 17));
        board = new DesktopBoard(this::selectCell, boardCenter());
        setBackground(BG);
        setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        setPreferredSize(new Dimension(1335, 860));
        add(header(), BorderLayout.NORTH);
        JPanel content = panel(new BorderLayout(16, 0), BG);
        content.add(boardArea(), BorderLayout.CENTER);
        content.add(sidebar(), BorderLayout.EAST);
        add(content, BorderLayout.CENTER);
        startGame(List.of(new Player("p1", "Анна"), new Player("p2", "Борис")), 7026L);
    }

    private JPanel header() {
        JPanel header = panel(new BorderLayout(16, 0), BG);
        JPanel title = verticalPanel(BG);
        title.add(label("Монополия", 32, Font.BOLD, TEXT));
        title.add(label("Локальная партия", 13, Font.PLAIN, MUTED));
        header.add(title, BorderLayout.WEST);
        JPanel settings = panel(new FlowLayout(FlowLayout.RIGHT, 15, 11), BG);
        settings.add(seedLabel);
        JButton tournament = button("Турнир из JSON", false);
        tournament.addActionListener(event -> {
            if (tournamentPanel == null) {
                tournamentPanel = new DesktopTournamentPanel();
            }
            tournamentPanel.showWindow(this);
        });
        settings.add(tournament);
        JButton newGame = button("Новая партия", true);
        newGame.addActionListener(event -> {
            botTimer.stop();
            try {
                showNewGame();
            } finally {
                updateBotControls();
            }
        });
        settings.add(newGame);
        header.add(settings, BorderLayout.EAST);
        return header;
    }

    private JPanel boardArea() {
        JPanel region = panel(new BorderLayout(0, 11), BG);
        JPanel heading = panel(new BorderLayout(), BG);
        heading.add(label("Игровое поле", 18, Font.BOLD, TEXT), BorderLayout.WEST);
        heading.add(bankLabel, BorderLayout.EAST);
        region.add(heading, BorderLayout.NORTH);
        region.add(board, BorderLayout.CENTER);
        return region;
    }

    private JPanel boardCenter() {
        JPanel center = panel(new GridBagLayout(), DesktopBoard.paper());
        center.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(DARK_TEXT, 2),
                BorderFactory.createEmptyBorder(18, 19, 18, 19)));
        GridBagConstraints position = new GridBagConstraints();
        position.gridx = 0;
        position.weightx = 1;
        position.fill = GridBagConstraints.HORIZONTAL;
        JLabel caption = label("ВЫБРАННАЯ КЛЕТКА", 11, Font.BOLD, DARK_TEXT);
        center.add(caption, position);

        JPanel details = card(new BorderLayout(0, 7));
        cellTitle.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        details.add(cellTitle, BorderLayout.NORTH);
        cellDetails.setRows(4);
        details.add(scroll(cellDetails), BorderLayout.CENTER);
        position.insets = new java.awt.Insets(8, 0, 15, 0);
        center.add(details, position);

        position.insets = new java.awt.Insets(0, 0, 5, 0);
        center.add(label("Движение от старта по часовой стрелке", 12, Font.PLAIN, DARK_TEXT), position);
        center.add(label("Фишки 1–6 соответствуют номерам игроков", 12, Font.PLAIN, DARK_TEXT), position);
        center.add(label("Г1–Г8 обозначают группы улиц", 12, Font.PLAIN, DARK_TEXT), position);
        return center;
    }

    private JPanel sidebar() {
        JPanel side = panel(new BorderLayout(0, 12), BG);
        side.setPreferredSize(new Dimension(386, 0));

        JPanel turn = card(new BorderLayout(0, 5));
        turn.add(phaseTitle, BorderLayout.NORTH);
        turnDetails.setRows(4);
        turn.add(scroll(turnDetails), BorderLayout.CENTER);
        side.add(turn, BorderLayout.NORTH);

        JPanel decisions = card(new BorderLayout(0, 9));
        decisions.add(label("Доступные действия", 16, Font.BOLD, TEXT), BorderLayout.NORTH);
        decisions.add(scroll(actions), BorderLayout.CENTER);
        toggleBots.addActionListener(event -> {
            autoPlay = !autoPlay;
            updateBotControls();
        });
        stepBot.addActionListener(event -> playBotStep());
        JComboBox<String> speed = new JComboBox<>(new String[]{"Обычно", "Быстро", "Медленно"});
        speed.setToolTipText("Скорость автоматических ходов");
        speed.getAccessibleContext().setAccessibleName("Скорость автоматических ходов");
        speed.addActionListener(event -> botTimer.setDelay(switch (speed.getSelectedIndex()) {
            case 1 -> 20;
            case 2 -> 550;
            default -> 150;
        }));
        botControls.add(toggleBots);
        botControls.add(stepBot);
        botControls.add(speed);
        decisions.add(botControls, BorderLayout.SOUTH);
        side.add(decisions, BorderLayout.CENTER);

        JPanel tabs = card(new BorderLayout(0, 12));
        tabs.setPreferredSize(new Dimension(386, 298));
        JPanel selector = panel(new GridLayout(1, 2, 6, 0), PANEL);
        JButton rosterButton = button("Игроки и имущество", true);
        JButton historyButton = button("Журнал событий", false);
        selector.add(rosterButton);
        selector.add(historyButton);
        tabs.add(selector, BorderLayout.NORTH);
        CardLayout pages = new CardLayout();
        JPanel views = panel(pages, PANEL);
        views.add(scroll(players), "players");
        views.add(scroll(journal), "journal");
        tabs.add(views, BorderLayout.CENTER);
        rosterButton.addActionListener(event -> {
            pages.show(views, "players");
            selectTab(rosterButton, historyButton);
        });
        historyButton.addActionListener(event -> {
            pages.show(views, "journal");
            selectTab(historyButton, rosterButton);
        });
        side.add(tabs, BorderLayout.SOUTH);
        return side;
    }

    private void selectTab(JButton active, JButton inactive) {
        active.setBackground(EMPHASIS);
        active.setForeground(DARK_TEXT);
        inactive.setBackground(TILE);
        inactive.setForeground(TEXT);
    }

    void startGame(List<Player> participants, long seed) {
        startGame(participants, seed, Map.of());
    }

    void startGame(List<Player> participants, long seed, Map<String, PurchaseStrategy> strategies) {
        GameEngine newGame = new GameEngine(participants, seed);
        Map<String, PurchaseStrategy> newBots = Map.copyOf(strategies);
        if (newBots.keySet().stream().anyMatch(id -> participants.stream().noneMatch(player -> player.getId().equals(id)))) {
            throw new IllegalArgumentException("Для бота нужен участник партии с таким ID");
        }
        botTimer.stop();
        autoPlay = false;
        bots = newBots;
        engine = newGame;
        snapshot = engine.getSnapshot();
        selectedCell = snapshot.game().getCurrentPlayer().getPosition();
        seedLabel.setText("Seed  " + seed);
        eventCount = 0;
        journal.setText("Партия началась. Seed " + seed + "\n");
        render();
    }

    GameSnapshot snapshot() {
        return snapshot;
    }

    void execute(GameCommand command) {
        ActionResult result = engine.execute(command);
        snapshot = result.snapshot();
        if (result.events().stream().anyMatch(event -> event instanceof GameEvent.PlayerMoved
                || event instanceof GameEvent.TurnStarted)) {
            selectedCell = snapshot.game().getCurrentPlayer().getPosition();
        }
        for (GameEvent event : result.events()) {
            journal.append(++eventCount + ". " + eventText.describe(event, snapshot.game()) + "\n");
        }
        journal.setCaretPosition(journal.getDocument().getLength());
        render();
    }

    private void render() {
        GameState game = snapshot.game();
        bankLabel.setText("Банк   ·   Дома " + game.getBank().getAvailableHouses()
                + "   ·   Отели " + game.getBank().getAvailableHotels());
        phaseTitle.setText(snapshot.phase() == TurnPhase.MORTGAGE_INHERITANCE
                ? "Полученный залог" : ConsoleText.phase(snapshot.phase()));
        turnDetails.setText(turnSummary(game));
        turnDetails.setCaretPosition(0);
        renderActions();
        updateBotControls();
        renderPlayers();
        selectCell(selectedCell);
    }

    private String turnSummary(GameState game) {
        Player current = game.getCurrentPlayer();
        StringJoiner text = new StringJoiner("\n");
        game.getWinner().ifPresentOrElse(
                winner -> text.add("Победитель — " + winner.getName()),
                () -> text.add("Ходит " + current.getName() + "  ·  " + DesktopBoard.money(current.getBalance())));
        text.add(ConsoleText.cell(game.getBoard().getCell(current.getPosition())));
        snapshot.lastRoll().ifPresent(roll -> text.add("Кубики: " + roll.first() + " + " + roll.second()
                + " = " + roll.total() + (roll.isDouble() ? " · дубль" : "")));
        if (current.isInJail()) {
            text.add("В тюрьме · попыток " + current.getJailAttempts() + " из " + Player.MAX_JAIL_ATTEMPTS);
        }
        snapshot.debt().ifPresent(debt -> text.add(ConsoleText.debt(debt, game)));
        snapshot.mortgageInheritance().ifPresent(inheritance ->
                text.add("Решение принимает " + game.getPlayer(inheritance.ownerId()).getName()));
        snapshot.auction().ifPresent(auction -> {
            text.add("Лот: " + ConsoleText.cell(game.getBoard().getCell(auction.getRequest().propertyIndex())));
            text.add(auction.getHighestBid()
                    .map(bid -> "Ставка: " + DesktopBoard.money(bid.amount()) + " · " + game.getPlayer(bid.playerId()).getName())
                    .orElse("Ставок пока нет"));
        });
        return text.toString();
    }

    private void renderActions() {
        actions.removeAll();
        String actor = automatedGameActor();
        if (actor != null && bots.containsKey(actor)) {
            actions.add(label("Решение за ботом " + snapshot.game().getPlayer(actor).getName(), 14, Font.BOLD, TEXT));
            actions.add(Box.createVerticalStrut(7));
            actions.add(label("Можно включить автоходы или сделать один шаг.", 13, Font.PLAIN, MUTED));
        }
        List<ConsoleActions.Group> groups = actor != null && bots.containsKey(actor) ? List.of()
                : turnActions.available(snapshot, actor);
        if (actor != null && !bots.containsKey(actor) && snapshot.phase() == TurnPhase.AWAITING_AUCTION) {
            actions.add(label("Сейчас торгуется " + snapshot.game().getPlayer(actor).getName(), 14, Font.BOLD, TEXT));
            actions.add(Box.createVerticalStrut(7));
        }
        for (int i = 0; i < groups.size(); i++) {
            ConsoleActions.Group group = groups.get(i);
            JButton option = button(group.label(), i == 0);
            option.setHorizontalAlignment(SwingConstants.LEFT);
            option.setAlignmentX(LEFT_ALIGNMENT);
            option.setMaximumSize(new Dimension(Integer.MAX_VALUE, option.getPreferredSize().height));
            option.setToolTipText(group.label());
            option.addActionListener(event -> choose(group));
            actions.add(option);
            actions.add(Box.createVerticalStrut(7));
        }
        if (groups.isEmpty() && snapshot.phase() == TurnPhase.GAME_OVER) {
            actions.add(label("Можно начать новую партию", 13, Font.PLAIN, MUTED));
        }
        actions.revalidate();
        actions.repaint();
    }

    private String automatedGameActor() {
        return bots.isEmpty() || snapshot.phase() == TurnPhase.GAME_OVER ? null : DecisionOrder.actor(snapshot);
    }

    private void updateBotControls() {
        String actor = automatedGameActor();
        boolean botTurn = actor != null && bots.containsKey(actor);
        botControls.setVisible(actor != null);
        toggleBots.setText(autoPlay ? "Пауза" : "Автоходы");
        stepBot.setEnabled(botTurn && !autoPlay);
        if (botTurn && autoPlay) {
            botTimer.start();
        } else {
            botTimer.stop();
        }
    }

    private void playBotStep() {
        String actor = automatedGameActor();
        if (actor == null || !bots.containsKey(actor)) {
            return;
        }
        try {
            execute(bots.get(actor).chooseCommand(snapshot, actor));
        } catch (IllegalArgumentException | IllegalStateException | ArithmeticException exception) {
            autoPlay = false;
            updateBotControls();
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Не удалось выполнить ход бота",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    @Override
    public void removeNotify() {
        botTimer.stop();
        super.removeNotify();
    }

    private void renderPlayers() {
        players.removeAll();
        GameState game = snapshot.game();
        List<Player> roster = game.getPlayers();
        for (int i = 0; i < roster.size(); i++) {
            Player player = roster.get(i);
            String id = player.getId();
            String status = game.isBankrupt(id) ? "Банкрот" : player.isInJail() ? "В тюрьме"
                    : game.getCurrentPlayer().getId().equals(id) && snapshot.phase() != TurnPhase.GAME_OVER
                    ? "Текущий ход" : "Клетка " + player.getPosition();
            JButton entry = button((i + 1) + "   " + player.getName() + "   ·   " + DesktopBoard.money(player.getBalance()), false);
            entry.setHorizontalAlignment(SwingConstants.LEFT);
            entry.setForeground(TEXT);
            entry.setToolTipText(status + " · Нажмите, чтобы открыть имущество");
            entry.getAccessibleContext().setAccessibleName(player.getName() + ", " + status + ", имущество");
            entry.setAlignmentX(LEFT_ALIGNMENT);
            entry.setMaximumSize(new Dimension(Integer.MAX_VALUE, entry.getPreferredSize().height));
            entry.addActionListener(event -> showInventory(id));
            String strategy = bots.containsKey(id) ? "   ·   " + SeatType.forStrategy(bots.get(id)) : "";
            JLabel detail = label(status + "   ·   Владений: " + game.getProperties(id).size() + strategy,
                    12, Font.PLAIN, MUTED);
            detail.setAlignmentX(LEFT_ALIGNMENT);
            players.add(entry);
            players.add(Box.createVerticalStrut(3));
            players.add(detail);
            players.add(Box.createVerticalStrut(9));
        }
        players.revalidate();
        players.repaint();
    }

    private void selectCell(int index) {
        selectedCell = index;
        GameState game = snapshot.game();
        board.show(game, index);
        Cell cell = game.getBoard().getCell(index);
        cellTitle.setText(ConsoleText.cell(cell));
        StringJoiner details = new StringJoiner("   ·   ");
        if (cell instanceof PropertyCell property) {
            details.add(game.getOwner(index).map(player -> "Владелец: " + player.getName()).orElse("Свободна"));
            details.add("Цена " + DesktopBoard.money(property.getPrice()));
            details.add(game.isMortgaged(index) ? "В залоге · выкуп " + DesktopBoard.money(property.getRedemptionCost())
                    : "Залог " + DesktopBoard.money(property.getMortgageValue()));
            if (cell instanceof Street street) {
                details.add(DesktopBoard.groupMark(street) + " · " + ConsoleText.color(street.getColorGroup()) + " группа");
                details.add(ConsoleText.level(game.getBuildingLevel(index)));
            }
        }
        game.getActivePlayers().stream().filter(player -> player.getPosition() == index)
                .forEach(player -> details.add(player.getName() + (player.isInJail() ? " (в тюрьме)" : "")));
        cellDetails.setText(details.toString());
        cellDetails.setCaretPosition(0);
    }

    private void choose(ConsoleActions.Group group) {
        ConsoleActions.Choice choice = group.choices().get(0);
        if (group.choices().size() > 1) {
            String[] options = group.choices().stream().map(ConsoleActions.Choice::label).toArray(String[]::new);
            Object selected = JOptionPane.showInputDialog(this, "Выберите вариант", group.label(),
                    JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
            if (selected == null) {
                return;
            }
            choice = group.choices().get(List.of(options).indexOf(selected));
        }
        GameCommand command = choice.command();
        if (command instanceof RaiseBidCommand bid) {
            command = bidCommand(bid);
        }
        if (command instanceof DeclareBankruptcyCommand && JOptionPane.showConfirmDialog(this,
                "Объявить банкротство игрока " + snapshot.game().getPlayer(turnActions.financialPlayer(snapshot)).getName() + "?",
                "Подтверждение банкротства", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            return;
        }
        if (command == null) {
            return;
        }
        try {
            execute(command);
        } catch (IllegalArgumentException | IllegalStateException | ArithmeticException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Действие отклонено", JOptionPane.ERROR_MESSAGE);
        }
    }

    private GameCommand bidCommand(RaiseBidCommand bid) {
        Player bidder = snapshot.game().getPlayer(bid.playerId());
        int max = bidder.getBalance();
        JSpinner amount = new JSpinner(new SpinnerNumberModel(bid.amount(), bid.amount(), max, 1));
        JPanel form = new JPanel(new GridLayout(0, 1, 0, 6));
        form.add(new JLabel(bidder.getName() + " · от " + bid.amount() + " до " + max));
        form.add(amount);
        while (JOptionPane.showConfirmDialog(this, form, "Ставка на аукционе", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                amount.commitEdit();
                return new RaiseBidCommand(bid.playerId(), (Integer) amount.getValue());
            } catch (java.text.ParseException exception) {
                JOptionPane.showMessageDialog(this, "Введите целое число в указанном диапазоне.",
                        "Некорректная ставка", JOptionPane.ERROR_MESSAGE);
            }
        }
        return null;
    }

    private void showInventory(String playerId) {
        GameState game = snapshot.game();
        Player player = game.getPlayer(playerId);
        JTextArea view = new JTextArea(12, 42);
        view.setLineWrap(true);
        view.setWrapStyleWord(true);
        view.setEditable(false);
        view.append("Баланс: " + DesktopBoard.money(player.getBalance()) + "\n");
        view.append("Позиция: " + ConsoleText.cell(game.getBoard().getCell(player.getPosition())) + "\n\n");
        List<PropertyCell> holdings = game.getProperties(playerId);
        if (holdings.isEmpty()) {
            view.append("Недвижимости нет.\n");
        }
        for (PropertyCell property : holdings) {
            int index = property.getIndex();
            view.append(ConsoleText.cell(property));
            if (property instanceof Street) {
                view.append(" · " + ConsoleText.level(game.getBuildingLevel(index)));
            }
            if (game.isMortgaged(index)) {
                view.append(" · в залоге · выкуп " + DesktopBoard.money(property.getRedemptionCost()));
            }
            view.append("\n");
        }
        for (DeckType type : DeckType.values()) {
            if (playerId.equals(snapshot.jailCardHolders().get(type))) {
                view.append("Карточка освобождения: " + ConsoleText.deck(type) + "\n");
            }
        }
        view.setCaretPosition(0);
        JOptionPane.showMessageDialog(this, new JScrollPane(view), "Имущество · " + player.getName(), JOptionPane.PLAIN_MESSAGE);
    }

    private void showNewGame() {
        JSpinner count = new JSpinner(new SpinnerNumberModel(GameState.MIN_PLAYERS, GameState.MIN_PLAYERS,
                GameState.MAX_PLAYERS, 1));
        ((JSpinner.DefaultEditor) count.getEditor()).getTextField().setEditable(false);
        JTextField seed = new JTextField("7026");
        List<JTextField> names = new ArrayList<>();
        List<JComboBox<SeatType>> seats = new ArrayList<>();
        JPanel form = new JPanel(new BorderLayout(0, 9));
        JPanel options = new JPanel(new GridLayout(0, 2, 8, 6));
        options.add(new JLabel("Число игроков"));
        options.add(count);
        options.add(new JLabel("Seed"));
        options.add(seed);
        form.add(options, BorderLayout.NORTH);
        JPanel nameFields = new JPanel(new GridLayout(0, 3, 8, 6));
        for (int i = 1; i <= GameState.MAX_PLAYERS; i++) {
            names.add(new JTextField("Игрок " + i, 16));
            JComboBox<SeatType> seat = new JComboBox<>(SeatType.values());
            seat.getAccessibleContext().setAccessibleName("Кто играет за участника " + i);
            seats.add(seat);
        }
        Runnable updateRows = () -> {
            nameFields.removeAll();
            for (int i = 0; i < (Integer) count.getValue(); i++) {
                nameFields.add(new JLabel("Имя игрока " + (i + 1)));
                nameFields.add(names.get(i));
                nameFields.add(seats.get(i));
            }
            nameFields.revalidate();
            nameFields.repaint();
            java.awt.Window window = javax.swing.SwingUtilities.getWindowAncestor(form);
            if (window != null) {
                window.pack();
            }
        };
        count.addChangeListener(event -> updateRows.run());
        updateRows.run();
        form.add(nameFields, BorderLayout.CENTER);

        while (JOptionPane.showConfirmDialog(this, form, "Настройки новой партии", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                long gameSeed = Long.parseLong(seed.getText().strip());
                List<Player> participants = new ArrayList<>();
                Map<String, PurchaseStrategy> strategies = new HashMap<>();
                for (int i = 0; i < (Integer) count.getValue(); i++) {
                    String id = "p" + (i + 1);
                    participants.add(new Player(id, names.get(i).getText().strip()));
                    SeatType seat = (SeatType) seats.get(i).getSelectedItem();
                    if (seat != SeatType.HUMAN) {
                        strategies.put(id, seat.strategy);
                    }
                }
                if (eventCount > 0 && snapshot.phase() != TurnPhase.GAME_OVER
                        && JOptionPane.showConfirmDialog(this, "Завершить текущую партию и начать новую?",
                        "Новая партия", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) != JOptionPane.YES_OPTION) {
                    return;
                }
                startGame(participants, gameSeed, strategies);
                return;
            } catch (NumberFormatException exception) {
                JOptionPane.showMessageDialog(this, "Seed должен быть целым числом типа long.", "Ошибка ввода",
                        JOptionPane.ERROR_MESSAGE);
            } catch (IllegalArgumentException exception) {
                JOptionPane.showMessageDialog(this, exception.getMessage(), "Ошибка ввода", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private enum SeatType {
        HUMAN("Человек", null),
        CAUTIOUS("Осторожный бот", PurchaseStrategy.CAUTIOUS),
        AGGRESSIVE("Агрессивный бот", PurchaseStrategy.AGGRESSIVE);

        private final String label;
        private final PurchaseStrategy strategy;

        SeatType(String label, PurchaseStrategy strategy) {
            this.label = label;
            this.strategy = strategy;
        }

        static SeatType forStrategy(PurchaseStrategy strategy) {
            return valueOf(strategy.name());
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static JPanel card(java.awt.LayoutManager layout) {
        JPanel card = panel(layout, PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(11, 12, 10, 12)));
        return card;
    }

    private static JPanel verticalPanel(Color background) {
        JPanel panel = panel(null, background);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }
}

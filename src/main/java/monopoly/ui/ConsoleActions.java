package monopoly.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import monopoly.command.BuildCommand;
import monopoly.command.BuyPropertyCommand;
import monopoly.command.DeclareBankruptcyCommand;
import monopoly.command.DeclinePurchaseCommand;
import monopoly.command.EndTurnCommand;
import monopoly.command.GameCommand;
import monopoly.command.KeepInheritedMortgageCommand;
import monopoly.command.MortgageCommand;
import monopoly.command.PayJailFineCommand;
import monopoly.command.RaiseBidCommand;
import monopoly.command.RedeemMortgageCommand;
import monopoly.command.RollDiceCommand;
import monopoly.command.SellAllBuildingsCommand;
import monopoly.command.SellBuildingCommand;
import monopoly.command.UseJailCardCommand;
import monopoly.command.WithdrawFromAuctionCommand;
import monopoly.engine.GameSnapshot;
import monopoly.model.Auction;
import monopoly.model.ColorGroup;
import monopoly.model.DeckType;
import monopoly.model.GameState;
import monopoly.model.MortgageInheritance;
import monopoly.model.Player;
import monopoly.model.PropertyCell;
import monopoly.model.Street;
import monopoly.state.TurnPhase;

/** Строит доступное меню по снимку, используя проверки неизменяемой модели. */
final class ConsoleActions {
    record Choice(String label, GameCommand command) { }
    record Group(String label, List<Choice> choices) {
        Group {
            choices = List.copyOf(choices);
        }
    }

    List<Group> available(GameSnapshot snapshot) {
        List<Group> groups = new ArrayList<>();
        GameState game = snapshot.game();
        Player player = game.getCurrentPlayer();
        TurnPhase phase = snapshot.phase();
        if (phase == TurnPhase.AWAITING_ROLL) {
            if (!player.isInJail() || player.getJailAttempts() < Player.MAX_JAIL_ATTEMPTS) {
                add(groups, "Бросить кубики", new RollDiceCommand());
            }
            if (player.isInJail() && player.getBalance() >= Player.JAIL_FINE) {
                add(groups, "Выйти из тюрьмы за " + Player.JAIL_FINE, new PayJailFineCommand());
            }
            if (player.isInJail()) {
                for (DeckType type : DeckType.values()) {
                    if (player.getId().equals(snapshot.jailCardHolders().get(type))) {
                        add(groups, "Освободиться карточкой — " + ConsoleText.deck(type), new UseJailCardCommand(type));
                    }
                }
            }
        }
        if (phase == TurnPhase.TURN_END
                || (phase == TurnPhase.AWAITING_DECISION && snapshot.consecutiveDoubles() == 0)) {
            add(groups, "Завершить ход", new EndTurnCommand());
        }
        if (phase == TurnPhase.AWAITING_DECISION && snapshot.consecutiveDoubles() > 0) {
            add(groups, "Дополнительный бросок", new RollDiceCommand());
        }
        if (phase == TurnPhase.AWAITING_PURCHASE) {
            PropertyCell property = (PropertyCell) game.getBoard().getCell(player.getPosition());
            if (player.getBalance() >= property.getPrice()) {
                add(groups, "Купить " + ConsoleText.cell(property) + " за " + property.getPrice(), new BuyPropertyCommand());
            }
            add(groups, "Отказаться от покупки и открыть аукцион", new DeclinePurchaseCommand());
        }
        if (phase == TurnPhase.AWAITING_AUCTION) {
            auctionGroups(snapshot, groups);
        }
        if (phase == TurnPhase.DEBT) {
            add(groups, "Объявить банкротство должника", new DeclareBankruptcyCommand());
        }
        if (phase == TurnPhase.MORTGAGE_INHERITANCE) {
            MortgageInheritance inheritance = snapshot.mortgageInheritance().orElseThrow();
            int index = inheritance.propertyIndices().get(0);
            PropertyCell property = (PropertyCell) game.getBoard().getCell(index);
            add(groups, "Сохранить залог " + ConsoleText.cell(property) + ", проценты " + property.getMortgageInterest(),
                    new KeepInheritedMortgageCommand(index));
            if (game.getPlayer(inheritance.ownerId()).getBalance() >= property.getRedemptionCost()) {
                add(groups, "Выкупить полученный залог " + ConsoleText.cell(property) + " за " + property.getRedemptionCost(),
                        new RedeemMortgageCommand(index));
            }
        }
        boolean management = phase == TurnPhase.AWAITING_ROLL || phase == TurnPhase.AWAITING_DECISION
                || phase == TurnPhase.AWAITING_PURCHASE || phase == TurnPhase.TURN_END;
        if (management || phase == TurnPhase.DEBT || phase == TurnPhase.MORTGAGE_INHERITANCE) {
            propertyGroups(snapshot, groups, management);
        }
        return List.copyOf(groups);
    }

    String financialPlayer(GameSnapshot snapshot) {
        if (snapshot.debt().isPresent()) {
            return snapshot.debt().orElseThrow().debtorId();
        }
        return snapshot.mortgageInheritance().map(MortgageInheritance::ownerId)
                .orElse(snapshot.game().getCurrentPlayer().getId());
    }

    private void auctionGroups(GameSnapshot snapshot, List<Group> groups) {
        Auction auction = snapshot.auction().orElseThrow();
        GameState game = snapshot.game();
        long minimum = auction.getHighestBid().map(bid -> (long) bid.amount() + 1).orElse((long) Auction.MINIMUM_OPENING_BID);
        List<Choice> bids = new ArrayList<>();
        List<Choice> exits = new ArrayList<>();
        for (String id : auction.getActiveParticipants()) {
            Player bidder = game.getPlayer(id);
            if (minimum <= bidder.getBalance()) {
                bids.add(new Choice(ConsoleText.player(game, id) + ", от " + minimum + " до " + bidder.getBalance(),
                        new RaiseBidCommand(id, (int) minimum)));
            }
            if (auction.getHighestBid().filter(bid -> bid.playerId().equals(id)).isEmpty()) {
                exits.add(new Choice(ConsoleText.player(game, id), new WithdrawFromAuctionCommand(id)));
            }
        }
        add(groups, "Повысить ставку", bids);
        add(groups, "Выйти из аукциона", exits);
    }

    private void propertyGroups(GameSnapshot snapshot, List<Group> groups, boolean purchasesAllowed) {
        GameState game = snapshot.game().withCurrentPlayerId(financialPlayer(snapshot));
        List<Choice> build = new ArrayList<>();
        List<Choice> sell = new ArrayList<>();
        List<Choice> sellAll = new ArrayList<>();
        List<Choice> mortgage = new ArrayList<>();
        List<Choice> redeem = new ArrayList<>();
        for (PropertyCell property : game.getProperties(game.getCurrentPlayer().getId())) {
            int index = property.getIndex();
            String label = ConsoleText.cell(property);
            if (property instanceof Street street) {
                if (purchasesAllowed) {
                    candidate(build, label + ", " + ConsoleText.level(game.getBuildingLevel(index) + 1)
                                    + ", цена " + street.getColorGroup().getBuildingCost(),
                            new BuildCommand(index), () -> game.withBuilding(index));
                }
                candidate(sell, label + ", " + ConsoleText.level(game.getBuildingLevel(index))
                                + ", выплата " + street.getColorGroup().getBuildingCost() / 2,
                        new SellBuildingCommand(index), () -> game.withSoldBuilding(index));
            }
            candidate(mortgage, label + ", получить " + property.getMortgageValue(),
                    new MortgageCommand(index), () -> game.withMortgage(index));
            if (purchasesAllowed) {
                candidate(redeem, label + ", заплатить " + property.getRedemptionCost(),
                        new RedeemMortgageCommand(index), () -> game.withRedeemedMortgage(index));
            }
        }
        for (ColorGroup color : ColorGroup.values()) {
            candidate(sellAll, ConsoleText.color(color) + " группа", new SellAllBuildingsCommand(color),
                    () -> game.withAllBuildingsSold(color));
        }
        add(groups, "Построить дом или отель", build);
        add(groups, "Продать одно здание", sell);
        add(groups, "Продать все здания группы", sellAll);
        add(groups, "Заложить недвижимость", mortgage);
        add(groups, "Выкупить залог", redeem);
    }

    private void candidate(List<Choice> choices, String label, GameCommand command, Supplier<GameState> preview) {
        try {
            preview.get();
            choices.add(new Choice(label, command));
        } catch (IllegalArgumentException | IllegalStateException | IndexOutOfBoundsException | ArithmeticException exception) {
            // Проверка создаёт отдельный снимок. Действительная партия и генератор не затрагиваются.
        }
    }

    private void add(List<Group> groups, String label, GameCommand command) {
        add(groups, label, List.of(new Choice(label, command)));
    }

    private void add(List<Group> groups, String label, List<Choice> choices) {
        if (!choices.isEmpty()) {
            String title = choices.size() == 1 && !choices.get(0).label().equals(label)
                    ? label + " — " + choices.get(0).label() : label;
            groups.add(new Group(title, choices));
        }
    }
}

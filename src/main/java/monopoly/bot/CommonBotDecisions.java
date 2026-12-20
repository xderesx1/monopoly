package monopoly.bot;

import java.util.Comparator;
import monopoly.command.GameCommand;
import monopoly.command.finance.DeclareBankruptcyCommand;
import monopoly.command.finance.KeepInheritedMortgageCommand;
import monopoly.command.finance.MortgageCommand;
import monopoly.command.finance.RedeemMortgageCommand;
import monopoly.command.property.BuildCommand;
import monopoly.command.property.SellAllBuildingsCommand;
import monopoly.command.turn.EndTurnCommand;
import monopoly.command.turn.RollDiceCommand;
import monopoly.command.turn.UseJailCardCommand;
import monopoly.engine.GameSnapshot;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.card.DeckType;
import monopoly.model.finance.MortgageInheritance;
import monopoly.model.property.ColorGroup;
import monopoly.model.property.PropertyCell;
import monopoly.model.property.Street;

/** Общие решения, которые не зависят от правил покупки и торга. */
final class CommonBotDecisions {
    private static final int BUILDING_RESERVE = 200;
    private static final int REDEMPTION_RESERVE = 300;

    private CommonBotDecisions() {
    }

    static GameCommand chooseCommand(GameSnapshot snapshot, String playerId) {
        GameState game = snapshot.game();
        return switch (snapshot.phase()) {
            case AWAITING_ROLL -> {
                requireActor(playerId, game.getCurrentPlayer().getId());
                yield chooseRoll(snapshot);
            }
            case TURN_END -> {
                requireActor(playerId, game.getCurrentPlayer().getId());
                yield new EndTurnCommand();
            }
            case DEBT -> {
                requireActor(playerId, snapshot.debt().orElseThrow().debtorId());
                yield raiseMoneyOrBankrupt(game, playerId);
            }
            case MORTGAGE_INHERITANCE -> chooseInheritance(snapshot, playerId);
            default -> throw new IllegalStateException("Нет решения бота в фазе " + snapshot.phase());
        };
    }

    private static GameCommand chooseRoll(GameSnapshot snapshot) {
        Player player = snapshot.game().getCurrentPlayer();
        if (player.isInJail()) {
            for (DeckType type : DeckType.values()) {
                if (player.getId().equals(snapshot.jailCardHolders().get(type))) {
                    return new UseJailCardCommand(type);
                }
            }
        }
        return investOrRoll(snapshot.game(), player);
    }

    private static GameCommand investOrRoll(GameState game, Player player) {
        int balance = player.getBalance();
        for (PropertyCell property : game.getProperties(player.getId())) {
            if (game.isMortgaged(property.getIndex()) && balance - REDEMPTION_RESERVE >= property.getRedemptionCost()) {
                return new RedeemMortgageCommand(property.getIndex());
            }
        }
        for (ColorGroup color : ColorGroup.values()) {
            if (balance - BUILDING_RESERVE < color.getBuildingCost() || !game.hasMonopoly(player.getId(), color)) {
                continue;
            }
            var streets = game.getStreets(color);
            if (streets.stream().anyMatch(street -> game.isMortgaged(street.getIndex()))) {
                continue;
            }
            Street street = streets.stream()
                    .min(Comparator.comparingInt(cell -> game.getBuildingLevel(cell.getIndex())))
                    .orElseThrow();
            int level = game.getBuildingLevel(street.getIndex());
            if ((level < 4 && game.getBank().getAvailableHouses() > 0)
                    || (level == 4 && game.getBank().getAvailableHotels() > 0)) {
                return new BuildCommand(street.getIndex());
            }
        }
        // Если игрок в тюрьме без карточки, бросок служит попыткой выбросить дубль.
        return new RollDiceCommand();
    }

    private static GameCommand raiseMoneyOrBankrupt(GameState game, String playerId) {
        for (ColorGroup color : ColorGroup.values()) {
            if (game.hasMonopoly(playerId, color) && game.getStreets(color).stream()
                    .anyMatch(street -> game.getBuildingLevel(street.getIndex()) > 0)) {
                return new SellAllBuildingsCommand(color);
            }
        }
        return game.getProperties(playerId).stream()
                .filter(property -> !game.isMortgaged(property.getIndex()))
                .max(Comparator.comparingInt(PropertyCell::getMortgageValue))
                .<GameCommand>map(property -> new MortgageCommand(property.getIndex()))
                .orElseGet(DeclareBankruptcyCommand::new);
    }

    private static GameCommand chooseInheritance(GameSnapshot snapshot, String playerId) {
        GameState game = snapshot.game();
        MortgageInheritance inheritance = snapshot.mortgageInheritance().orElseThrow();
        requireActor(playerId, inheritance.ownerId());
        int index = inheritance.propertyIndices().get(0);
        PropertyCell property = (PropertyCell) game.getBoard().getCell(index);
        return game.getPlayer(playerId).getBalance() >= property.getRedemptionCost()
                ? new RedeemMortgageCommand(index) : new KeepInheritedMortgageCommand(index);
    }

    static void requireActor(String actualId, String expectedId) {
        if (!expectedId.equals(actualId)) {
            throw new IllegalArgumentException("Решение должен принять игрок " + expectedId);
        }
    }
}

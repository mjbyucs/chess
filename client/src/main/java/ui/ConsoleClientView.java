package ui;

import chess.ChessGame;
import chess.ChessMove;
import chess.ChessPosition;
import controller.MenuItem;
import model.GameData;
import model.GameList;
import model.GameListEntry;
import model.UserStatus;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Scanner;

public class ConsoleClientView implements ClientView {
    private final Scanner scanner;
    private final BoardRenderer boardRenderer;
    private UserStatus lastStatus = UserStatus.SIGNED_OUT;
    private boolean promptJustDisplayed = false;

    public ConsoleClientView(Scanner scanner, BoardRenderer boardRenderer) {
        this.scanner = scanner;
        this.boardRenderer = boardRenderer;
    }

    @Override
    public void displayWelcomeMessage() {
        System.out.println("Welcome to Chess. Type 'help' to get started.");
    }

    @Override
    public String getUserRequest() {
        return scanner.hasNextLine() ? scanner.nextLine() : null;
    }

    @Override
    public void setCurrentUserStatus(UserStatus status) {
        lastStatus = status;
    }

    @Override
    public void displayMenu(List<MenuItem> menuItems) {
        StringBuilder builder = new StringBuilder();
        for (var menuItem : menuItems) {
            builder.append(String.format("  %s%s%s - %s\n",
                    EscapeSequences.SET_TEXT_COLOR_GREEN, menuItem.cmd(),
                    EscapeSequences.RESET_TEXT_COLOR, menuItem.description()));
        }
        //noinspection JavaPrintToLogpoint
        System.out.println(builder);
        promptJustDisplayed = false;
    }

    @Override
    public void displayPrompt(UserStatus userStatus) {
        if (!promptJustDisplayed || userStatus != lastStatus) {
            String promptStatus = switch (userStatus) {
                case PLAYING_GAME -> "PLAYING";
                case OBSERVING_GAME -> "OBSERVING";
                case SIGNED_IN -> "LOGGED IN";
                case SIGNED_OUT -> "LOGGED OUT";
                case GAME_COMPLETE -> "GAME OVER";
            };
            System.out.print("\n[" + promptStatus + "] >>> ");
            promptJustDisplayed = true;
            lastStatus = userStatus;
        }
    }

    private void displayOnPreviousLine(String message) {
//        String output = String.format("%s%s\r%s%s%s",
//                EscapeSequences.SAVE_CURSOR, EscapeSequences.CURSOR_UP_ONE,
//                EscapeSequences.ERASE_LINE, message,
//                EscapeSequences.RESTORE_CURSOR);
//        System.out.print(output);
        System.out.println();
        System.out.println(message);
        promptJustDisplayed = false;
        displayPrompt(lastStatus);
    }

    @Override
    public void displayMessage(String message) {
        displayOnPreviousLine(message);
    }

    @Override
    public void displayErrorMessage(String message) {
        displayOnPreviousLine(String.format("%s%s%s", EscapeSequences.SET_TEXT_COLOR_RED,
                                            message, EscapeSequences.RESET_TEXT_COLOR));
    }

    @Override
    public void displayChessBoard(GameData gameData, ChessGame.TeamColor perspective, int gameId) {
        displayChessBoard(gameData, perspective, gameId, null);
    }

    @Override
    public void displayChessBoard(GameData gameData, ChessGame.TeamColor perspective, int gameId,
                                  ChessPosition optionPosition) {
        if (gameData != null && perspective != null) {
            List<ChessPosition> movePositions = new ArrayList<>();
            if (optionPosition != null) {
                Collection<ChessMove> moves = gameData.game().validMoves(optionPosition);
                if (moves == null) {
                    throw new IllegalArgumentException("Position does not produce valid moves.");
                }
                for (var move : gameData.game().validMoves(optionPosition)) {
                    movePositions.add(move.getEndPosition());
                }
            }
            boardRenderer.renderChessBoard(gameData, perspective, mapInternalGameIdToViewId(gameId),
                                            optionPosition, movePositions);
            promptJustDisplayed = false;
        }
    }

    @Override
    public void displayGameList(GameList games) {
        if (games.isEmpty()) {
            System.out.println("No games have been created yet.");
            promptJustDisplayed = false;
        }
        else {
            for (int i = 0; i < games.size(); i++) {
                GameListEntry gameItem = games.get(i);
                System.out.printf("  %2d. %-20sWhite: %-16sBlack: %-16s%s\n",
                        mapInternalGameIdToViewId(i),
                        gameItem.gameName(),
                        playerName(gameItem.whiteUsername()),
                        playerName(gameItem.blackUsername()),
                        gameItem.status());
            }
            promptJustDisplayed = false;
        }
    }

    @Override
    public int mapInternalGameIdToViewId(int gameId) {
        return gameId + 1;
    }

    @Override
    public int mapViewGameIdToInternalId(int gameId) {
        return gameId - 1;
    }

    private String playerName(String playerName) {
        return playerName == null ? "-" : playerName;
    }
}

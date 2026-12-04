package controller;

import chess.ChessMove;
import chess.ChessPosition;
import chess.InvalidMoveException;
import client.ResponseException;
import client.SessionService;
import model.GameList;
import model.UserStatus;
import ui.ClientView;

import java.util.*;


public class GameController {
    private static final String CMD_HELP = "help";
    private static final String CMD_QUIT = "quit";
    private static final String CMD_REGISTER = "register";
    private static final String CMD_LOGIN = "login";
    private static final String CMD_LOGOUT = "logout";
    private static final String CMD_CREATE = "create";
    private static final String CMD_LIST = "list";
    private static final String CMD_JOIN = "join";
    private static final String CMD_OBSERVE = "observe";
    private static final String CMD_MOVE = "move";
    private static final String CMD_REDRAW = "redraw";
    private static final String CMD_SHOW = "show";
    private static final String CMD_RESIGN = "resign";
    private static final String CMD_LEAVE = "leave";
    private static final String CLARIFICATION = "clarification";

    private static final Map<String, MenuItem> ALL_MENU_ITEMS = Map.ofEntries(
            Map.entry(CMD_HELP, new MenuItem(CMD_HELP, "with possible commands")),
            Map.entry(CMD_QUIT, new MenuItem(CMD_QUIT, "playing chess")),
            Map.entry(CMD_REGISTER, new MenuItem(CMD_REGISTER + " <USERNAME> <PASSWORD> <EMAIL>",
                                        "to create an account")),
            Map.entry(CMD_LOGIN, new MenuItem(CMD_LOGIN + " <USERNAME> <PASSWORD>", "to play chess")),
            Map.entry(CMD_LOGOUT, new MenuItem(CMD_LOGOUT, "when you are done")),
            Map.entry(CMD_CREATE, new MenuItem(CMD_CREATE + " <NAME>", "a game")),
            Map.entry(CMD_LIST, new MenuItem(CMD_LIST, "games")),
            Map.entry(CMD_JOIN, new MenuItem(CMD_JOIN + " <ID> [WHITE|BLACK]", "a game")),
            Map.entry(CMD_OBSERVE, new MenuItem(CMD_OBSERVE + " <ID>", "a game")),
            Map.entry(CMD_MOVE, new MenuItem(CMD_MOVE + " <FROM> <TO>", "make a move in the game")),
            Map.entry(CMD_REDRAW, new MenuItem(CMD_REDRAW, "redraw the chess board")),
            Map.entry(CMD_SHOW, new MenuItem(CMD_SHOW + " <POSITION>",
                                    "highlight all legal moves for a piece at a given position")),
            Map.entry(CMD_RESIGN, new MenuItem(CMD_RESIGN, "resign and forfeit the game")),
            Map.entry(CMD_LEAVE, new MenuItem(CMD_LEAVE, "stop playing or observing the game")),
            Map.entry(CLARIFICATION, new MenuItem("\nPOSITION (incl. FROM/TO) is entered as <file><rank>",
                                         "e.g., 'c2"))
    );

    private static final List<String> SIGNED_OUT_COMMANDS = List.of(CMD_REGISTER, CMD_LOGIN, CMD_HELP, CMD_QUIT);
    private static final List<String> SIGNED_IN_COMMANDS = List.of(CMD_LOGOUT, CMD_CREATE, CMD_LIST, CMD_OBSERVE,
                                                                    CMD_JOIN, CMD_HELP, CMD_QUIT);
    private static final List<String> PLAYING_GAME_COMMANDS = List.of(CMD_MOVE, CMD_RESIGN, CMD_SHOW, CMD_REDRAW,
                                                                    CMD_LEAVE, CMD_HELP, CMD_QUIT);
    private static final List<String> OBSERVING_GAME_COMMANDS = List.of(CMD_REDRAW, CMD_LEAVE, CMD_HELP, CMD_QUIT);

    private final ClientView clientView;
    private final SessionService sessionService;
    private List<MenuItem> menuItems;
    private List<String> validCommands;

    public GameController(ClientView clientView, SessionService sessionService) {
        this.clientView = clientView;
        this.sessionService = sessionService;
        setMenuByUserStatus();
    }

    private void setMenuByUserStatus() {
        UserStatus curStatus = sessionService.getUserStatus();
        boolean includeClarification = curStatus == UserStatus.PLAYING_GAME;
        validCommands = switch(curStatus) {
            case PLAYING_GAME -> PLAYING_GAME_COMMANDS;
            case OBSERVING_GAME, GAME_COMPLETE -> OBSERVING_GAME_COMMANDS;
            case SIGNED_IN -> SIGNED_IN_COMMANDS;
            case SIGNED_OUT -> SIGNED_OUT_COMMANDS;
        };

        menuItems = new ArrayList<>();
        for (String cmd : validCommands) {
            menuItems.add(ALL_MENU_ITEMS.get(cmd));
        }
        if (includeClarification) {
            menuItems.add(ALL_MENU_ITEMS.get(CLARIFICATION));
        }
    }

    public void runGame() {
        boolean isSessionActive = true;
        clientView.displayWelcomeMessage();
        while (isSessionActive) {
            setMenuByUserStatus();
            clientView.displayPrompt(sessionService.getUserStatus());
            String input = clientView.getUserRequest();
            if (input == null) {
                // treat EOF as signal to quit
                input = CMD_QUIT;
            }

            String[] command = parseInput(input);
            if (command.length > 0 && validCommands.contains(command[0])) {
                isSessionActive = executeCommand(command);
            }
            else {
                clientView.displayErrorMessage("You didn't enter a valid command. The valid commands are:");
                clientView.displayMenu(menuItems);
            }
        }
    }

    private boolean executeCommand(String[] command) {
        switch(command[0]) {
            case CMD_HELP -> clientView.displayMenu(menuItems);
            case CMD_QUIT -> {
                executeLogoutCmd(new String[]{CMD_LOGOUT});
                clientView.displayMessage("Thanks for playing!\n");
                return false;
            }
            case CMD_REGISTER -> executeRegisterCmd(command);
            case CMD_LOGIN -> executeLoginCmd(command);
            case CMD_LOGOUT -> executeLogoutCmd(command);
            case CMD_CREATE -> executeCreateGameCmd(command);
            case CMD_LIST -> executeListGameCmd(command);
            case CMD_OBSERVE -> executeObserveGameCmd(command);
            case CMD_JOIN -> executeJoinGameCmd(command);
            case CMD_MOVE -> executeMoveCmd(command);
            case CMD_REDRAW -> executeRedrawCmd(command);
            case CMD_SHOW -> executeShowMovesCmd(command);
            case CMD_RESIGN -> executeResignCmd(command);
            case CMD_LEAVE -> executeLeaveCmd(command);
        }
        return true;
    }

    private String[] parseInput(String input) {
        String trimmed = input.strip();
        return trimmed.isEmpty() ? new String[0] : trimmed.split("\\s+");
    }

    private void executeRegisterCmd(String[] command) {
        if (command.length != 4) {
            clientView.displayErrorMessage("Invalid parameters for 'register'. Supply USERNAME, PASSWORD, and EMAIL.");
        }
        else {
            try {
                sessionService.registerUser(command[1], command[2], command[3]);
            }
            catch (ResponseException ex) {
                displayCommandError("Registration failed.", ex);
            }
        }
    }

    private void executeLoginCmd(String[] command) {
        if (command.length != 3) {
            clientView.displayErrorMessage("Invalid parameters for 'login'. Supply USERNAME, PASSWORD.");
        }
        else {
            try {
                sessionService.loginUser(command[1], command[2]);
            }
            catch (ResponseException ex) {
                displayCommandError("Login failed.", ex);
            }
        }
    }

    private void executeLogoutCmd(String[] command) {
        if (command.length != 1) {
            clientView.displayErrorMessage("'logout' does not take additional parameters. Did you intend to logout?");
        }
        else {
            try {
                sessionService.logoutUser();
            }
            catch (ResponseException ex) {
                displayCommandError("Logout failed.", ex);
            }
        }
    }

    private void executeCreateGameCmd(String[] command) {
        if (command.length < 2) {
            clientView.displayErrorMessage("Invalid parameters for 'create'. Supply game NAME.");
        }
        else {
            try {
                String gameName = String.join(" ", Arrays.copyOfRange(command, 1, command.length));
                int gameId = sessionService.createGame(gameName);
                clientView.displayMessage("Game '" + gameName + "' successfully created. It is game number " +
                                            clientView.mapInternalGameIdToViewId(gameId) + " if you'd like to join it.");
            }
            catch (ResponseException ex) {
                displayCommandError("Create game failed.", ex);
            }
        }
    }

    private void executeListGameCmd(String[] command) {
        if (command.length != 1) {
            clientView.displayErrorMessage("'list' does not take additional parameters. Did you intend to list games?");
        }
        else {
            try {
                GameList games = sessionService.listGames();
                clientView.displayGameList(games);
            }
            catch (ResponseException ex) {
                displayCommandError("List games failed.", ex);
            }
        }
    }

    private void executeObserveGameCmd(String[] command) {
        if (command.length != 2) {
            clientView.displayErrorMessage("Invalid parameters for 'observe'. Supply game ID.");
        }
        else {
            try {
                int gameId = clientView.mapViewGameIdToInternalId(Integer.parseInt(command[1]));
                sessionService.observeGame(gameId);
                clientView.displayMessage("You are successfully watching game " + command[1] + ".");
            }
            catch (NumberFormatException nfex) {
                clientView.displayErrorMessage("Game ID must be a valid integer.");
            }
            catch (ResponseException ex) {
                displayCommandError("Observe game failed.", ex);
            }
        }
    }

    private void executeJoinGameCmd(String[] command) {
        if (command.length != 3 || !Set.of("WHITE", "BLACK").contains(command[2].toUpperCase())) {
            clientView.displayErrorMessage("Invalid parameters for 'join'. Supply game ID and COLOR [WHITE|BLACK].");
        }
        else {
            try {
                int gameId = clientView.mapViewGameIdToInternalId(Integer.parseInt(command[1]));
                String playerColor = command[2].toUpperCase();
                sessionService.joinGame(gameId, playerColor);
                clientView.displayMessage("Game successfully joined. You are the " + playerColor + " player");
            }
            catch (NumberFormatException nfex) {
                clientView.displayErrorMessage("Game ID must be a valid integer.");
            }
            catch (ResponseException ex) {
                displayCommandError("Join game failed.", ex);
            }
        }
    }

    private record MovePositions(ChessPosition start, ChessPosition end) {}

    private void executeMoveCmd(String[] command) {
        if (sessionService.getPerspective() != sessionService.getGameData().game().getWhoseMove()) {
            clientView.displayErrorMessage("You must wait for your opponent to move.");
        }
        else if (command.length < 2 || command.length > 3) {
            clientView.displayErrorMessage("Invalid parameters for 'move'. " +
                                            "Supply two board position arguments (e.g., c2 c3).");
        }
        else {
            MovePositions movePositions;
            try {
                movePositions = parseMove(command);
                if (sessionService.getGameData().game().getBoard().getPiece(movePositions.start()) == null) {
                    throw new InvalidMoveException("No piece at position " +
                            positionToAlgebraicLocation(movePositions.start()));
                }
            } catch (InvalidMoveException ex) {
                clientView.displayErrorMessage(ex.getMessage());
                return;
            }
            try {
                ChessMove chessMove = new ChessMove(movePositions.start(), movePositions.end());
                sessionService.makeMove(chessMove);
            } catch (ResponseException e) {
                if (e.code() == ResponseException.Code.ClientError) {
                    clientView.displayErrorMessage(String.format("Invalid move request. [%s %s]",
                                    positionToAlgebraicLocation(movePositions.start()),
                                    positionToAlgebraicLocation(movePositions.end())));
                }
                else {
                    clientView.displayErrorMessage("Problem communicating with the server.");
                }
            }
        }
    }

    private String positionToAlgebraicLocation(ChessPosition pos) {
        return String.format("%c%d", ('a' + pos.getColumn() - 1), pos.getRow());
    }

    private void executeRedrawCmd(String[] command) {
        if (command.length != 1) {
            clientView.displayErrorMessage("'redraw' does not take additional parameters." +
                                            " Did you intend to redraw the board?");
        }
        else {
            clientView.displayChessBoard(sessionService.getGameData(), sessionService.getPerspective(),
                                         sessionService.getLocalGameNumber());
        }
    }

    private void executeShowMovesCmd(String[] command) {
        if (command.length != 2) {
            clientView.displayErrorMessage("Invalid parameters for 'show'. Supply a board position (e.g., a4)");
        }
        else {
            try {
                ChessPosition targetPos = parsePosition(command[1]);
                if (sessionService.getGameData().game().getBoard().getPiece(targetPos) == null) {
                    throw new InvalidMoveException("No piece at position " + command[1]);
                }
                clientView.displayChessBoard(sessionService.getGameData(), sessionService.getPerspective(),
                                             sessionService.getLocalGameNumber(), targetPos);
            } catch (InvalidMoveException ex) {
                clientView.displayErrorMessage(ex.getMessage());
            }
        }
    }

    private void executeResignCmd(String[] command) {
        if (command.length != 1) {
            clientView.displayErrorMessage("'resign' does not take additional parameters." +
                                            " Did you intend to resign from the game?");
        }
        else {
            try {
                sessionService.resignGame();
            } catch (ResponseException ex) {
                displayCommandError("Error resigning from game.", ex);
            }
        }
    }

    private void executeLeaveCmd(String[] command) {
        if (command.length != 1) {
            clientView.displayErrorMessage("'leave' does not take additional parameters." +
                                            " Did you intend to leave the game?");
        }
        else {
            try {
                sessionService.leaveGame();
            } catch (ResponseException ex) {
                displayCommandError("Error leaving game.", ex);
            }
        }
    }

    private MovePositions parseMove(String[] command) throws InvalidMoveException {
        if (command.length == 2) {
            if (command[1].length() != 4) {
                throw new InvalidMoveException("Move must be two positions, " +
                                               "each a letter (a-h) followed by a number (1-8)");
            }
            // this is a concatenated move request
            return new MovePositions(parsePosition(command[1].substring(0, 2)),
                                    parsePosition(command[1].substring(2, 4)));
        }
        else {
            return new MovePositions(parsePosition(command[1]), parsePosition(command[2]));
        }
    }

    private ChessPosition parsePosition(String posString) throws InvalidMoveException {
        if (posString.length() != 2) {
            throw new InvalidMoveException("Position must be a letter (a-h) followed by a number (1-8)");
        }
        int col = Character.toLowerCase(posString.charAt(0)) - 'a' + 1;
        int row = posString.charAt(1) - '0';

        if (col < 1 || col > 8) {
            throw new InvalidMoveException("Board file value must be 'a-h'.");
        }
        if (row < 1 || row > 8) {
            throw new InvalidMoveException("Board rank value must be '1-8'.");
        }
        return new ChessPosition(row, col);
    }

    private void displayCommandError(String message, ResponseException ex) {
        clientView.displayErrorMessage(String.format("%s %s", message,
                ex.getMessage() == null ? "" : ex.getMessage()));

    }
}

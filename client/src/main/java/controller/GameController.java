package controller;

import client.ResponseException;
import client.SessionService;
import model.GameList;
import model.SessionState;
import ui.ClientView;

import java.util.*;

public class GameController {
    private static final Map<String, MenuItem> ALL_MENU_ITEMS = Map.ofEntries(
            Map.entry("help", new MenuItem("help", "with possible commands")),
            Map.entry("quit", new MenuItem("quit", "playing chess")),
            Map.entry("register", new MenuItem("register <USERNAME> <PASSWORD> <EMAIL>",
                                        "to create an account")),
            Map.entry("login", new MenuItem("login <USERNAME> <PASSWORD>", "to play chess")),
            Map.entry("logout", new MenuItem("logout", "when you are done")),
            Map.entry("create", new MenuItem("create <NAME>", "a game")),
            Map.entry("list", new MenuItem("list", "games")),
            Map.entry("join", new MenuItem("join <ID> [WHITE|BLACK]", "a game")),
            Map.entry("observe", new MenuItem("observe <ID>", "a game")),
            Map.entry("move", new MenuItem("move <FROM> <TO>", "make a move in the game")),
            Map.entry("redraw", new MenuItem("redraw", "redraw the chess board")),
            Map.entry("show", new MenuItem("show <POSITION>",
                                    "highlight all legal moves for a piece at a given position")),
            Map.entry("resign", new MenuItem("resign", "resign and forfeit the game")),
            Map.entry("leave", new MenuItem("leave", "stop playing and leave the game")),
            Map.entry("clarification", new MenuItem("\nPOSITION (incl. FROM/TO) is entered as <file><rank>",
                                         "e.g., 'c2"))
    );

    private static final List<String> SIGNED_OUT_COMMANDS = List.of("register", "login", "help", "quit");
    private static final List<String> SIGNED_IN_COMMANDS = List.of("logout", "create", "list", "observe",
                                                                    "join", "help", "quit");
    private static final List<String> PLAYING_GAME_COMMANDS = List.of("move", "resign", "show", "redraw",
                                                                    "leave", "help", "quit");
    private static final List<String> OBSERVING_GAME_COMMANDS = List.of("redraw", "leave", "help", "quit");

    private final ClientView clientView;
    private final SessionService sessionService;
    private SessionState.UserStatus currentStatus;
    private String promptStatus;
    private List<MenuItem> menuItems;
    private List<String> validCommands;

    public GameController(ClientView clientView, SessionService sessionService) {
        this.clientView = clientView;
        this.sessionService = sessionService;
        this.currentStatus = null;
        setMenuByUserStatus();
    }

    private void setMenuByUserStatus() {
        SessionState.UserStatus curStatus = sessionService.getUserStatus();
        if (curStatus != currentStatus) {
            currentStatus = curStatus;
            boolean includeClarification = false;
            switch (currentStatus) {
                case PLAYING_GAME -> {
                    promptStatus = "PLAYING";
                    validCommands = PLAYING_GAME_COMMANDS;
                    includeClarification = true;
                }
                case OBSERVING_GAME -> {
                    promptStatus = "OBSERVING";
                    validCommands = OBSERVING_GAME_COMMANDS;
                }
                case SIGNED_IN -> {
                    promptStatus = "LOGGED IN";
                    validCommands = SIGNED_IN_COMMANDS;
                }
                case SIGNED_OUT -> {
                    promptStatus = "LOGGED OUT";
                    validCommands = SIGNED_OUT_COMMANDS;
                }
                default -> throw new IllegalStateException("User status not set!");
            }

            menuItems = new ArrayList<>();
            for (String cmd : validCommands) {
                menuItems.add(ALL_MENU_ITEMS.get(cmd));
            }
            if (includeClarification) {
                menuItems.add(ALL_MENU_ITEMS.get("clarification"));
            }
        }
    }

    public void runGame() {
        boolean isSessionActive = true;
        clientView.displayWelcomeMessage();
        while (isSessionActive) {
            setMenuByUserStatus();
            clientView.displayPrompt(promptStatus);
            String input = clientView.getUserRequest();
            if (input == null) {
                // treat EOF as signal to quit
                input = "quit";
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
            case "help" -> clientView.displayMenu(menuItems);
            case "quit" -> {
                executeLogoutCmd(new String[]{"logout"});
                clientView.displayMessage("Thanks for playing!\n");
                return false;
            }
            case "register" -> executeRegisterCmd(command);
            case "login" -> executeLoginCmd(command);
            case "logout" -> executeLogoutCmd(command);
            case "create" -> executeCreateGameCmd(command);
            case "list" -> executeListGameCmd(command);
            case "observe" -> {
                if (executeObserveGameCmd(command)) {
                    clientView.displayChessBoard(sessionService.getGameData(), sessionService.getPerspective(),
                            clientView.mapInternalGameIdToViewId(sessionService.getLocalGameNumber()), null);
                }
            }
            case "join" -> {
                if (executeJoinGameCmd(command)) {
                    clientView.displayChessBoard(sessionService.getGameData(), sessionService.getPerspective(),
                            clientView.mapInternalGameIdToViewId(sessionService.getLocalGameNumber()), null);
                }
            }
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

    private boolean executeObserveGameCmd(String[] command) {
        if (command.length != 2) {
            clientView.displayErrorMessage("Invalid parameters for 'observe'. Supply game ID.");
        }
        else {
            try {
                int gameId = clientView.mapViewGameIdToInternalId(Integer.parseInt(command[1]));
                sessionService.observeGame(gameId);
                clientView.displayMessage("You are successfully watching game " + command[1] + ".");
                return true;
            }
            catch (NumberFormatException nfex) {
                clientView.displayErrorMessage("Game ID must be a valid integer.");
            }
            catch (ResponseException ex) {
                displayCommandError("Observe game failed.", ex);
            }
        }
        return false;
    }

    private boolean executeJoinGameCmd(String[] command) {
        if (command.length != 3 || !Set.of("WHITE", "BLACK").contains(command[2].toUpperCase())) {
            clientView.displayErrorMessage("Invalid parameters for 'join'. Supply game ID and COLOR [WHITE|BLACK].");
        }
        else {
            try {
                int gameId = clientView.mapViewGameIdToInternalId(Integer.parseInt(command[1]));
                String playerColor = command[2].toUpperCase();
                sessionService.joinGame(gameId, playerColor);
                clientView.displayMessage("Game successfully joined. You are the " + playerColor + " player");
                return true;
            }
            catch (NumberFormatException nfex) {
                clientView.displayErrorMessage("Game ID must be a valid integer.");
            }
            catch (ResponseException ex) {
                displayCommandError("Join game failed.", ex);
            }
        }
        return false;
    }

    private void displayCommandError(String message, ResponseException ex) {
        clientView.displayErrorMessage(String.format("%s %s", message,
                ex.getMessage() == null ? "" : ex.getMessage()));

    }
}

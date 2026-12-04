package service;

import chess.ChessGame;
import chess.ChessMove;
import chess.InvalidMoveException;
import dataaccess.AlreadyTakenException;
import dataaccess.GameDAO;
import dataaccess.UnauthorizedException;
import model.*;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.BiFunction;


public class GameService {
    private final GameDAO gameDAO;
    private final AuthService authService;
    private final ConcurrentMap<Integer, Object> gameLocks = new ConcurrentHashMap<>();

    public enum GameState {
        WHITE_IN_CHECK,
        BLACK_IN_CHECK,
        WHITE_IN_CHECKMATE,
        BLACK_IN_CHECKMATE,
        STALEMATE,
        IN_PROGRESS,
        RESIGNED
    }

    public GameService(GameDAO gameDAO, AuthService authService) {
        this.gameDAO = gameDAO;
        this.authService = authService;
    }

    private Object lockFor(int gameID) {
        return gameLocks.computeIfAbsent(gameID, _ -> new Object());
    }

    public int createGame(AuthorizationRequest authorizationRequest, String gameName) throws UnauthorizedException, AlreadyTakenException {
        AuthData authData = authService.getAuthData(authorizationRequest.authToken());
        if (authData == null) {
            throw new UnauthorizedException();
        }
        if (gameName == null || gameName.isEmpty()) {
            throw new IllegalArgumentException("Invalid game name");
        }

        return gameDAO.addGame(gameName, new ChessGame());
    }

    public GameData getGame(AuthorizationRequest authorizationRequest, int gameId) throws UnauthorizedException {
        AuthData authData = authService.getAuthData(authorizationRequest.authToken());
        if (authData == null) {
            throw new UnauthorizedException();
        }
        return getGame(gameId);
    }

    protected GameData getGame(int gameID) {
        return gameDAO.getGameByID(gameID);
    }

    public void joinGame(AuthorizationRequest authorizationRequest, int gameID, String playerColor)
            throws UnauthorizedException, AlreadyTakenException {
        AuthData authData = authService.getAuthData(authorizationRequest.authToken());
        if (authData == null) {
            throw new UnauthorizedException();
        }

        boolean isWhite;
        try {
            ChessGame.TeamColor color = ChessGame.TeamColor.valueOf(playerColor.toUpperCase());
            isWhite = ChessGame.TeamColor.WHITE == color;
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IllegalArgumentException("Invalid playerColor");
        }

        synchronized (lockFor(gameID)) {
            GameData gameData = getGame(gameID);
            if (gameData == null) {
                throw new IllegalArgumentException("Invalid gameID");
            }
            validatePlayerAvailable(isWhite ? gameData.whiteUsername() : gameData.blackUsername());
            gameDAO.updatePlayerNames(gameData.gameID(),
                    isWhite ? authData.username() : gameData.whiteUsername(),
                    isWhite ? gameData.blackUsername() : authData.username());
        }
    }

    private void validatePlayerAvailable(String playerName) throws AlreadyTakenException {
        if (playerName != null) {
            throw new AlreadyTakenException();
        }
    }

    public List<GameData> listGames(AuthorizationRequest authorizationRequest) throws UnauthorizedException {
        AuthData authData = authService.getAuthData(authorizationRequest.authToken());
        if (authData == null) {
            throw new UnauthorizedException();
        }
        return gameDAO.getAllGames();
    }

    public PlayerStateChangeResult leaveGame(AuthorizationRequest authorizationRequest, int gameID)
            throws UnauthorizedException, InvalidGameException, GameStateException {
        return validateUserAndGameTakeAction(authorizationRequest, gameID,
                (username, gameData) -> {
            Optional<ChessGame.TeamColor> leavingColor = getUserColorFromGame(username, gameData);
            // if the game is complete, leave the players in the game so we can see who it was that played
            if (leavingColor.isPresent() && !gameData.game().isGameOver()) {
                String whitePlayerName = gameData.whiteUsername();
                String blackPlayerName = gameData.blackUsername();
                if (ChessGame.TeamColor.WHITE.equals(leavingColor.get())) {
                    whitePlayerName = null;
                }
                else {
                    blackPlayerName = null;
                }
                gameDAO.updatePlayerNames(gameData.gameID(), whitePlayerName, blackPlayerName);
                return new PlayerStateChangeResult(leavingColor.get(),
                                                    new GameData(gameID, whitePlayerName, blackPlayerName,
                                                                    gameData.gameName(), gameData.game()));
            }
            else {
                return new PlayerStateChangeResult(leavingColor.orElse(null), null);
            }
        });
    }

    public PlayerStateChangeResult resignGame(AuthorizationRequest authorizationRequest, int gameID)
            throws UnauthorizedException, InvalidGameException, GameStateException {
        return validateUserAndGameTakeAction(authorizationRequest, gameID,
                (username, gameData) -> {
                    Optional<ChessGame.TeamColor> resigningColor = getUserColorFromGame(username, gameData);
                    if (resigningColor.isPresent()) {
                        ChessGame game = gameData.game();
                        if (game.isGameOver()) {
                            throw new IllegalStateException("Game is over so player cannot resign.");
                        }
                        game.setColorResigned(resigningColor.get());
                        gameDAO.updateGame(gameData.gameID(), game);
                        return new PlayerStateChangeResult(resigningColor.get(),
                                                            new GameData(gameID, gameData.whiteUsername(),
                                                                    gameData.blackUsername(), gameData.gameName(),
                                                                    game));
                    }
                    else {
                        return new PlayerStateChangeResult(null, null);
                    }
                });
    }

    public Optional<ChessGame.TeamColor> getPlayerColor(AuthorizationRequest authorizationRequest, Integer gameID)
            throws UnauthorizedException, InvalidGameException, GameStateException {
        return validateUserAndGameTakeAction(authorizationRequest, gameID, GameService::getUserColorFromGame);
    }

    private <T> T validateUserAndGameTakeAction(
            AuthorizationRequest authorizationRequest, Integer gameID,
            BiFunction<String, GameData, T> operation)
            throws UnauthorizedException, InvalidGameException, GameStateException {
        AuthData authData = authService.getAuthData(authorizationRequest.authToken());
        if (authData == null) {
            throw new UnauthorizedException();
        }
        synchronized (lockFor(gameID)) {
            GameData gameData = getGame(gameID);
            if (gameData == null) {
                throw new InvalidGameException(gameID);
            }

            try {
                return operation.apply(authData.username(), gameData);
            } catch (IllegalStateException ex) {
                throw new GameStateException(ex.getMessage());
            }
        }
    }

    @NotNull
    private static Optional<ChessGame.TeamColor> getUserColorFromGame(String username, GameData gameData) {
        ChessGame.TeamColor playerColor = null;
        if (username.equals(gameData.whiteUsername())) {
            playerColor = ChessGame.TeamColor.WHITE;
        }
        else if (username.equals(gameData.blackUsername())) {
            playerColor = ChessGame.TeamColor.BLACK;
        }
        return playerColor != null ? Optional.of(playerColor) : Optional.empty();
    }

    public MoveResult makeMove(AuthorizationRequest authorizationRequest, Integer gameID, ChessMove move)
            throws UnauthorizedException, InvalidGameException, GameStateException {
        try {
            return validateUserAndGameTakeAction(authorizationRequest, gameID,
                    (username, gameData) -> {
                        Optional<ChessGame.TeamColor> playerColor = getUserColorFromGame(username, gameData);
                        if (playerColor.isEmpty()) {
                            throw new IllegalStateException("User isn't a player in this game.");
                        }
                        if (gameData.game().isGameOver()) {
                            throw new IllegalStateException("Game is over. No moves allowed.");
                        }
                        if (!playerColor.get().equals(gameData.game().getTeamTurn())) {
                            throw new IllegalStateException("It isn't this user's turn.");
                        }
                        try {
                            gameData.game().makeMove(move);
                        } catch (InvalidMoveException e) {
                            throw new IllegalStateException(e.getMessage());
                        }
                        gameDAO.updateGame(gameID, gameData.game());

                        return getMoveResult(gameData, playerColor.get());
                    });
        } catch (IllegalStateException ex) {
            throw new GameStateException(ex.getMessage());
        }
    }

    @NotNull
    private MoveResult getMoveResult(GameData gameData, ChessGame.TeamColor playerColor) {
        ChessGame.TeamColor opponentColor = playerColor == ChessGame.TeamColor.WHITE ?
                ChessGame.TeamColor.BLACK : ChessGame.TeamColor.WHITE;
        ChessGame game = gameData.game();
        GameState gameState = GameState.IN_PROGRESS;
        if (game.getColorResigned() != null) {
            gameState = GameState.RESIGNED;
        } else if (game.isInCheckmate(opponentColor)) {
            gameState = stateForColor(opponentColor, GameState.WHITE_IN_CHECKMATE, GameState.BLACK_IN_CHECKMATE);
        } else if (game.isInStalemate(opponentColor)) {
            gameState = GameState.STALEMATE;
        } else if (game.isInCheck(opponentColor)) {
            gameState = stateForColor(opponentColor, GameState.WHITE_IN_CHECK, GameState.BLACK_IN_CHECK);
        }
        return new MoveResult(gameState, gameData);
    }

    private GameState stateForColor(ChessGame.TeamColor color, GameState whiteState, GameState blackState) {
        return color == ChessGame.TeamColor.WHITE ? whiteState : blackState;
    }
}

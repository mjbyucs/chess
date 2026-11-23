package service;

import chess.ChessGame;
import dataaccess.AlreadyTakenException;
import dataaccess.GameDAO;
import dataaccess.InvalidGameException;
import dataaccess.UnauthorizedException;
import model.AuthData;
import model.AuthorizationRequest;
import model.GameData;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;


public class GameService {
    private final GameDAO gameDAO;
    private final AuthService authService;
    private final ConcurrentMap<Integer, Object> gameLocks = new ConcurrentHashMap<>();

    public GameService(GameDAO gameDAO, AuthService authService) {
        this.gameDAO = gameDAO;
        this.authService = authService;
    }

    private Object lockFor(int gameID) {
        return gameLocks.computeIfAbsent(gameID, id -> new Object());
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

    public Optional<ChessGame.TeamColor> leaveGame(AuthorizationRequest authorizationRequest, int gameID)
            throws UnauthorizedException, InvalidGameException {
        AuthData authData = authService.getAuthData(authorizationRequest.authToken());
        if (authData == null) {
            throw new UnauthorizedException();
        }
        synchronized (lockFor(gameID)) {
            GameData gameData = getGame(gameID);
            if (gameData == null) {
                throw new InvalidGameException(gameID);
            }
            Optional<ChessGame.TeamColor> leavingColor = getUserTeamColorFromGame(authData.username(), gameData);
            if (leavingColor.isPresent()) {
                String whitePlayerName = gameData.whiteUsername();
                String blackPlayerName = gameData.blackUsername();
                if (ChessGame.TeamColor.WHITE.equals(leavingColor.get())) {
                    whitePlayerName = null;
                }
                else {
                    blackPlayerName = null;
                }
                gameDAO.updatePlayerNames(gameData.gameID(), whitePlayerName, blackPlayerName);
            }
            return leavingColor;
        }
    }

    public Optional<ChessGame.TeamColor> resignGame(AuthorizationRequest authorizationRequest, int gameID)
            throws UnauthorizedException, InvalidGameException {
        AuthData authData = authService.getAuthData(authorizationRequest.authToken());
        if (authData == null) {
            throw new UnauthorizedException();
        }
        synchronized (lockFor(gameID)) {
            GameData gameData = getGame(gameID);
            if (gameData == null) {
                throw new InvalidGameException(gameID);
            }

            Optional<ChessGame.TeamColor> resigningColor = getUserTeamColorFromGame(authData.username(), gameData);
            if (resigningColor.isPresent()) {
                gameData.game().setColorResigned(resigningColor.get());
                gameDAO.updateGame(gameID, gameData.game());
            }
            return resigningColor;
        }
    }

    public Optional<ChessGame.TeamColor> getPlayerColor(AuthorizationRequest authorizationRequest, Integer gameID)
            throws UnauthorizedException, InvalidGameException {
        AuthData authData = authService.getAuthData(authorizationRequest.authToken());
        if (authData == null) {
            throw new UnauthorizedException();
        }
        synchronized (lockFor(gameID)) {
            GameData gameData = getGame(gameID);
            if (gameData == null) {
                throw new InvalidGameException(gameID);
            }

            return getUserTeamColorFromGame(authData.username(), gameData);
        }
    }

    @NotNull
    private static Optional<ChessGame.TeamColor> getUserTeamColorFromGame(String username, GameData gameData) {
        ChessGame.TeamColor playerColor = null;
        if (username.equals(gameData.whiteUsername())) {
            playerColor = ChessGame.TeamColor.WHITE;
        }
        else if (username.equals(gameData.blackUsername())) {
            playerColor = ChessGame.TeamColor.BLACK;
        }
        return playerColor != null ? Optional.of(playerColor) : Optional.empty();
    }
}

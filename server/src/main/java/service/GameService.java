package service;

import chess.ChessGame;
import dataaccess.AlreadyTakenException;
import dataaccess.GameDAO;
import dataaccess.InvalidGameException;
import dataaccess.UnauthorizedException;
import model.AuthData;
import model.AuthorizationRequest;
import model.GameData;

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
            if (authData.username().equals(gameData.whiteUsername())) {
                gameDAO.updatePlayerNames(gameData.gameID(), null, gameData.blackUsername());
                return Optional.of(ChessGame.TeamColor.WHITE);
            }
            if (authData.username().equals(gameData.blackUsername())) {
                gameDAO.updatePlayerNames(gameData.gameID(),  gameData.whiteUsername(), null);
                return Optional.of(ChessGame.TeamColor.BLACK);
            }
            return Optional.empty();
        }
    }

    public Optional<ChessGame.TeamColor> resignGame(AuthorizationRequest authorizationRequest, int gameID) throws UnauthorizedException, InvalidGameException {
        AuthData authData = authService.getAuthData(authorizationRequest.authToken());
        if (authData == null) {
            throw new UnauthorizedException();
        }
        synchronized (lockFor(gameID)) {
            GameData gameData = getGame(gameID);
            if (gameData == null) {
                throw new InvalidGameException(gameID);
            }

            ChessGame.TeamColor resigningColor = null;
            if (authData.username().equals(gameData.whiteUsername())) {
                resigningColor = ChessGame.TeamColor.WHITE;
            }
            else if (authData.username().equals(gameData.blackUsername())) {
                resigningColor = ChessGame.TeamColor.BLACK;
            }
            if (resigningColor != null) {
                gameData.game().setColorResigned(resigningColor);
                gameDAO.updateGame(gameID, gameData.game());
                return Optional.of(resigningColor);
            }
            else {
                return Optional.empty();
            }
        }
    }
}

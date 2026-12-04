package client;

import chess.ChessGame;
import chess.ChessMove;
import model.*;
import websocket.commands.ConnectCommand;
import websocket.commands.LeaveCommand;
import websocket.commands.MakeMoveCommand;
import websocket.commands.ResignCommand;

import java.util.Set;

public class SessionService {
    private final SessionState sessionState;
    private final ServerFacade serverFacade;

    public SessionService(SessionState sessionState, ServerFacade serverFacade) {
        this.sessionState = sessionState;
        this.serverFacade = serverFacade;
    }

    public UserStatus getUserStatus() {
        return sessionState.getUserStatus();
    }

    public GameData getGameData() {
        return sessionState.getGameData();
    }

    public void updateGameData(GameData gameData) {
        sessionState.setGameData(gameData);
    }

    public void setGameOver() {
        sessionState.setUserStatus(UserStatus.GAME_COMPLETE);
    }

    public int getLocalGameNumber() { return sessionState.getLocalGameNumber(); }

    public ChessGame.TeamColor getPerspective() {
        return sessionState.getPerspective();
    }

    public void registerUser(String username, String password, String email) throws ResponseException {
        AuthData authData = serverFacade.registerUser(new UserData(username, password, email));
        sessionState.signIn(authData);
    }

    public void loginUser(String username, String password) throws ResponseException {
        AuthData authData = serverFacade.loginUser(new UserData(username, password, ""));
        sessionState.signIn(authData);
        listGames();            // seed the list of games
    }

    public void logoutUser() throws ResponseException {
        if (sessionState.isUserLoggedIn()) {
            AuthData authData = sessionState.getAuthData();
            try {
                if (Set.of(UserStatus.PLAYING_GAME, UserStatus.OBSERVING_GAME).contains(sessionState.getUserStatus())) {
                    leaveGame();
                }
                serverFacade.logoutUser(authData);
            }
            catch (ResponseException ex) {
                if (ex.code() == ResponseException.Code.ServerError) {
                    throw new ResponseException(ResponseException.Code.ServerError,
                            "Logged out locally, but server logout failed.");
                }
            }
            finally {
                disconnectFromServer();
                sessionState.signOut();
            }
        }
    }

    public int createGame(String gameName) throws ResponseException {
        Integer gameId = serverFacade.createGame(sessionState.getAuthData(), gameName);
        if (gameId != null) {
            listGames();
            int internalId = sessionState.mapServerGameIdToLocalId(gameId);
            if (internalId >= 0) {
                return internalId;
            }
        }
        throw new ResponseException(400, "Game wasn't successfully created and registered on the server");
    }

    public GameList listGames() throws ResponseException {
        GameList gameList = serverFacade.listGames(sessionState.getAuthData());
        if (gameList == null) {
            gameList = new GameList();
        }
        sessionState.setGameList(gameList);
        return gameList;
    }

    public void joinGame(int gameId, String playerColor) throws ResponseException {
        ChessGame.TeamColor requestedColor = ChessGame.TeamColor.valueOf(playerColor);
        GameListEntry gameListEntry = sessionState.getGameEntryByInternalId(gameId);
        if (gameListEntry != null) {
            if (!sessionState.alreadyInGame(gameListEntry, requestedColor)) {
                int serverGameId = gameListEntry.gameID();
                serverFacade.joinGame(sessionState.getAuthData(), playerColor, serverGameId);
                listGames();        // update the list since I've now registered
            }
        }
        watchGame(gameId, requestedColor);
        sessionState.setUserStatus(UserStatus.PLAYING_GAME);
    }

    public void observeGame(int gameId) throws ResponseException {
        watchGame(gameId, ChessGame.TeamColor.WHITE);
        sessionState.setUserStatus(UserStatus.OBSERVING_GAME);
    }

    private void watchGame(int localGameId, ChessGame.TeamColor perspective) throws ResponseException {
        Integer serverGameId = sessionState.mapLocalGameIdToServerId(localGameId);
        if (serverGameId == null) {
            throw new ResponseException(ResponseException.Code.ClientError, "Invalid local game ID");
        }
        serverFacade.connectToWebSocket();
        sessionState.setPerspective(perspective);
        serverFacade.sendCommand(new ConnectCommand(sessionState.getAuthData().authToken(), serverGameId));
    }

    public void makeMove(ChessMove chessMove) throws ResponseException {
        serverFacade.sendCommand(new MakeMoveCommand(sessionState.getAuthData().authToken(),
                                                    sessionState.getGameData().gameID(), chessMove));
    }

    public void resignGame() throws ResponseException {
            serverFacade.sendCommand(new ResignCommand(sessionState.getAuthData().authToken(),
                                                        sessionState.getGameData().gameID()));
            setGameOver();
    }

    public void leaveGame() throws ResponseException {
        try {
            serverFacade.sendCommand(new LeaveCommand(sessionState.getAuthData().authToken(),
                                    sessionState.getGameData().gameID()));
        } finally {
            serverFacade.disconnectFromWebSocket();
            sessionState.leaveGame();
        }
    }

    private void disconnectFromServer() {
        serverFacade.disconnectFromWebSocket();
    }

    /**
     * Package protected method.
     * We received a message about a player joining or leaving the game
     * so we need to update the player names in our local game state.
     */
    void refreshGamePlayers() throws ResponseException {
        listGames();
        GameData gameData = sessionState.getGameData();
        GameListEntry gameEntry = sessionState.getGameEntryByServerId(gameData.gameID());
        GameData updatedGameData = new GameData(gameEntry.gameID(), gameEntry.whiteUsername(),
                                         gameEntry.blackUsername(), gameEntry.gameName(), gameData.game());
        sessionState.setGameData(updatedGameData);
    }
}

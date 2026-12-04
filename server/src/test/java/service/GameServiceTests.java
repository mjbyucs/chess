package service;

import chess.ChessGame;
import chess.ChessMove;
import chess.ChessPosition;
import dataaccess.*;
import dataaccess.memory.MemoryAuthDataStore;
import dataaccess.memory.MemoryGameDataStore;
import dataaccess.memory.MemoryUserDataStore;
import model.*;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.stream.Collectors;

public class GameServiceTests {
    private static final String DEFAULT_USER = "The User";
    private AuthorizationRequest authorizationRequest;
    private AuthorizationRequest authorizationRequest2;
    private GameService gameService;

    @BeforeEach
    void setUp() {
        MemoryUserDataStore userDataStore = new MemoryUserDataStore();
        userDataStore.addUserData(new UserData(DEFAULT_USER, "", ""));
        GameDAO gameDAO = new MemoryGameDataStore(userDataStore);
        AuthService authService = new AuthService(new MemoryAuthDataStore());
        authorizationRequest = new AuthorizationRequest(authService.createAuth(DEFAULT_USER).authToken());
        userDataStore.addUserData(new UserData("alt", "", ""));
        authorizationRequest2 = new AuthorizationRequest(authService.createAuth("alt").authToken());
        gameService = new GameService(gameDAO, authService);
    }

    private int createValidGameWithPlayer(String playerColor) {
        try {
            int gameID = gameService.createGame(authorizationRequest, "a game");
            gameService.joinGame(authorizationRequest, gameID, playerColor);
            return gameID;
        } catch (UnauthorizedException | AlreadyTakenException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void createGameSuccessful() throws UnauthorizedException, AlreadyTakenException {
        String gameName = "my game";
        int gameID = gameService.createGame(authorizationRequest, gameName);
        GameData gameData = gameService.getGame(gameID);
        Assertions.assertEquals(gameID, gameData.gameID());
        Assertions.assertEquals(gameName, gameData.gameName());
    }

    @Test
    void createGameUnauthorized() {
        Assertions.assertThrows(
                UnauthorizedException.class,
                () -> gameService.createGame(new AuthorizationRequest("foo"), "game")
        );
    }

    @Test
    void createGameInvalidGameName() {
        Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> gameService.createGame(authorizationRequest, null)
        );
        Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> gameService.createGame(authorizationRequest, "")
        );
    }

    @Test
    void createGameDuplicateGameName() throws UnauthorizedException, AlreadyTakenException {
        String gameName = "my game";
        gameService.createGame(authorizationRequest, gameName);
        Assertions.assertThrows(
                AlreadyTakenException.class,
                () -> gameService.createGame(authorizationRequest, gameName)
        );
    }

    @Test
    void joinGameSuccessfulWhite() {
        joinGameTestHelper("white");
    }

    @Test
    void joinGameSuccessfulBlack() {
        joinGameTestHelper("black");
    }

    private void joinGameTestHelper(String playerColor) {
        int gameID = createValidGameWithPlayer(playerColor);
        GameData gameData = gameService.getGame(gameID);
        if ("white".equals(playerColor)) {
            Assertions.assertEquals(DEFAULT_USER, gameData.whiteUsername());
            Assertions.assertNull(gameData.blackUsername());
        }
        else {
            Assertions.assertNull(gameData.whiteUsername());
            Assertions.assertEquals(DEFAULT_USER, gameData.blackUsername());
        }
    }

    @Test
    void joinGameUnauthorized() {
        Assertions.assertThrows(
                UnauthorizedException.class,
                () -> gameService.joinGame(new AuthorizationRequest("foo"), 1, "white")
        );
    }

    @Test
    void joinGameInvalidColor() {
        Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> gameService.joinGame(authorizationRequest, 1, "blue")
        );
        Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> gameService.joinGame(authorizationRequest, 1, null)
        );
    }

    @Test
    void joinGameInvalidGameID() {
        Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> gameService.joinGame(authorizationRequest, 1, "white")
        );
    }


    @Test
    void joinGameNotAvailable() {
        String playerColor = "black";
        int gameID = createValidGameWithPlayer(playerColor);
        Assertions.assertThrows(
                AlreadyTakenException.class,
                () -> gameService.joinGame(authorizationRequest, gameID, playerColor)
        );
    }

    @Test
    void listGamesSuccessful() throws UnauthorizedException, AlreadyTakenException {
        String gameName = "my game";
        Assertions.assertTrue(gameService.listGames(authorizationRequest).isEmpty());
        gameService.createGame(authorizationRequest, gameName + "1");
        gameService.createGame(authorizationRequest, gameName + "2");
        gameService.createGame(authorizationRequest, gameName + "3");
        List<GameData> gameDataList = gameService.listGames(authorizationRequest);
        Assertions.assertEquals(3, gameDataList.size());
        Set<String> expectedNames = Set.of(gameName + "1", gameName + "2", gameName + "3");
        Set<String> retrievedGameNames = gameDataList.stream()
                                                    .map(GameData::gameName)
                                                    .collect(Collectors.toSet());
        Assertions.assertEquals(expectedNames, retrievedGameNames);
    }

    @Test
    void listGamesUnauthorized() {
        Assertions.assertThrows(
                UnauthorizedException.class,
                () -> gameService.listGames(new AuthorizationRequest("foo"))
        );
    }

    @Test
    void leaveGameWhite()
            throws UnauthorizedException, AlreadyTakenException, InvalidGameException, GameStateException {
        int gameID = createValidGameWithPlayer("white");
        gameService.joinGame(authorizationRequest, gameID, "black");
        GameData gameData = gameService.getGame(gameID);
        Assertions.assertEquals(DEFAULT_USER, gameData.whiteUsername());
        Assertions.assertEquals(DEFAULT_USER, gameData.blackUsername());

        PlayerStateChangeResult stateChangeResult = gameService.leaveGame(authorizationRequest, gameID);
        gameData = gameService.getGame(gameID);
        Assertions.assertNotNull(stateChangeResult.playerColor());
        Assertions.assertNotNull(stateChangeResult.gameData());
        Assertions.assertEquals(ChessGame.TeamColor.WHITE, stateChangeResult.playerColor());
        Assertions.assertNull(gameData.whiteUsername());
        Assertions.assertEquals(DEFAULT_USER, gameData.blackUsername());
    }

    @Test
    void leaveGameBlack() throws UnauthorizedException, InvalidGameException, GameStateException {
        int gameID = createValidGameWithPlayer("black");
        GameData gameData = gameService.getGame(gameID);
        Assertions.assertNull(gameData.whiteUsername());
        Assertions.assertEquals(DEFAULT_USER, gameData.blackUsername());

        PlayerStateChangeResult stateChangeResult = gameService.leaveGame(authorizationRequest, gameID);
        gameData = gameService.getGame(gameID);
        Assertions.assertNotNull(stateChangeResult.playerColor());
        Assertions.assertEquals(ChessGame.TeamColor.BLACK, stateChangeResult.playerColor());
        Assertions.assertNull(gameData.whiteUsername());
        Assertions.assertNull(gameData.blackUsername());
    }

    @Test
    void leaveGameWhenGameOver() throws InvalidGameException, GameStateException, UnauthorizedException {
        int gameID = createValidGameWithPlayer("black");
        GameData gameData = gameService.getGame(gameID);
        gameData.game().setColorResigned(ChessGame.TeamColor.BLACK);
        PlayerStateChangeResult stateChangeResult = gameService.leaveGame(authorizationRequest, gameID);
        Assertions.assertNotNull(stateChangeResult.playerColor());
        Assertions.assertEquals(ChessGame.TeamColor.BLACK, stateChangeResult.playerColor());
        gameData = gameService.getGame(gameID);
        // since the game is over, we don't remove the player from the game when leaving
        Assertions.assertNotNull(gameData.blackUsername());
    }

    @Test
    void leaveGameNotPlaying()
            throws UnauthorizedException, AlreadyTakenException, InvalidGameException, GameStateException {
        int gameID = gameService.createGame(authorizationRequest, "a game");
        PlayerStateChangeResult stateChangeResult = gameService.leaveGame(authorizationRequest, gameID);
        Assertions.assertNull(stateChangeResult.playerColor());
        Assertions.assertNull(stateChangeResult.gameData());
    }

    @Test
    void leaveGameUnauthorized() {
        Assertions.assertThrows(
                UnauthorizedException.class,
                () -> gameService.leaveGame(new AuthorizationRequest("foo"), 0)
        );
    }

    @Test
    void leaveGameInvalid() {
        InvalidGameException ex = Assertions.assertThrows(
                InvalidGameException.class,
                () -> gameService.leaveGame(authorizationRequest, 99)
        );
        Assertions.assertEquals(99, ex.getGameID());
    }

    @Test
    void resignGameWhite() throws UnauthorizedException, InvalidGameException, GameStateException {
        int gameID = createValidGameWithPlayer("white");
        GameData gameData = gameService.getGame(gameID);
        Assertions.assertFalse(gameData.game().isGameOver());

        PlayerStateChangeResult stateChangeResult = gameService.resignGame(authorizationRequest, gameID);
        Assertions.assertNotNull(stateChangeResult.playerColor());
        Assertions.assertNotNull(stateChangeResult.gameData());
        Assertions.assertEquals(ChessGame.TeamColor.WHITE, stateChangeResult.playerColor());
        gameData = gameService.getGame(gameID);
        Assertions.assertTrue(gameData.game().isGameOver());
        Assertions.assertEquals(ChessGame.TeamColor.WHITE, gameData.game().getColorResigned());
    }

    @Test
    void resignGameBlack() throws UnauthorizedException, InvalidGameException, GameStateException {
        int gameID = createValidGameWithPlayer("black");
        GameData gameData = gameService.getGame(gameID);
        Assertions.assertFalse(gameData.game().isGameOver());

        PlayerStateChangeResult stateChangeResult = gameService.resignGame(authorizationRequest, gameID);
        Assertions.assertNotNull(stateChangeResult.playerColor());
        Assertions.assertNotNull(stateChangeResult.gameData());
        Assertions.assertEquals(ChessGame.TeamColor.BLACK, stateChangeResult.playerColor());
        gameData = gameService.getGame(gameID);
        Assertions.assertTrue(gameData.game().isGameOver());
        Assertions.assertEquals(ChessGame.TeamColor.BLACK, gameData.game().getColorResigned());
    }

    @Test
    void resignGameNotPlaying()
            throws UnauthorizedException, AlreadyTakenException, InvalidGameException, GameStateException {
        int gameID = gameService.createGame(authorizationRequest, "a game");
        PlayerStateChangeResult stateChangeResult = gameService.resignGame(authorizationRequest, gameID);
        Assertions.assertNull(stateChangeResult.playerColor());
        Assertions.assertNull(stateChangeResult.gameData());
    }

    @Test
    void resignGameOver()
            throws UnauthorizedException, InvalidGameException, GameStateException {
        int gameID = createValidGameWithPlayer("black");
        PlayerStateChangeResult stateChangeResult = gameService.resignGame(authorizationRequest, gameID);
        Assertions.assertNotNull(stateChangeResult.playerColor());
        Assertions.assertThrows(
                GameStateException.class,
                () -> gameService.resignGame(authorizationRequest, gameID)
        );
    }

    @Test
    void resignGameUnauthorized() {
        Assertions.assertThrows(
                UnauthorizedException.class,
                () -> gameService.resignGame(new AuthorizationRequest("foo"), 0)
        );
    }

    @Test
    void resignGameInvalid() {
        InvalidGameException ex = Assertions.assertThrows(
                InvalidGameException.class,
                () -> gameService.resignGame(authorizationRequest, 99)
        );
        Assertions.assertEquals(99, ex.getGameID());
    }

    @Test
    void getPlayerColorWhite() throws UnauthorizedException, InvalidGameException, GameStateException {
        int gameID = createValidGameWithPlayer("white");
        Optional<ChessGame.TeamColor> playerColor = gameService.getPlayerColor(authorizationRequest, gameID);
        Assertions.assertTrue(playerColor.isPresent());
        Assertions.assertEquals(ChessGame.TeamColor.WHITE, playerColor.get());
    }

    @Test
    void getPlayerColorBlack() throws UnauthorizedException, InvalidGameException, GameStateException {
        int gameID = createValidGameWithPlayer("black");
        Optional<ChessGame.TeamColor> playerColor = gameService.getPlayerColor(authorizationRequest, gameID);
        Assertions.assertTrue(playerColor.isPresent());
        Assertions.assertEquals(ChessGame.TeamColor.BLACK, playerColor.get());
    }

    @Test
    void getPlayerColorNone() throws UnauthorizedException, AlreadyTakenException, InvalidGameException, GameStateException {
        int gameID = gameService.createGame(authorizationRequest, "a game");
        Optional<ChessGame.TeamColor> playerColor = gameService.getPlayerColor(authorizationRequest, gameID);
        Assertions.assertTrue(playerColor.isEmpty());
    }

    @Test
    void playerColorUnauthorized() {
        Assertions.assertThrows(
                UnauthorizedException.class,
                () -> gameService.getPlayerColor(new AuthorizationRequest("foo"), 0)
        );
    }

    @Test
    void playerColorGameInvalid() {
        InvalidGameException ex = Assertions.assertThrows(
                InvalidGameException.class,
                () -> gameService.getPlayerColor(authorizationRequest, 99)
        );
        Assertions.assertEquals(99, ex.getGameID());
    }

    @Test
    void makeMoveValid() throws UnauthorizedException, InvalidGameException, GameStateException {
        int gameID = createValidGameWithPlayer("white");
        ChessPosition startPos = new ChessPosition(2, 4);
        ChessPosition endPos = new ChessPosition(4, 4);
        MoveResult moveResult = gameService.makeMove(authorizationRequest, gameID,
                                                                new ChessMove(startPos, endPos));
        Assertions.assertEquals(GameService.GameState.IN_PROGRESS, moveResult.gameState());
        Assertions.assertNull(moveResult.gameData().game().getBoard().getPiece(startPos));
        Assertions.assertNotNull(moveResult.gameData().game().getBoard().getPiece(endPos));
    }

    Map<ChessMove, GameService.GameState> getWhiteWinningMoveMap() {
        Map<ChessMove, GameService.GameState> moveMap = new LinkedHashMap<>();
        moveMap.put(new ChessMove(new ChessPosition(2, 5), new ChessPosition(4, 5)), GameService.GameState.IN_PROGRESS);
        moveMap.put(new ChessMove(new ChessPosition(7, 6), new ChessPosition(6, 6)), GameService.GameState.IN_PROGRESS);
        moveMap.put(new ChessMove(new ChessPosition(2, 2), new ChessPosition(4, 2)), GameService.GameState.IN_PROGRESS);
        moveMap.put(new ChessMove(new ChessPosition(7, 8), new ChessPosition(6, 8)), GameService.GameState.IN_PROGRESS);
        moveMap.put(new ChessMove(new ChessPosition(1, 4), new ChessPosition(5, 8)), GameService.GameState.BLACK_IN_CHECK);
        moveMap.put(new ChessMove(new ChessPosition(7, 7), new ChessPosition(6, 7)), GameService.GameState.IN_PROGRESS);
        moveMap.put(new ChessMove(new ChessPosition(5, 8), new ChessPosition(6, 7)), GameService.GameState.BLACK_IN_CHECKMATE);
        return moveMap;
    }

    Map<ChessMove, GameService.GameState> getBlackWinningMoveMap() {
        Map<ChessMove, GameService.GameState> moveMap = new LinkedHashMap<>();
        moveMap.put(new ChessMove(new ChessPosition(2, 3), new ChessPosition(4, 3)), GameService.GameState.IN_PROGRESS);
        moveMap.put(new ChessMove(new ChessPosition(7, 4), new ChessPosition(6, 4)), GameService.GameState.IN_PROGRESS);
        moveMap.put(new ChessMove(new ChessPosition(2, 8), new ChessPosition(3, 8)), GameService.GameState.IN_PROGRESS);
        moveMap.put(new ChessMove(new ChessPosition(7, 5), new ChessPosition(5, 5)), GameService.GameState.IN_PROGRESS);
        moveMap.put(new ChessMove(new ChessPosition(2, 6), new ChessPosition(3, 6)), GameService.GameState.IN_PROGRESS);
        moveMap.put(new ChessMove(new ChessPosition(8, 4), new ChessPosition(4, 8)), GameService.GameState.WHITE_IN_CHECK);
        moveMap.put(new ChessMove(new ChessPosition(2, 7), new ChessPosition(3, 7)), GameService.GameState.IN_PROGRESS);
        moveMap.put(new ChessMove(new ChessPosition(4, 8), new ChessPosition(3, 7)), GameService.GameState.WHITE_IN_CHECKMATE);
        return moveMap;
    }

    @Test
    void playWhiteWinningGame() {
        playGame(getWhiteWinningMoveMap());
    }

    @Test
    void playBlackWinningGame() {
        playGame(getBlackWinningMoveMap());
    }

    private void playGame(Map<ChessMove, GameService.GameState> moveMap) {
        try {
            int gameID = createValidGameWithPlayer("white");
            gameService.joinGame(authorizationRequest2, gameID, "black");
            AuthorizationRequest curAuthRequest = authorizationRequest;
            for (Map.Entry<ChessMove, GameService.GameState> entry : moveMap.entrySet()) {
                MoveResult moveResult = gameService.makeMove(curAuthRequest, gameID, entry.getKey());
                Assertions.assertEquals(entry.getValue(), moveResult.gameState());
                curAuthRequest = curAuthRequest == authorizationRequest ? authorizationRequest2 : authorizationRequest;
            }
        } catch (Exception e) {
            throw new RuntimeException("Unexpected exception: " + e.getMessage());
        }
    }

    @Test
    void makeMovePlayerNotPlaying() throws UnauthorizedException, AlreadyTakenException {
        int gameID = gameService.createGame(authorizationRequest, "a game");
        Assertions.assertThrows(
                GameStateException.class,
                () -> gameService.makeMove(authorizationRequest, gameID, null)
        );
    }

    @Test void makeMoveWhenGameIsOver() {
        int gameID = createValidGameWithPlayer("white");
        GameData gameData = gameService.getGame(gameID);
        gameData.game().setColorResigned(ChessGame.TeamColor.WHITE);
        ChessMove chessMove = new ChessMove(new ChessPosition(2, 3),
                                             new ChessPosition(4, 3));
        GameStateException ex = Assertions.assertThrows(
                GameStateException.class,
                () -> gameService.makeMove(authorizationRequest, gameID, chessMove)
        );
        Assertions.assertEquals("Game is over. No moves allowed.", ex.getErrorMessage());
    }

    @Test
    void makeMoveNotPlayerTurn() {
        int gameID = createValidGameWithPlayer("black");
        Assertions.assertThrows(
                GameStateException.class,
                () -> gameService.makeMove(authorizationRequest, gameID, null)
        );
    }

    @Test
    void makeMoveUnauthorized() {
        Assertions.assertThrows(
                UnauthorizedException.class,
                () -> gameService.makeMove(new AuthorizationRequest("foo"), 0, null)
        );
    }

    @Test
    void makeMoveGameInvalid() {
        InvalidGameException ex = Assertions.assertThrows(
                InvalidGameException.class,
                () -> gameService.makeMove(authorizationRequest, 99, null)
        );
        Assertions.assertEquals(99, ex.getGameID());
    }
}

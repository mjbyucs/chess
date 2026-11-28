package dataaccess;

import chess.ChessGame;
import model.GameData;
import model.UserData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

abstract public class AbstractGameDataStoreTests {
    protected static final String DEFAULT_GAME_NAME = "theGame";
    protected static final String DEFAULT_USER_NAME = "theUser";
    protected GameDAO gameDAO;
    protected UserDAO userDAO;

    protected abstract UserDAO createUserDAO();
    protected abstract GameDAO createGameDAO();
    protected abstract void tearDownDAOs();

    @BeforeEach
    void setUp() throws AlreadyTakenException {
        userDAO = createUserDAO();
        userDAO.addUserData(new UserData(DEFAULT_USER_NAME, "", ""));
        gameDAO = createGameDAO();
    }

    @AfterEach
    void tearDown() {
        tearDownDAOs();
    }

    @Test
    void createAndRetrieve() throws AlreadyTakenException {
        int gameId = gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame());
        Assertions.assertNotNull(gameDAO.getGameByID(gameId));
        Assertions.assertNotNull(gameDAO.getGameByName(DEFAULT_GAME_NAME));

        gameDAO.deleteGame(gameId);
        Assertions.assertNull(gameDAO.getGameByID(gameId));
        Assertions.assertNull(gameDAO.getGameByName(DEFAULT_GAME_NAME));
    }

    @Test
    void duplicateGameName() throws AlreadyTakenException {
        gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame());
        Assertions.assertThrows(
                AlreadyTakenException.class,
                () -> gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame())
        );
    }

    @Test
    void getAllGames() throws AlreadyTakenException {
        gameDAO.addGame(DEFAULT_GAME_NAME + "1", new ChessGame());
        gameDAO.addGame(DEFAULT_GAME_NAME + "2", new ChessGame());
        gameDAO.addGame(DEFAULT_GAME_NAME + "3", new ChessGame());
        List<GameData> allGames = gameDAO.getAllGames();
        Assertions.assertEquals(3, allGames.size());
        Assertions.assertNotEquals(allGames.get(0).gameName(), allGames.get(1).gameName());
        Assertions.assertNotEquals(allGames.get(0).gameName(), allGames.get(2).gameName());
        Assertions.assertNotEquals(allGames.get(1).gameName(), allGames.get(2).gameName());
    }

    @Test
    void updatePlayerNames() throws AlreadyTakenException {
        userDAO.addUserData(new UserData(DEFAULT_USER_NAME + "White", "", ""));
        userDAO.addUserData(new UserData(DEFAULT_USER_NAME + "Black", "", ""));
        int gameId = gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame());
        GameData gameData = gameDAO.getGameByID(gameId);
        Assertions.assertNull(gameData.whiteUsername());
        Assertions.assertNull(gameData.blackUsername());
        gameDAO.updatePlayerNames(gameId, DEFAULT_USER_NAME+"White", null);
        gameData = gameDAO.getGameByID(gameId);
        Assertions.assertEquals(DEFAULT_USER_NAME + "White", gameData.whiteUsername());
        Assertions.assertNull(gameData.blackUsername());
        gameDAO.updatePlayerNames(gameId, DEFAULT_USER_NAME+"White", DEFAULT_USER_NAME+"Black");
        gameData = gameDAO.getGameByID(gameId);
        Assertions.assertEquals(DEFAULT_USER_NAME + "White", gameData.whiteUsername());
        Assertions.assertEquals(DEFAULT_USER_NAME + "Black", gameData.blackUsername());
    }


    @Test
    void removePlayer() throws AlreadyTakenException {
        userDAO.addUserData(new UserData(DEFAULT_USER_NAME + "White", "", ""));
        int gameId = gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame());
        gameDAO.updatePlayerNames(gameId, DEFAULT_USER_NAME+"White", null);
        GameData gameData = gameDAO.getGameByID(gameId);
        Assertions.assertEquals(DEFAULT_USER_NAME + "White", gameData.whiteUsername());
        Assertions.assertNull(gameData.blackUsername());
        gameDAO.updatePlayerNames(gameId, null, null);
        gameData = gameDAO.getGameByID(gameId);
        Assertions.assertNull(gameData.whiteUsername());
        Assertions.assertNull(gameData.blackUsername());
    }

        @Test
    void updatePlayerNamesWithMissingPlayer() throws AlreadyTakenException {
        int gameId = gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame());
        Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> gameDAO.updatePlayerNames(gameId, null, "No one")
        );
    }

    @Test
    void updateGameState() throws AlreadyTakenException {
        int gameId = gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame());
        GameData gameData = gameDAO.getGameByID(gameId);
        Assertions.assertNotNull(gameData);
        Assertions.assertFalse(gameData.game().isGameOver());
        gameData.game().setColorResigned(ChessGame.TeamColor.WHITE);
        gameDAO.updateGame(gameId, gameData.game());
        GameData retrievedGameData = gameDAO.getGameByID(gameId);
        Assertions.assertTrue(retrievedGameData.game().isGameOver());
}

    @Test
    void gameDeletion() throws AlreadyTakenException {
        // no game - shouldn't fail
        gameDAO.deleteGame(99);
        int gameId = gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame());
        Assertions.assertNotNull(gameDAO.getGameByID(gameId));
        gameDAO.deleteGame(gameId);
        Assertions.assertNull(gameDAO.getGameByID(gameId));
    }

}

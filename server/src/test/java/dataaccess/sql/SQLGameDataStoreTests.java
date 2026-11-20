package dataaccess.sql;

import chess.ChessGame;
import dataaccess.*;
import model.GameData;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


public class SQLGameDataStoreTests extends AbstractGameDataStoreTests {
    private TestSQLHelper sqlTestHelper;
    private SQLUserDataStore userDataStore;

    @Override
    protected UserDAO createUserDAO() {
        sqlTestHelper = new TestSQLHelper();
        DatabaseManager.createDatabase();
        userDataStore = new SQLUserDataStore(DatabaseManager::getConnection);
        return userDataStore;
    }

    @Override
    protected GameDAO createGameDAO() {
        return new SQLGameDataStore(sqlTestHelper::getConnection, userDataStore);
    }

    @Override
    protected void tearDownDAOs() {
        sqlTestHelper.disableConnectionFailures();
        gameDAO.clearDatabase();
        userDAO.clearDatabase();
    }

    @Test
    void sqlExceptionOnAddGame() {
        sqlTestHelper.enableConnectionFailures();
        Assertions.assertThrows(
                DataAccessException.class,
                () -> gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame())
        );
    }

    @Test
    void sqlExceptionOnGetGameByID() throws AlreadyTakenException {
        int gameId = gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame());
        Assertions.assertNotNull(gameDAO.getGameByID(gameId));
        sqlTestHelper.enableConnectionFailures();
        Assertions.assertThrows(
                DataAccessException.class,
                () -> gameDAO.getGameByID(gameId)
        );
    }

    @Test
    void sqlExceptionOnGetGameByName() throws AlreadyTakenException {
        int gameId = gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame());
        Assertions.assertNotNull(gameDAO.getGameByID(gameId));
        sqlTestHelper.enableConnectionFailures();
        Assertions.assertThrows(
                DataAccessException.class,
                () -> gameDAO.getGameByName(DEFAULT_GAME_NAME)
        );
    }

    @Test
    void sqlExceptionOnUpdatePlayerID() throws AlreadyTakenException {
        int gameId = gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame());
        Assertions.assertNotNull(gameDAO.getGameByID(gameId));
        sqlTestHelper.enableConnectionFailures();
        Assertions.assertThrows(
                DataAccessException.class,
                () -> gameDAO.updatePlayerNames(gameId, DEFAULT_USER_NAME, null)
        );
    }

    @Test
    void sqlExceptionOnUpdateGameState() throws AlreadyTakenException {
        int gameId = gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame());
        GameData gameData = gameDAO.getGameByID(gameId);
        Assertions.assertNotNull(gameData);
        sqlTestHelper.enableConnectionFailures();
        Assertions.assertThrows(
                DataAccessException.class,
                () -> gameDAO.updateGame(gameId, gameData.game())
        );
    }

    @Test
    void sqlExceptionOnGetAllGames() throws AlreadyTakenException {
        int gameId = gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame());
        Assertions.assertNotNull(gameDAO.getGameByID(gameId));
        sqlTestHelper.enableConnectionFailures();
        Assertions.assertThrows(
                DataAccessException.class,
                () -> gameDAO.getAllGames()
        );
    }

    @Test
    void sqlExceptionOnDeleteGame() throws AlreadyTakenException {
        int gameId = gameDAO.addGame(DEFAULT_GAME_NAME, new ChessGame());
        Assertions.assertNotNull(gameDAO.getGameByID(gameId));
        sqlTestHelper.enableConnectionFailures();
        Assertions.assertThrows(
                DataAccessException.class,
                () -> gameDAO.deleteGame(gameId)
        );
    }

    @Test
    void sqlExceptionOnClearDatabase() {
        sqlTestHelper.enableConnectionFailures();
        Assertions.assertThrows(
                DataAccessException.class,
                () -> gameDAO.clearDatabase()
        );
    }
}

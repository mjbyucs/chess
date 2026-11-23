package server;

import dataaccess.*;
import dataaccess.memory.MemoryAuthDataStore;
import dataaccess.memory.MemoryGameDataStore;
import dataaccess.memory.MemoryUserDataStore;
import dataaccess.sql.SQLAuthDataStore;
import dataaccess.sql.SQLGameDataStore;
import dataaccess.sql.SQLUserDataStore;
import handler.*;
import service.AuthService;
import service.DatabaseService;
import service.GameService;
import service.UserService;

public class DependencyComposer {
    private final GameHandler gameHandler;
    private final UserHandler userHandler;
    private final DataStoreHandler dataStoreHandler;
    private final WebSocketHandler webSocketHandler;

    public enum StorageType {
        MEMORY,
        DATABASE
    }

    /**
     * Default constructor creates a database based storage system
     */
    public DependencyComposer() {
        this(StorageType.DATABASE, null);
    }
    public DependencyComposer(StorageType storageType, String databasePropertiesFilename) {
        AuthDAO authDAO;
        UserDAO userDAO;
        GameDAO gameDAO;

        if (storageType == StorageType.MEMORY) {
            MemoryUserDataStore userDataStore = new MemoryUserDataStore();
            authDAO = new MemoryAuthDataStore();
            gameDAO = new MemoryGameDataStore(userDataStore);
            userDAO = userDataStore;
        }
        else {
            DatabaseManager.createDatabaseWithResources(databasePropertiesFilename);
            SQLUserDataStore userDataStore = new SQLUserDataStore(DatabaseManager::getConnection);
            authDAO = new SQLAuthDataStore(DatabaseManager::getConnection, userDataStore);
            gameDAO = new SQLGameDataStore(DatabaseManager::getConnection, userDataStore);
            userDAO = userDataStore;
        }
        AuthService authService = new AuthService(authDAO);
        UserService userService = new UserService(userDAO, authService);
        GameService gameService = new GameService(gameDAO, authService);
        this.gameHandler = new GameHandler(gameService);
        this.userHandler = new UserHandler(userService);
        this.dataStoreHandler = new DataStoreHandler(new DatabaseService(authDAO, gameDAO, userDAO));
        this.webSocketHandler = new WebSocketHandler(new ConnectionManager(), userService, gameService);
    }

    public GameHandler getGameHandler() {
        return gameHandler;
    }

    public UserHandler getUserHandler() {
        return userHandler;
    }

    public DataStoreHandler getDataStoreHandler() {
        return dataStoreHandler;
    }

    public WebSocketHandler getWebSocketHandler() {
        return webSocketHandler;
    }
}

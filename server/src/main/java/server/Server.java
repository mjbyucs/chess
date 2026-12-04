package server;

import com.google.gson.Gson;
import dataaccess.AlreadyTakenException;
import dataaccess.DataAccessException;
import dataaccess.UnauthorizedException;
import handler.GameHandler;
import handler.UserHandler;
import handler.DataStoreHandler;
import handler.WebSocketHandler;
import io.javalin.*;
import io.javalin.http.HttpStatus;
import io.javalin.json.JavalinGson;

import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Server {

    private final Javalin javalin;
    private final Logger logger = Logger.getLogger(Server.class.getName());

    public Server() {
        this(new DependencyComposer());
    }
    public Server(DependencyComposer dependencyComposer) {
        UserHandler userHandler = dependencyComposer.getUserHandler();
        GameHandler gameHandler = dependencyComposer.getGameHandler();
        DataStoreHandler dataStoreHandler = dependencyComposer.getDataStoreHandler();
        WebSocketHandler webSocketHandler = dependencyComposer.getWebSocketHandler();

        // Register your endpoints and exception handlers here.
        javalin = Javalin.create(config -> {
                        config.staticFiles.add("web");
                        config.jsonMapper(new JavalinGson());
                    })
                .post("/user", userHandler::handleRegistration)
                .post("/session", userHandler::handleLogin)
                .delete("/session", ctx -> {
                    logger.info("User logging out.");
                    userHandler.handleLogout(ctx);
                })
                .get("/game", gameHandler::handleListGames)
                .post("/game", gameHandler::handleCreateGame)
                .put("/game", gameHandler::handleJoinGame)
                .delete("/db", dataStoreHandler::handleDeleteDatabase)
                .ws("/ws", ws -> {
                    ws.onConnect(ctx-> {
                        ctx.enableAutomaticPings();
                        logger.info("WS Connection established for " + ctx.sessionId());
                        webSocketHandler.registerConnection(ctx);
                    });
                    ws.onClose(ctx-> {
                        logger.info( "WS Connection closed for " + ctx.sessionId());
                        webSocketHandler.closeConnection(ctx);
                    });
                    ws.onMessage(ctx-> {
                        logger.info( "WS Connection message for " + ctx.sessionId() + " : " + ctx.message());
                        webSocketHandler.message(ctx);
                    });
                    ws.onError(ctx-> {
                        logger.log(Level.SEVERE, "WS Connection error for " + ctx.sessionId() + " : " + ctx.error());
                        webSocketHandler.handleError(ctx);
                    });
                })
                .exception(IllegalArgumentException.class,
                        (ignored, ctx) -> {ctx.status(HttpStatus.BAD_REQUEST.getCode());
                                                                         ctx.result(formatError("Error: bad request"));})
                .exception(UnauthorizedException.class,
                        (ignored, ctx) -> {ctx.status(HttpStatus.UNAUTHORIZED.getCode());
                                                                       ctx.result(formatError("Error: unauthorized"));})
                .exception(AlreadyTakenException.class,
                        (ignored, ctx) -> {ctx.status(HttpStatus.FORBIDDEN.getCode());
                                                                       ctx.result(formatError("Error: already taken"));})
                .exception(DataAccessException.class,
                        (ignored, ctx) -> {ctx.status(HttpStatus.INTERNAL_SERVER_ERROR.getCode());
                                                                      ctx.result(formatError("Error: database failure"));})
                .exception(Exception.class,
                        (ignored, ctx) -> {ctx.status(HttpStatus.INTERNAL_SERVER_ERROR.getCode());
                                                        ctx.result(formatError("Error: internal server error"));});
    }

    String formatError(String message) {
        return new Gson().toJson(Map.of("message", message));
    }

    public int run(int desiredPort) {
        javalin.start(desiredPort);
        return javalin.port();
    }

    public void stop() {
        javalin.stop();
    }
}

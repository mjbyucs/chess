package handler;

import chess.ChessGame;
import chess.ChessPosition;
import com.google.gson.*;
import model.GameData;
import model.MoveResult;
import model.PlayerStateChangeResult;
import service.GameStateException;
import service.InvalidGameException;
import dataaccess.UnauthorizedException;
import io.javalin.websocket.*;
import model.AuthorizationRequest;
import service.GameService;
import service.UserService;
import websocket.commands.*;

import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;


public class WebSocketHandler {
    private final ConnectionManager connectionManager;
    private final UserService userService;
    private final GameService gameService;
    private final Gson gson;
    private final Logger logger = Logger.getLogger(WebSocketHandler.class.getName());

    public WebSocketHandler(ConnectionManager connectionManager, UserService userService, GameService gameService) {
        this.connectionManager = connectionManager;
        this.userService = userService;
        this.gameService = gameService;
        gson = new Gson();
    }

    public void registerConnection(WsConnectContext ctx) {
        logger.log(Level.INFO, "WebSocket connection " + ctx.sessionId() + " OPENED." );
        connectionManager.addConnection(ctx);
    }

    public void closeConnection(WsCloseContext ctx) {
        logger.log(Level.INFO, "WebSocket connection " + ctx.sessionId() + " CLOSED." );
        connectionManager.removeConnection(ctx);
    }

    public void message(WsMessageContext ctx) {
        logger.log(Level.INFO, "WebSocket connection " + ctx.sessionId() + " message: " + ctx.message());
        dispatchCommand(ctx, ctx.message());
    }

    public void handleError(WsErrorContext ctx) {
        // What else should we do with a web socket error?
        logger.log(Level.SEVERE, "WebSocket ERROR for connection " + ctx.sessionId(), ctx.error());
        connectionManager.removeConnection(ctx);
    }

    private void dispatchCommand(WsMessageContext ctx, String message) {
        try {
            JsonElement element = JsonParser.parseString(message);
            if (!element.isJsonObject()) {
                throw new IllegalArgumentException("Command must be a JSON object");
            }
            JsonObject jsonObject = element.getAsJsonObject();
            UserGameCommand base = gson.fromJson(jsonObject, UserGameCommand.class);
            if (base == null || base.getCommandType() == null) {
                throw new IllegalArgumentException("Missing commandType");
            }
            if (base.getAuthToken() == null) {
                throw new IllegalArgumentException("Missing authToken");
            }
            if (base.getGameID() == null) {
                throw new IllegalArgumentException("Missing game ID");
            }

            switch (base.getCommandType()) {
                case CONNECT -> connect(ctx, jsonObject);
                case LEAVE -> leave(ctx, jsonObject);
                case RESIGN -> resign(ctx, jsonObject);
                case MAKE_MOVE -> move(ctx, jsonObject);
            }
        } catch (JsonParseException | IllegalArgumentException ex) {
            connectionManager.sendError(ctx, "Invalid command sent.");
        } catch (UnauthorizedException ex) {
            connectionManager.sendError(ctx, "The user isn't authenticated.");
        } catch (InvalidGameException e) {
            connectionManager.sendError(ctx, "The game ID is invalid.");
        } catch (GameStateException e) {
            connectionManager.sendError(ctx, e.getErrorMessage());
        }
    }

    private AuthorizationRequest getAuthRequest(UserGameCommand cmd) {
        return new AuthorizationRequest(cmd.getAuthToken());
    }

    private void connect(WsMessageContext ctx, JsonObject jsonObject)
            throws UnauthorizedException, InvalidGameException, GameStateException {
        ConnectCommand connectCmd = gson.fromJson(jsonObject, ConnectCommand.class);
        AuthorizationRequest authRequest = getAuthRequest(connectCmd);
        String username = userService.getAuthorizedUsername(authRequest);
        Optional<ChessGame.TeamColor> playerColor = gameService.getPlayerColor(authRequest, connectCmd.getGameID());
        String notificationMessage;
        if (playerColor.isEmpty()) {
            notificationMessage = "Observer " + username + " is watching the game.";
        }
        else {
            String color = playerColor.get().toString();
            notificationMessage = username + " connected to the game as the " + color + " player.";
        }
        GameData gameData = gameService.getGame(authRequest, connectCmd.getGameID());
        connectionManager.associateConnectionWithGame(ctx, connectCmd.getGameID());
        connectionManager.broadcastNotification(ctx, connectCmd.getGameID(), notificationMessage, gameData);
        connectionManager.sendLoadGameMessage(ctx, connectCmd.getGameID(), gameData);
    }

    private void leave(WsMessageContext ctx, JsonObject jsonObject)
            throws UnauthorizedException, InvalidGameException, GameStateException {
        LeaveCommand leaveCmd = gson.fromJson(jsonObject, LeaveCommand.class);
        AuthorizationRequest authRequest = getAuthRequest(leaveCmd);
        logger.info("Executing leave request...");
        String username = userService.getAuthorizedUsername(authRequest);
        logger.info("User leaving successfully authenticated...");
        PlayerStateChangeResult stateChangeResult = gameService.leaveGame(authRequest, leaveCmd.getGameID());
        logger.info("Game successfully left");
        String notificationMessage;
        if (stateChangeResult.playerColor() == null) {
            notificationMessage = "Observer " + username + " has stopped watching the game.";
        }
        else {
            String color = stateChangeResult.playerColor().toString();
            notificationMessage = username + " left the game as the " + color + " player.";
        }
        connectionManager.disassociateConnectionWithGame(ctx, leaveCmd.getGameID());
        connectionManager.broadcastNotification(ctx, leaveCmd.getGameID(), notificationMessage,
                                                stateChangeResult.gameData());
    }

    private void resign(WsMessageContext ctx, JsonObject jsonObject)
            throws UnauthorizedException, InvalidGameException, GameStateException {
        ResignCommand resignCmd = gson.fromJson(jsonObject, ResignCommand.class);
        AuthorizationRequest authRequest = getAuthRequest(resignCmd);
        String username = userService.getAuthorizedUsername(authRequest);
        PlayerStateChangeResult stateChangeResult = gameService.resignGame(authRequest, resignCmd.getGameID());
        if (stateChangeResult.playerColor() == null) {
            connectionManager.sendError(ctx, username + " is not playing the game and cannot resign.");
        }
        else {
            String color = stateChangeResult.playerColor().toString();
            String notificationMessage = username + " resigned the game as the " + color + " player.";
            // send null as the root client so that the messages is delivered to everyone
            connectionManager.broadcastNotification(null, resignCmd.getGameID(), notificationMessage,
                                                    stateChangeResult.gameData());
        }
    }

    private void move(WsMessageContext ctx, JsonObject jsonObject) throws UnauthorizedException, InvalidGameException {
        MakeMoveCommand moveCmd = gson.fromJson(jsonObject, MakeMoveCommand.class);
        if (moveCmd.getMove() == null) {
            throw new IllegalArgumentException("Missing move command.");
        }
        AuthorizationRequest authRequest = getAuthRequest(moveCmd);
        try {
            MoveResult moveResult = gameService.makeMove(authRequest, moveCmd.getGameID(), moveCmd.getMove());
            String username = userService.getAuthorizedUsername(authRequest);
            connectionManager.sendLoadGameMessage(null, moveCmd.getGameID(), moveResult.gameData());
            connectionManager.broadcastNotification(ctx, moveCmd.getGameID(),
                    username + " moved " + displayPosition(moveCmd.getMove().getStartPosition()) +
                            "-" + displayPosition(moveCmd.getMove().getEndPosition()), null);
            if (moveResult.gameState() != GameService.GameState.IN_PROGRESS) {
                connectionManager.broadcastNotification(null, moveCmd.getGameID(),
                                                        getGameStateMessage(moveResult.gameState(), username),
                                                        null);
            }
        } catch (GameStateException ex) {
            connectionManager.sendError(ctx, ex.getErrorMessage());
        }
    }

    private String getGameStateMessage(GameService.GameState gamestate, String username) {
        StringBuilder builder = new StringBuilder();
        builder.append(username);
        switch (gamestate) {
            case WHITE_IN_CHECK -> builder.append(" places WHITE in check.");
            case BLACK_IN_CHECK -> builder.append(" places BLACK in check.");
            case WHITE_IN_CHECKMATE -> builder.append(" places WHITE in checkmate!");
            case BLACK_IN_CHECKMATE -> builder.append(" places BLACK in checkmate!");
            case STALEMATE -> builder.append(" has stalemated the game.");
            case RESIGNED -> builder.replace(0, builder.length(), "The game is over - resigned.");
        }

        return builder.toString();
    }

    private String displayPosition(ChessPosition position) {
        return String.format("%c%d", ('a' + position.getColumn() - 1), position.getRow());
    }
}

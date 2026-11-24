package handler;

import io.javalin.websocket.WsContext;
import io.javalin.websocket.WsMessageContext;
import model.GameData;
import websocket.messages.ErrorMessage;
import websocket.messages.GameUpdateMessage;
import websocket.messages.NotificationMessage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ConnectionManager {
    private final Map<WsContext, List<Integer>> ctxToGameIdMap = new HashMap<>();
    private final Map<Integer, List<WsContext>> gameIDToCtxMap = new HashMap<>();

    public void addConnection(WsContext ctx) {
        ctxToGameIdMap.put(ctx, new ArrayList<>());
    }

    public void removeConnection(WsContext ctx) {
        List<Integer> gameIDs = new ArrayList<>(ctxToGameIdMap.getOrDefault(ctx, List.of()));
        for (Integer gameID : gameIDs) {
            disassociateConnectionWithGame(ctx, gameID);
        }
        ctxToGameIdMap.remove(ctx);
    }

    public void associateConnectionWithGame(WsContext ctx, Integer gameID) {
        ctxToGameIdMap.get(ctx).add(gameID);
        if (!gameIDToCtxMap.containsKey(gameID)) {
            gameIDToCtxMap.put(gameID, new ArrayList<>());
        }
        gameIDToCtxMap.get(gameID).add(ctx);
    }

    public void disassociateConnectionWithGame(WsContext ctx, Integer gameID) {
        if (gameIDToCtxMap.containsKey(gameID)) {
            gameIDToCtxMap.get(gameID).remove(ctx);
        }
        if (ctxToGameIdMap.containsKey(ctx)) {
            ctxToGameIdMap.get(ctx).remove(gameID);
        }
    }

    /*
     * Send a notification to all clients except the root client
     */
    public void broadcastNotification(WsContext rootCtx, Integer gameID, String message) {
        NotificationMessage notificationMessage = new NotificationMessage(message);
        for (WsContext ctx : gameIDToCtxMap.get(gameID)) {
            if (rootCtx == null || !ctx.sessionId().equals(rootCtx.sessionId())) {
                ctx.send(notificationMessage);
            }
        }
    }

    public void sendLoadGameMessage(WsMessageContext rootCtx, Integer gameID, GameData gameData) {
        GameUpdateMessage updateMessage = new GameUpdateMessage(gameData.game());
        if (rootCtx != null) {
            rootCtx.send(updateMessage);
        }
        else {
            for (WsContext ctx : gameIDToCtxMap.get(gameID)) {
                ctx.send(updateMessage);
            }
        }
    }

    public void sendError(WsMessageContext rootCtx, String errorMessage) {
        // we only send an error to the root client
        rootCtx.send(new ErrorMessage(errorMessage));
    }
}

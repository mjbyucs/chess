package handler;

import io.javalin.websocket.WsContext;
import io.javalin.websocket.WsMessageContext;
import model.GameData;
import websocket.messages.ErrorMessage;
import websocket.messages.GameUpdateMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ConnectionManager {
    private final Object lock = new Object();
    private final Map<WsContext, Set<Integer>> ctxToGameIdMap = new HashMap<>();
    private final Map<Integer, Set<WsContext>> gameIDToCtxMap = new HashMap<>();
    private final Logger logger = Logger.getLogger(ConnectionManager.class.getName());

    public void addConnection(WsContext ctx) {
        synchronized (lock) {
            ctxToGameIdMap.put(ctx, new HashSet<>());
        }
    }

    public void removeConnection(WsContext ctx) {
        synchronized (lock) {
            List<Integer> gameIDs = new ArrayList<>(ctxToGameIdMap.getOrDefault(ctx, Set.of()));
            for (Integer gameID : gameIDs) {
                disassociateConnectionWithGame(ctx, gameID);
            }
            ctxToGameIdMap.remove(ctx);
        }
    }

    public void associateConnectionWithGame(WsContext ctx, Integer gameID) {
        synchronized (lock) {
            ctxToGameIdMap.get(ctx).add(gameID);
            if (!gameIDToCtxMap.containsKey(gameID)) {
                gameIDToCtxMap.put(gameID, new HashSet<>());
            }
            gameIDToCtxMap.get(gameID).add(ctx);
        }
    }

    public void disassociateConnectionWithGame(WsContext ctx, Integer gameID) {
        synchronized (lock) {
            if (gameIDToCtxMap.containsKey(gameID)) {
                gameIDToCtxMap.get(gameID).remove(ctx);
            }
            if (ctxToGameIdMap.containsKey(ctx)) {
                ctxToGameIdMap.get(ctx).remove(gameID);
            }
        }
    }

    /*
     * Send a notification to all clients except the root client
     */
    public void broadcastNotification(WsContext rootCtx, Integer gameID, String message, GameData gameData) {
        NotificationMessage notificationMessage = new NotificationMessage(message, gameData);
        Set<WsContext> recipients;
        synchronized (lock) {
            recipients = new HashSet<>(gameIDToCtxMap.getOrDefault(gameID, Set.of()));
        }
        sendMessageToRecipients(rootCtx, notificationMessage, recipients);
    }

    public void sendError(WsMessageContext rootCtx, String errorMessage) {
        // we only send an error to the root client
        sendMessageToRecipients(null, new ErrorMessage(errorMessage), Set.of(rootCtx));
    }

    public void sendLoadGameMessage(WsMessageContext rootCtx, Integer gameID, GameData gameData) {
        GameUpdateMessage updateMessage = new GameUpdateMessage(gameData);
        if (rootCtx != null) {
            sendMessageToRecipients(null, updateMessage, Set.of(rootCtx));
        }
        else {
            Set<WsContext> recipients;
            synchronized (lock) {
                recipients = new HashSet<>(gameIDToCtxMap.getOrDefault(gameID, Set.of()));
            }
            sendMessageToRecipients(rootCtx, updateMessage, recipients);
        }
    }

    private void sendMessageToRecipients(WsContext rootCtx, ServerMessage serverMessage, Set<WsContext> recipients) {
        logger.info("Message [" + serverMessage + "]; root: " + rootCtx +
                            "; num recipients: " + recipients.size());
        for (WsContext ctx : recipients) {
            if (rootCtx == null || !ctx.sessionId().equals(rootCtx.sessionId())) {
                try {
                    ctx.send(serverMessage);
                } catch (RuntimeException ex) {
                    logger.log(Level.SEVERE, "Unable to send to websocket: " + ctx.sessionId(), ex);
                    removeConnection(ctx);
                }
            }
        }
    }
}

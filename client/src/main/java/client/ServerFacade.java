package client;

import com.google.gson.*;
import jakarta.websocket.*;
import model.*;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorMessage;
import websocket.messages.GameUpdateMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ServerFacade extends Endpoint {
    public static final String DEFAULT_SERVER_URL = "http://localhost";
    private static final String USER_ENDPOINT = "/user";
    private static final String GAME_ENDPOINT = "/game";
    private static final String SESSION_ENDPOINT = "/session";
    private static final String DATABASE_ENDPOINT = "/db";
    private static final String WEBSOCKET_ENDPOINT = "/ws";

    private final Object sessionLock = new Object();
    private final HttpClient client;
    private final WebSocketContainer container;
    private final Gson gson;
    private final String serverUrl;
    private ServerMessageListener messageListener;
    private final Logger logger = Logger.getLogger(ServerFacade.class.getName());

    private record GameCreatedData(int gameID) {}
    private record GameListResponse(GameList games) {}


    public ServerFacade(int port) {
        this(DEFAULT_SERVER_URL, port);
    }
    public ServerFacade(String url, int port) {
        this(url, port, HttpClient.newHttpClient());
    }
    public ServerFacade(String url, int port, HttpClient httpClient) {
        this.serverUrl = String.format("%s:%d", url, port);
        this.client = httpClient;
        this.container = ContainerProvider.getWebSocketContainer();
        this.gson = new Gson();
    }

    public void registerMessageHandler(ServerMessageListener messageListener) {
        this.messageListener = Objects.requireNonNull(messageListener);
    }

    public AuthData registerUser(UserData userData) throws ResponseException {
        // .post("/user", userHandler::handleRegistration)
        RegisterRequest registerRequest = new RegisterRequest(userData.username(), userData.password(), userData.email());
        var request = buildRequest("POST", USER_ENDPOINT, null, registerRequest);
        return sendRequest(request, AuthData.class);
    }

    public AuthData loginUser(UserData userData) throws ResponseException {
        // .post("/session", userHandler::handleLogin)
        LoginRequest loginRequest = new LoginRequest(userData.username(), userData.password());
        var request = buildRequest("POST", SESSION_ENDPOINT, null, loginRequest);
        return sendRequest(request, AuthData.class);
    }

    public void logoutUser(AuthData authData) throws ResponseException {
        // .delete("/session", userHandler::handleLogout)
        var request = buildRequest("DELETE", SESSION_ENDPOINT, authData, null);
        sendRequest(request, null);
    }

    public GameList listGames(AuthData authData) throws ResponseException {
        // .get("/game", gameHandler::handleListGames)
        var request = buildRequest("GET", GAME_ENDPOINT, authData, null);
        GameListResponse response = sendRequest(request, GameListResponse.class);
        return response != null ? response.games() : null;
    }

    public Integer createGame(AuthData authData, String gameName) throws ResponseException {
        // .post("/game", gameHandler::handleCreateGame)
        var request = buildRequest("POST", GAME_ENDPOINT, authData, new CreateGameRequest(gameName));
        GameCreatedData gameCreatedData = sendRequest(request, GameCreatedData.class);
        return gameCreatedData != null ? gameCreatedData.gameID() : null;
    }

    public void joinGame(AuthData authData, String playerColor, int gameId) throws ResponseException {
        // .put("/game", gameHandler::handleJoinGame)
        JoinGameRequest joinGameRequest = new JoinGameRequest(playerColor, gameId);
        var request = buildRequest("PUT", GAME_ENDPOINT, authData, joinGameRequest);
        sendRequest(request, null);
    }

    public void deleteDatabase() throws ResponseException {
        // .delete("/db", dataStoreHandler::handleDeleteDatabase)
        var request = buildRequest("DELETE", DATABASE_ENDPOINT, null, null);
        sendRequest(request, null);
    }

    private HttpRequest buildRequest(String method, String path, AuthData authData, Object body) {
        var request = HttpRequest.newBuilder()
                .uri(URI.create(serverUrl + path))
                .method(method, makeRequestBody(body));
        if (authData != null) {
            request.setHeader("Authorization", authData.authToken());
        }
        if (body != null) {
            request.setHeader("Content-Type", "application/json");
        }
        return request.build();
    }

    private HttpRequest.BodyPublisher makeRequestBody(Object request) {
        if (request != null) {
            return HttpRequest.BodyPublishers.ofString(new Gson().toJson(request));
        } else {
            return HttpRequest.BodyPublishers.noBody();
        }
    }

    private <T> T sendRequest(HttpRequest request, Class<T> responseClass) throws ResponseException {
        HttpResponse<String> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (ConnectException connEx) {
            throw new ResponseException(ResponseException.Code.ServerError, "Unable to connect to the server");
        } catch (Exception ex) {
            throw new ResponseException(ResponseException.Code.ServerError, "The server request could not be completed");
        }
        var status = response.statusCode();
        if (!isSuccessful(status)) {
            throw new ResponseException(status, getErrorMessage(response.body(), status));
        }
        if (responseClass == null) {
            return null;
        }
        try {
            return new Gson().fromJson(response.body(), responseClass);
        }
        catch (JsonParseException jpex) {
            throw new ResponseException(status, "Malformed response from the server.");
        }
    }

    private String getErrorMessage(String json, int status) {
        if (json == null || json.isBlank() || (status >= 500 && status < 600)) {
            return fallbackErrorMessage(status);
        }
        try {
            var map = new Gson().fromJson(json, HashMap.class);
            Object message = map == null ? null : map.get("message");
            return message == null ? fallbackErrorMessage(status) : message.toString();
        }
        catch (RuntimeException ex) {
            return fallbackErrorMessage(status);
        }
    }

    private String fallbackErrorMessage(int status) {
        return switch (status) {
            case 400 -> "The request was invalid.";
            case 401 -> "You must be logged in.";
            case 403 -> "That action is not allowed.";
            case 500 -> "The server could not complete the request.";
            default -> "The request failed.";
        };
    }


    private boolean isSuccessful(int status) {
        return status / 100 == 2;
    }

    /****** The Websocket interaction ********/

    private Session webSocketSession = null;

    public void connectToWebSocket() throws ResponseException {
        if (messageListener == null) {
            throw new IllegalStateException("No listener registered.");
        }
        synchronized (sessionLock) {
            if (webSocketSession == null || !webSocketSession.isOpen()) {
                try {
                    URI uri = URI.create(serverUrl.replace("http", "ws") + WEBSOCKET_ENDPOINT);
                    webSocketSession = container.connectToServer(this, uri);
                } catch (Exception ex) {
                    throw new ResponseException(
                            ResponseException.Code.ServerError,
                            "Unable to connect to the websocket server."
                    );
                }
            }
        }
    }

    public void disconnectFromWebSocket() {
        synchronized (sessionLock) {
            if (webSocketSession != null) {
                try {
                    webSocketSession.close();
                } catch (IOException ex) {
                    logger.log(Level.SEVERE, "Error closing connection.", ex);
                }
                finally {
                    webSocketSession = null;
                }
            }
        }
    }

    public void sendCommand(UserGameCommand command) throws ResponseException {
        synchronized (sessionLock) {
            if (webSocketSession == null || !webSocketSession.isOpen()) {
                throw new ResponseException(ResponseException.Code.ClientError, "Not connected to the server.");
            }
            try {
                webSocketSession.getBasicRemote().sendText(gson.toJson(command));
            } catch (IOException | IllegalStateException e) {
                throw new ResponseException(ResponseException.Code.ServerError,
                                            "Unable to send message to the websocket server."
                );
            }
        }
    }

    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {
        synchronized (sessionLock) {
            this.webSocketSession = session;
            session.addMessageHandler(String.class, this::handleRawMessage);
        }
        logger.log(Level.INFO, "Session opened.");
    }

    @Override
    public void onClose(Session session, CloseReason closeReason) {
        synchronized (sessionLock) {
            if (webSocketSession != null && session.getId().equals(webSocketSession.getId())) {
                webSocketSession = null;
            }
        }
        logger.log(Level.INFO, "Session closed - " + closeReason.getReasonPhrase());
    }

    @Override
    public void onError(Session session, Throwable thr) {
        synchronized (sessionLock) {
            if (webSocketSession != null && session.getId().equals(webSocketSession.getId())) {
                webSocketSession = null;
            }
        }
        logger.log(Level.INFO, "Session error - " + thr.getMessage());
        messageListener.onMessage(new ErrorMessage("Server socket error. Disconnected from server."));
    }

    private void handleRawMessage(String json) {
        try {
            JsonElement element = JsonParser.parseString(json);
            if (!element.isJsonObject()) {
                throw new IllegalArgumentException("Command must be a JSON object");
            }
            JsonObject jsonObject = element.getAsJsonObject();
            ServerMessage base = gson.fromJson(jsonObject, ServerMessage.class);
            if (base == null || base.getServerMessageType() == null) {
                throw new IllegalArgumentException("Missing message type");
            }
            ServerMessage message = switch (base.getServerMessageType()) {
                case LOAD_GAME ->
                        gson.fromJson(jsonObject, GameUpdateMessage.class);
                case NOTIFICATION ->
                        gson.fromJson(jsonObject, NotificationMessage.class);
                case ERROR ->
                        gson.fromJson(jsonObject, ErrorMessage.class);
            };
            messageListener.onMessage(message);
        } catch (RuntimeException ex) {
            logger.log(Level.SEVERE, "Error handling server message.", ex);
            messageListener.onMessage(new ErrorMessage("Error handling server message"));
        }
    }
}

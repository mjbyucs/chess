package model;

import service.GameService;

public record MoveResult(GameService.GameState gameState, GameData gameData) {}

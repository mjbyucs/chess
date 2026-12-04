package model;

import chess.ChessGame;

public record PlayerStateChangeResult(ChessGame.TeamColor playerColor, GameData gameData) {}

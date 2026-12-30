package nogi.nozaki.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import nogi.nozaki.model.Match;
import nogi.nozaki.model.MatchMapper;
import nogi.nozaki.model.MoveHistory;

@Service
public class MatchService {

  private final MatchMapper matchMapper;
  private final ChessRuleService chessRuleService;

  public MatchService(MatchMapper matchMapper, ChessRuleService chessRuleService) {
    this.matchMapper = matchMapper;
    this.chessRuleService = chessRuleService;
  }

  public ChessRuleService.MoveResult move(String matchId, String playerName, int from, int to) {
    return move(matchId, playerName, from, to, null);
  }

  public ChessRuleService.MoveResult move(String matchId, String playerName, int from, int to,
      String promotion) {
    Match match = findMatch(matchId);
    if (match == null) {
      throw new MatchNotFoundException();
    }
    if (isFinished(match.getState())) {
      throw new MatchFinishedException();
    }

    String playerColor;
    if (playerName.equals(match.getWhite())) {
      playerColor = "白";
    } else if (playerName.equals(match.getBlack())) {
      playerColor = "黒";
    } else {
      throw new MatchPlayerMismatchException();
    }

    long now = System.currentTimeMillis();
    if (match.isClockStarted()) {
      if (updateElapsedTime(match, now)) {
        matchMapper.updateBoardTurnAndState(match);
        return timeoutResult(match);
      }
      matchMapper.updateClock(match);
    }

    String board = match.getBoard().isEmpty()
        ? "rnbqkbnrpppppppp................................PPPPPPPPRNBQKBNR"
        : match.getBoard();
    List<MoveHistory> moveHistory = matchMapper.selectMoveHistory(matchId);
    MoveHistory previousMove = moveHistory.isEmpty() ? null : moveHistory.get(moveHistory.size() - 1);
    ChessRuleService.MoveResult result = chessRuleService.move(
      board, match.getTurn(), playerColor, from, to, promotion, previousMove, moveHistory);
    match.setBoard(result.board());
    match.setTurn(result.turn());
    match.setState(result.state());
    if (isFinished(result.state())) {
      match.setClockStarted(false);
      match.setClockStartedAt(null);
    } else if (!match.isClockStarted() && "白".equals(playerColor)) {
      match.setClockStarted(true);
      match.setClockStartedAt(now);
    }
    matchMapper.updateBoardTurnAndState(match);
    matchMapper.insertMoveHistory(new MoveHistory(
        matchId, matchMapper.selectMoveCount(matchId) + 1, playerColor, from, to));
    return result;
  }

  public Match createMatch(String playerName) {
    Match match = new Match(UUID.randomUUID().toString(), playerName, "", "", "", "WAITING");
    matchMapper.insertMatch(match);
    return match;
  }

  public Match joinMatch(String matchId, String playerName) {
    Match match = findMatch(matchId);
    if (match == null) {
      throw new MatchNotFoundException();
    }
    if (!match.getBlack().isEmpty()) {
      throw new MatchFullException();
    }

    match.setBlack(playerName);
    matchMapper.updateBlack(match);
    return match;
  }

  public Match rejoinMatch(String matchId, String playerName) {
    Match match = findMatch(matchId);
    if (match == null) {
      throw new MatchNotFoundException();
    }

    boolean isWhite = playerName.equals(match.getWhite());
    boolean isBlack = !match.getBlack().isEmpty() && playerName.equals(match.getBlack());
    if (!isWhite && !isBlack) {
      throw new MatchPlayerMismatchException();
    }

    return match;
  }

  public Match findMatch(String matchId) {
    return matchMapper.selectByMatchId(matchId);
  }

  public void refreshClock(Match match) {
    if (!match.isClockStarted() || isFinished(match.getState())) {
      return;
    }
    updateElapsedTime(match, System.currentTimeMillis());
    matchMapper.updateClock(match);
  }

  private boolean updateElapsedTime(Match match, long now) {
    String turn = match.getTurn() == null || match.getTurn().isEmpty()
        ? "白" : match.getTurn();
    long startedAt = match.getClockStartedAt() == null ? now : match.getClockStartedAt();
    long elapsed = Math.max(0L, now - startedAt);
    if ("白".equals(turn)) {
      long remaining = Math.max(0L, match.getWhiteTimeRemainingMs() - elapsed);
      match.setWhiteTimeRemainingMs(remaining);
      if (remaining == 0L) {
        match.setState("TIMEOUT_BLACK_WIN");
      }
    } else {
      long remaining = Math.max(0L, match.getBlackTimeRemainingMs() - elapsed);
      match.setBlackTimeRemainingMs(remaining);
      if (remaining == 0L) {
        match.setState("TIMEOUT_WHITE_WIN");
      }
    }

    if (isFinished(match.getState())) {
      match.setClockStarted(false);
      match.setClockStartedAt(null);
      return true;
    }
    match.setClockStartedAt(now);
    return false;
  }

  private ChessRuleService.MoveResult timeoutResult(Match match) {
    String winner = match.getState().equals("TIMEOUT_WHITE_WIN") ? "白" : "黒";
    return new ChessRuleService.MoveResult(
        match.getBoard(), match.getTurn(), "TIMEOUT", winner, match.getState());
  }

  private boolean isFinished(String state) {
    return state != null && (state.startsWith("CHECKMATE")
        || state.equals("STALEMATE_DRAW") || state.startsWith("TIMEOUT_"));
  }

  public List<MoveHistory> getMoveHistory(String matchId) {
    return matchMapper.selectMoveHistory(matchId);
  }

  public static class MatchNotFoundException extends RuntimeException {
  }

  public static class MatchFullException extends RuntimeException {
  }

  public static class MatchPlayerMismatchException extends RuntimeException {
  }

  public static class MatchFinishedException extends RuntimeException {
  }
}

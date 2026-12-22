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
    if (isFinished(match)) {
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

  public List<MoveHistory> getMoveHistory(String matchId) {
    return matchMapper.selectMoveHistory(matchId);
  }

  public Match resign(String matchId, String playerName) {
    Match match = findMatch(matchId);
    if (match == null) {
      throw new MatchNotFoundException();
    }
    if (isFinished(match)) {
      throw new MatchFinishedException();
    }
    if (match.getBlack() == null || match.getBlack().isEmpty()) {
      throw new MatchOpponentMissingException();
    }
    if (!playerName.equals(match.getWhite()) && !playerName.equals(match.getBlack())) {
      throw new MatchPlayerMismatchException();
    }

    match.setState(playerName.equals(match.getWhite())
        ? "RESIGN_BLACK_WIN" : "RESIGN_WHITE_WIN");
    matchMapper.updateBoardTurnAndState(match);
    return match;
  }

  private boolean isFinished(Match match) {
    String state = match.getState();
    return state != null && (state.startsWith("CHECKMATE")
        || state.startsWith("RESIGN") || state.equals("STALEMATE_DRAW"));
  }

  public static class MatchNotFoundException extends RuntimeException {
  }

  public static class MatchFullException extends RuntimeException {
  }

  public static class MatchPlayerMismatchException extends RuntimeException {
  }

  public static class MatchFinishedException extends RuntimeException {
  }

  public static class MatchOpponentMissingException extends RuntimeException {
  }
}
